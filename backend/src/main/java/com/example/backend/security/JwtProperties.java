package com.example.backend.security;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.nio.charset.StandardCharsets;

/**
 * JWT 配置。本地开发在密钥缺失或为空时回退到开发密钥；生产环境必须显式注入 JWT_SECRET。
 */
@Data
@Validated
@ConfigurationProperties(prefix = "app.jwt")
public class JwtProperties {

    /**
     * 仅用于本地开发，生产环境必须通过 JWT_SECRET 覆盖。
     */
    public static final String LOCAL_DEV_SECRET = "f31-local-dev-secret-0123456789abcdef";

    private static final Logger log = LoggerFactory.getLogger(JwtProperties.class);

    @NotBlank(message = "JWT_SECRET 必须通过环境变量注入")
    private String secret = LOCAL_DEV_SECRET;

    @Min(value = 60, message = "Access Token 有效期不得小于 60 秒")
    @Max(value = 604800, message = "Access Token 有效期不得大于 7 天")
    private long expireSeconds = 900;

    @Min(value = 3600, message = "Refresh Token 有效期不得小于 1 小时")
    @Max(value = 2592000, message = "Refresh Token 有效期不得大于 30 天")
    private long refreshExpireSeconds = 1209600;

    @NotBlank(message = "JWT 签发方不得为空")
    private String issuer = "bilibili-backend";

    /**
     * 环境变量存在但为空时，Spring 不会使用 yaml 默认值，这里统一回退，避免本地启动失败。
     */
    public void setSecret(String secret) {
        if (secret == null || secret.isBlank()) {
            this.secret = LOCAL_DEV_SECRET;
            log.warn("JWT_SECRET 未配置或为空，使用本地开发默认密钥；生产环境必须显式注入 JWT_SECRET");
            return;
        }
        this.secret = secret;
    }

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
