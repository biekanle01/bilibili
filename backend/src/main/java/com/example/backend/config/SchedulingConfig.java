package com.example.backend.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 启用 Spring 定时任务，用于过期上传任务清理。
 */
@Configuration
@EnableScheduling
public class SchedulingConfig {
}
