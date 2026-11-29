package com.example.backend.vo;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

/**
 * 登录设备会话视图：不暴露 Refresh Token 摘要等内部凭证。
 */
public record SessionVO(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String sessionId,
        @Schema(nullable = true) String deviceName,
        @Schema(nullable = true) String os,
        @Schema(nullable = true) String browser,
        @Schema(nullable = true) String ipAddress,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) LocalDateTime loginAt,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) LocalDateTime lastActiveAt,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean current,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String status) {
}
