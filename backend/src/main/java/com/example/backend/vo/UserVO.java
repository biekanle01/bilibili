package com.example.backend.vo;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

/**
 * 对外用户信息，只暴露必要字段。
 */
public record UserVO(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String username,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String nickname,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, nullable = true) String avatarUrl,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "角色：USER/ADMIN/SUPER_ADMIN") String role,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) LocalDateTime createdAt) {
}
