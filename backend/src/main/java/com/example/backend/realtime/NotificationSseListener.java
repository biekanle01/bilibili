package com.example.backend.realtime;

import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * 在通知相关事务提交后推送 SSE 事件；推送失败只记录日志，不影响通知持久化。
 */
@Component
@RequiredArgsConstructor
public class NotificationSseListener {

    private static final Logger log = LoggerFactory.getLogger(NotificationSseListener.class);

    private final NotificationSseService sseService;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onRealtimeEvent(NotificationRealtimeEvent event) {
        if (event == null) {
            return;
        }
        try {
            if (event.notification() != null) {
                sseService.sendNotification(event.recipientId(), event.notification());
            }
            if (event.unreadCount() != null) {
                sseService.sendUnreadCount(event.recipientId(), event.unreadCount());
            }
        } catch (RuntimeException exception) {
            log.error("推送通知实时事件失败 recipientId={}", event.recipientId(), exception);
        }
    }
}
