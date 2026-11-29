package com.example.backend.vo;

/**
 * SSE 连接票据：由已认证请求签发，供浏览器 EventSource 在 URL 中携带。
 */
public record SseTicketVO(String ticket, long expiresInSeconds) {
}
