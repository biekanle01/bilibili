package com.example.backend.vo;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

/**
 * 最近投稿视频，包含处理状态以便管理员区分是否已发布。
 */
public record AdminRecentVideoVO(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String title,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, nullable = true) String coverUrl,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String processingStatus,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, nullable = true) String uploaderNickname,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) LocalDateTime createdAt) {
}
