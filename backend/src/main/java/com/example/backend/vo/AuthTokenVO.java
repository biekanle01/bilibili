package com.example.backend.vo;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 登录成功响应：Access Token（token / accessToken 同值，token 保留兼容旧前端）、
 * Access Token 有效期、Refresh Token 有效期与用户公开信息。
 * Refresh Token 通过 HttpOnly Cookie 下发，不放入响应体。
 */
public record AuthTokenVO(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String token,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String accessToken,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long expiresIn,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long refreshExpiresIn,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UserVO user) {

    public static AuthTokenVO of(String accessToken, long expiresIn, long refreshExpiresIn, UserVO user) {
        return new AuthTokenVO(accessToken, accessToken, expiresIn, refreshExpiresIn, user);
    }
}
