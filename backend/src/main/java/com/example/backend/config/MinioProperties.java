package com.example.backend.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * MinIO 连接、超时与重试配置。
 */
@Data
@ConfigurationProperties(prefix = "minio")
public class MinioProperties {

    private String endpoint;

    private String accessKey;

    private String secretKey;

    private String bucket;

    private String publicBaseUrl;

    private long connectTimeoutMs = 5000;

    private long readTimeoutMs = 30000;

    private long writeTimeoutMs = 120000;

    private int maxAttempts = 3;
}
