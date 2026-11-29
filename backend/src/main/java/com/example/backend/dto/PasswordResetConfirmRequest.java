package com.example.backend.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * 使用一次性凭证重置密码。
 */
public record PasswordResetConfirmRequest(
        @NotBlank(message = "重置凭证不能为空") String token,
        @NotBlank(message = "新密码不能为空") String newPassword) {
}
