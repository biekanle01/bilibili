package com.example.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/**
 * 管理员人工审核头像请求。
 */
public record ReviewAvatarRequest(
        @NotBlank(message = "审核状态不能为空")
        @Pattern(regexp = "APPROVED|REJECTED", message = "审核状态必须为 APPROVED 或 REJECTED")
        String status,
        String note) {
}
