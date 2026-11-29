package com.example.backend.service;

import java.time.LocalDateTime;

/**
 * 密码重置通知内容。token 为一次性明文凭证，仅在发送渠道内使用。
 */
public record PasswordResetMessage(long userId, String username, String token, LocalDateTime expiresAt) {
}
