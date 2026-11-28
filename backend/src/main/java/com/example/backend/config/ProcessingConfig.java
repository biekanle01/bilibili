package com.example.backend.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 视频处理配置：注册配置项并启用后台调度。
 */
@Configuration
@EnableScheduling
@EnableConfigurationProperties(ProcessingProperties.class)
public class ProcessingConfig {
}
