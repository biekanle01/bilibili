package com.example.backend.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * 视频上传统计配置注册。
 */
@Configuration
@EnableConfigurationProperties(UploadProperties.class)
public class UploadConfig {
}
