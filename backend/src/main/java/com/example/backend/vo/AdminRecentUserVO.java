package com.example.backend.vo;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

/**
 * 最近注册用户，仅暴露管理首页需要的公开字段。
 */
public record AdminRecentUserVO(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String username,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String nickname,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, nullable = true) String avatarUrl,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) LocalDateTime createdAt) {
}
