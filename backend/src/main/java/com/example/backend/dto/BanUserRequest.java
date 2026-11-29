package com.example.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 管理员封禁用户请求：原因必填，操作管理员由服务端认证上下文确定。
 */
public record BanUserRequest(
        @NotBlank(message = "reason: 封禁原因不能为空")
        @Size(max = 500, message = "reason: 封禁原因不能超过 500 个字符")
        String reason) {
}
