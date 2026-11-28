package com.example.backend.vo;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 注册 / 登录成功响应，两者结构完全一致。
 */
public record AuthTokenVO(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String token,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long expiresIn,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UserVO user) {
}
