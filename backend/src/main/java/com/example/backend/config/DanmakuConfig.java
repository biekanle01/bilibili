package com.example.backend.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * 弹幕配置：注册配置项。
 */
@Configuration
@EnableConfigurationProperties(DanmakuProperties.class)
public class DanmakuConfig {
}
