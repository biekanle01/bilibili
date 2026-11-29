package com.example.backend.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * 启用站内通知 SSE 配置。
 */
@Configuration
@EnableConfigurationProperties(NotificationSseProperties.class)
public class NotificationSseConfig {
}
