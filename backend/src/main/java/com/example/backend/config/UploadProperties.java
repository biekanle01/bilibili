package com.example.backend.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 视频上传限制与预签名配置。
 */
@Data
@ConfigurationProperties(prefix = "app.upload")
public class UploadProperties {

    /**
     * 单个视频文件最大字节数。
     */
    private long maxSizeBytes = 100L * 1024 * 1024;

    /**
     * 预签名上传 URL 有效期（秒）。
     */
    private int urlExpireSeconds = 900;

    /**
     * 上传任务有效期（秒）。
     */
    private int taskExpireSeconds = 3600;
}
