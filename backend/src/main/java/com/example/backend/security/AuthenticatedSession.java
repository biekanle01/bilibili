package com.example.backend.security;

/**
 * 认证成功后写入 SecurityContext 的会话详情，供 Controller 获取当前会话标识。
 */
public record AuthenticatedSession(long userId, String sessionId, String jti) {
}
