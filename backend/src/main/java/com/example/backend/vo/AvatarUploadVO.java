package com.example.backend.vo;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

/**
 * 头像上传结果。审核通过前 avatarUrl 仍为当前公开头像，pendingAvatarUrl 为待审核候选。
 */
public record AvatarUploadVO(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, nullable = true) String avatarUrl,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, nullable = true) String pendingAvatarUrl,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String reviewStatus,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String historyId,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int version,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) LocalDateTime updatedAt) {
}
