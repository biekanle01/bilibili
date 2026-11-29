package com.example.backend.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 头像 CDN、历史配额与审核配置。
 */
@Data
@ConfigurationProperties(prefix = "app.avatar")
public class AvatarProperties {

    /**
     * 头像 CDN 根地址；为空时回退 MinIO 直连地址。CDN 需代理对象存储桶根路径。
     */
    private String cdnBaseUrl = "";

    private int maxHistoryRecords = 20;

    /**
     * manual：新头像进入待审核；approve-all：显式开启自动通过（不推荐）；http：调用外部审核服务。
     */
    private String reviewMode = "manual";

    private String reviewEndpoint = "";

    private long reviewTimeoutMs = 5000;
}
