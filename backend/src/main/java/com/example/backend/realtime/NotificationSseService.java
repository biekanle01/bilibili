package com.example.backend.realtime;

import com.example.backend.common.BusinessException;
import com.example.backend.common.ErrorCode;
import com.example.backend.config.NotificationSseProperties;
import com.example.backend.vo.NotificationVO;
import com.example.backend.vo.UnreadCountVO;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;

/**
 * 站内通知 SSE 连接管理：按用户维护多个连接，支持多标签页、心跳与失效连接清理。
 * 推送通过独立线程执行，避免阻塞通知创建、标记已读等主流程。
 */
@Service
public class NotificationSseService {

    private static final Logger log = LoggerFactory.getLogger(NotificationSseService.class);

    private static final String EVENT_CONNECTED = "connected";
    private static final String EVENT_NOTIFICATION = "notification";
    private static final String EVENT_UNREAD_COUNT = "unread-count";
    private static final String EVENT_HEARTBEAT = "heartbeat";

    private final Map<Long, Set<SseEmitter>> connections = new ConcurrentHashMap<>();
    private final NotificationSseProperties properties;
    private final ObjectMapper objectMapper;
    private final ExecutorService sender = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "notification-sse-sender");
        thread.setDaemon(true);
        return thread;
    });

    public NotificationSseService(NotificationSseProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    /**
     * 为已认证用户建立连接；连接数超过上限时拒绝新连接。
     */
    public SseEmitter subscribe(long userId) {
        Set<SseEmitter> userConnections = connections.computeIfAbsent(
                userId, key -> ConcurrentHashMap.newKeySet());
        if (userConnections.size() >= properties.getMaxConnectionsPerUser()) {
            throw new BusinessException(ErrorCode.TOO_MANY_REQUESTS, "通知连接数已达上限，请关闭多余页面后重试");
        }
        SseEmitter emitter = new SseEmitter(properties.getTimeoutMs());
        userConnections.add(emitter);
        emitter.onCompletion(() -> remove(userId, emitter));
        emitter.onTimeout(() -> {
            remove(userId, emitter);
            emitter.complete();
        });
        emitter.onError(exception -> remove(userId, emitter));

        sendToEmitter(emitter, EVENT_CONNECTED, "{\"connected\":true}");
        return emitter;
    }

    /**
     * 推送新通知事件。
     */
    public void sendNotification(long userId, NotificationVO notification) {
        if (notification == null) {
            return;
        }
        dispatch(userId, EVENT_NOTIFICATION, notification);
    }

    /**
     * 推送最新未读数量事件，数量始终以数据库查询结果为准。
     */
    public void sendUnreadCount(long userId, long unreadCount) {
        dispatch(userId, EVENT_UNREAD_COUNT, new UnreadCountVO(unreadCount));
    }

    /**
     * 定时心跳：及时发现并清理已失效的连接。
     */
    @Scheduled(fixedDelayString = "${app.notification.sse.heartbeat-interval-ms:25000}")
    public void heartbeat() {
        if (connections.isEmpty()) {
            return;
        }
        String payload = "{\"timestamp\":" + System.currentTimeMillis() + "}";
        connections.forEach((userId, userConnections) -> {
            for (SseEmitter emitter : userConnections) {
                if (!sendToEmitter(emitter, EVENT_HEARTBEAT, payload)) {
                    remove(userId, emitter);
                }
            }
        });
    }

    @PreDestroy
    void shutdown() {
        sender.shutdownNow();
        connections.values().forEach(userConnections -> userConnections.forEach(SseEmitter::complete));
        connections.clear();
    }

    private void dispatch(long userId, String eventName, Object payload) {
        Set<SseEmitter> userConnections = connections.get(userId);
        if (userConnections == null || userConnections.isEmpty()) {
            return;
        }
        String json;
        try {
            json = objectMapper.writeValueAsString(payload);
        } catch (JsonProcessingException exception) {
            log.error("序列化通知 SSE 事件失败 userId={}, event={}", userId, eventName, exception);
            return;
        }
        try {
            sender.execute(() -> broadcast(userId, eventName, json));
        } catch (RejectedExecutionException exception) {
            log.warn("通知 SSE 推送线程已关闭，跳过本次推送 userId={}, event={}", userId, eventName);
        }
    }

    private void broadcast(long userId, String eventName, String json) {
        Set<SseEmitter> userConnections = connections.get(userId);
        if (userConnections == null || userConnections.isEmpty()) {
            return;
        }
        for (SseEmitter emitter : userConnections) {
            if (!sendToEmitter(emitter, eventName, json)) {
                remove(userId, emitter);
            }
        }
    }

    private boolean sendToEmitter(SseEmitter emitter, String eventName, String json) {
        try {
            emitter.send(SseEmitter.event().name(eventName).data(json, MediaType.TEXT_PLAIN));
            return true;
        } catch (IOException | IllegalStateException exception) {
            log.debug("通知 SSE 连接已失效，准备移除 event={}", eventName);
            return false;
        }
    }

    private void remove(long userId, SseEmitter emitter) {
        Set<SseEmitter> userConnections = connections.get(userId);
        if (userConnections == null) {
            return;
        }
        userConnections.remove(emitter);
        if (userConnections.isEmpty()) {
            connections.remove(userId, userConnections);
        }
    }
}
