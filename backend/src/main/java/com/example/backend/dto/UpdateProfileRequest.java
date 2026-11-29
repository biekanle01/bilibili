package com.example.backend.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * 修改个人资料请求：昵称格式、敏感词与简介长度在 Service 层校验。
 */
public record UpdateProfileRequest(
        @NotBlank(message = "昵称不能为空")
        String nickname,
        @NotNull(message = "version 不能为空")
        @Min(value = 0, message = "version 必须大于等于 0")
        Integer version,
        @Schema(description = "个人简介，null 表示不修改，空字符串表示清空", maxLength = 200, nullable = true)
        String bio) {
}
