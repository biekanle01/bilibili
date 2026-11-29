package com.example.backend.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 站内通知 SSE 连接配置。
 */
@Data
@ConfigurationProperties(prefix = "app.notification.sse")
public class NotificationSseProperties {

    /**
     * 单个 SSE 连接的超时时间（毫秒），超时后前端会重新建立连接。
     */
    private long timeoutMs = 30L * 60 * 1000;

    /**
     * 心跳事件发送间隔（毫秒）。
     */
    private long heartbeatIntervalMs = 25_000L;

    /**
     * 一次性连接票据的有效期（秒）。
     */
    private long ticketTtlSeconds = 60L;

    /**
     * 同一用户允许同时存在的 SSE 连接上限。
     */
    private int maxConnectionsPerUser = 10;
}
