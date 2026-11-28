package com.example.backend.config;

import io.minio.MinioClient;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;

/**
 * MinIO 客户端配置：集中校验连接参数并创建唯一客户端。
 */
@Configuration
@EnableConfigurationProperties(MinioProperties.class)
public class MinioConfig {

    @Bean
    public MinioClient minioClient(MinioProperties properties) {
        verify(properties);
        MinioClient client = MinioClient.builder()
                .endpoint(properties.getEndpoint())
                .credentials(properties.getAccessKey(), properties.getSecretKey())
                .build();
        client.setTimeout(
                properties.getConnectTimeoutMs(),
                properties.getWriteTimeoutMs(),
                properties.getReadTimeoutMs());
        return client;
    }

    private void verify(MinioProperties properties) {
        requireText(properties.getEndpoint(), "minio.endpoint");
        requireText(properties.getAccessKey(), "minio.access-key");
        requireText(properties.getSecretKey(), "minio.secret-key");
        requireText(properties.getBucket(), "minio.bucket");
        requireText(properties.getPublicBaseUrl(), "minio.public-base-url");
        if (properties.getMaxAttempts() < 1) {
            throw new IllegalStateException("minio.max-attempts 必须大于等于 1");
        }
    }

    private void requireText(String value, String name) {
        if (!StringUtils.hasText(value)) {
            throw new IllegalStateException("缺少 MinIO 配置：" + name);
        }
    }
}
