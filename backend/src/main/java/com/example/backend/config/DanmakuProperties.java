package com.example.backend.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 弹幕业务配置。
 */
@Data
@ConfigurationProperties(prefix = "app.danmaku")
public class DanmakuProperties {

    /**
     * 单条弹幕最大字符数（Unicode 码点）。
     */
    private int maxContentLength = 100;

    /**
     * 同一用户两次发送的最小间隔（毫秒）。
     */
    private long minIntervalMs = 1000;

    /**
     * 频率限制时间窗（秒）。
     */
    private int rateWindowSeconds = 300;

    /**
     * 时间窗内同一用户最多发送条数。
     */
    private int maxPerWindow = 20;

    /**
     * 重复内容检测时间窗（秒）。
     */
    private int duplicateWindowSeconds = 30;

    /**
     * 查询窗口默认跨度（毫秒）。
     */
    private long defaultQueryWindowMs = 30_000;

    /**
     * 查询窗口最大跨度（毫秒）。
     */
    private long maxQueryWindowMs = 60_000;

    /**
     * 单次查询最大返回条数。
     */
    private int maxQueryLimit = 500;
}
