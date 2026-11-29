package com.example.backend.realtime;

import com.example.backend.common.BusinessException;
import com.example.backend.common.ErrorCode;
import com.example.backend.config.NotificationSseProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * SSE 一次性票据：使用现有 JWT 认证换取短时票据，避免把长期 JWT 暴露在 URL 中。
 * 票据只绑定签发时的当前用户 ID，客户端无法指定任意 userId 订阅。
 */
@Service
@RequiredArgsConstructor
public class NotificationSseTicketService {

    private final Map<String, Ticket> tickets = new ConcurrentHashMap<>();
    private final NotificationSseProperties properties;

    /**
     * 为当前用户签发一次性票据。
     */
    public String issue(long userId) {
        purgeExpired();
        String ticket = UUID.randomUUID().toString().replace("-", "");
        long expiresAt = System.currentTimeMillis() + properties.getTicketTtlSeconds() * 1000;
        tickets.put(ticket, new Ticket(userId, expiresAt));
        return ticket;
    }

    /**
     * 消费票据并返回绑定的用户 ID；票据无效、过期或已使用时抛出 401。
     */
    public long consume(String ticket) {
        if (ticket == null || ticket.isBlank()) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "SSE 连接票据无效");
        }
        Ticket stored = tickets.remove(ticket);
        if (stored == null || stored.expiresAt() < System.currentTimeMillis()) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "SSE 连接票据无效或已过期");
        }
        return stored.userId();
    }

    private void purgeExpired() {
        long now = System.currentTimeMillis();
        tickets.entrySet().removeIf(entry -> entry.getValue().expiresAt() < now);
    }

    private record Ticket(long userId, long expiresAt) {
    }
}
