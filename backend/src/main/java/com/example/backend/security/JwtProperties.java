package com.example.backend.security;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.nio.charset.StandardCharsets;

/**
 * JWT 配置。密钥缺失或强度不足时启动失败。
 */
@Data
@Validated
@ConfigurationProperties(prefix = "app.jwt")
public class JwtProperties {

    @NotBlank(message = "JWT_SECRET 必须通过环境变量注入")
    private String secret;

    @Min(value = 60, message = "Access Token 有效期不得小于 60 秒")
    @Max(value = 604800, message = "Access Token 有效期不得大于 7 天")
    private long expireSeconds = 900;

    @Min(value = 3600, message = "Refresh Token 有效期不得小于 1 小时")
    @Max(value = 2592000, message = "Refresh Token 有效期不得大于 30 天")
    private long refreshExpireSeconds = 1209600;

    @NotBlank(message = "JWT 签发方不得为空")
    private String issuer = "bilibili-backend";

    @AssertTrue(message = "JWT_SECRET 至少 32 字节，且不得为重复字符组成的占位值")
    public boolean isSecretStrong() {
        if (secret == null || secret.isBlank()) {
            return false;
        }
        if (secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            return false;
        }
        return !secret.chars().allMatch(value -> value == secret.charAt(0));
    }
}
