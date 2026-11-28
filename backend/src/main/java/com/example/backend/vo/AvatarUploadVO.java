package com.example.backend.vo;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

/**
 * 头像上传结果。
 */
public record AvatarUploadVO(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String avatarUrl,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int version,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) LocalDateTime updatedAt) {
}
