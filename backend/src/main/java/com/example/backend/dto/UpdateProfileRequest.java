package com.example.backend.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * 修改个人资料请求：昵称格式与敏感词在 Service 层校验。
 */
public record UpdateProfileRequest(
        @NotBlank(message = "昵称不能为空")
        String nickname,
        @NotNull(message = "version 不能为空")
        @Min(value = 0, message = "version 必须大于等于 0")
        Integer version) {
}
