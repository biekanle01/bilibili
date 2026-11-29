package com.example.backend.vo;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

/**
 * 头像历史记录视图。不暴露对象存储 Key 等内部信息。
 */
public record AvatarHistoryVO(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String avatarUrl,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String imageFormat,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long fileSize,
        @Schema(nullable = true) Integer width,
        @Schema(nullable = true) Integer height,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String reviewStatus,
        @Schema(nullable = true) String reviewNote,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean current,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) LocalDateTime createdAt) {
}
