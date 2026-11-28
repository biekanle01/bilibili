package com.example.backend.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 视频处理（FFmpeg 转码、封面、元信息）配置。
 */
@Data
@ConfigurationProperties(prefix = "app.processing")
public class ProcessingProperties {

    /**
     * 是否启用后台处理任务。
     */
    private boolean enabled = true;

    /**
     * FFmpeg 可执行文件路径，可为绝对路径或 PATH 中的命令名。
     */
    private String ffmpegPath = "ffmpeg";

    /**
     * FFprobe 可执行文件路径。
     */
    private String ffprobePath = "ffprobe";

    /**
     * 单次 FFmpeg/FFprobe 进程超时时间（秒）。
     */
    private int timeoutSeconds = 600;

    /**
     * 同时运行的 FFmpeg 任务上限。
     */
    private int maxConcurrent = 2;

    /**
     * 单个视频最大处理尝试次数。
     */
    private int maxAttempts = 3;

    /**
     * FAILED 任务自动重试的最小间隔（秒）。
     */
    private int retryDelaySeconds = 60;

    /**
     * PROCESSING 超时后重新排队的时间（秒），用于服务重启恢复。
     */
    private int staleTimeoutSeconds = 600;

    /**
     * 轮询待处理任务的间隔（毫秒）。
     */
    private long pollIntervalMs = 5000;

    /**
     * 临时文件根目录，为空时使用系统临时目录下的 bilibili-processing。
     */
    private String workDir = "";
}
