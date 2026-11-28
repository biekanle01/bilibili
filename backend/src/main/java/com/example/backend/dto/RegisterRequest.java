package com.example.backend.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * 注册请求。用户名与密码规则在 Service 层统一校验（先 trim 再匹配）。
 */
public record RegisterRequest(
        @NotBlank(message = "用户名不能为空")
        String username,
        @NotBlank(message = "密码不能为空")
        String password,
        String nickname) {
}
