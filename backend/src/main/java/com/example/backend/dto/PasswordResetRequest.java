package com.example.backend.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * 密码找回请求。仅通过用户名触发，不透露账号是否存在。
 */
public record PasswordResetRequest(@NotBlank(message = "用户名不能为空") String username) {
}
