package com.example.backend.security;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Refresh Token Cookie 配置。HttpOnly + SameSite，避免脚本读取与跨站自动携带。
 * 生产跨域部署时需设置 secure=true，并配置 CDN/网关的同站策略。
 */
@Data
@ConfigurationProperties(prefix = "app.auth.cookie")
public class AuthCookieProperties {

    private String name = "bilibili_refresh";

    private String path = "/api/auth";

    /**
     * 仅允许 https 传输。本地 http 开发默认关闭，生产必须开启。
     */
    private boolean secure = false;

    /**
     * Strict / Lax / None。默认 Lax，跨站 POST 不会携带 Refresh Cookie。
     */
    private String sameSite = "Lax";

    private String domain = "";
}
