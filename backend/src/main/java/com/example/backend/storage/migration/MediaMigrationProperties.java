package com.example.backend.storage.migration;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 本地媒体迁移配置。
 */
@Data
@Component
@ConfigurationProperties(prefix = "media.migration")
public class MediaMigrationProperties {

    private boolean enabled;

    private String assetsDir = "assets/minio";

    /**
     * 可选：单个视频源文件，填写后 12 条视频复用该文件。
     */
    private String videoSource;

    /**
     * 可选：单个封面源文件，填写后 12 条封面复用该文件。
     */
    private String coverSource;
}
