package com.example.backend.vo;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 昵称可用性检测结果；reason 为 TAKEN / SENSITIVE / INVALID_FORMAT，可用时为 null。
 */
public record NicknameAvailabilityVO(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean available,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, nullable = true) String reason) {
}
