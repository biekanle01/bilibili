package com.example.backend.processing;

import com.example.backend.config.ProcessingProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * 以参数列表方式执行 FFmpeg/FFprobe，禁止 shell 拼接，统一处理超时与输出。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class FfmpegRunner {

    private static final int MAX_LOG_CHARS = 4000;

    private final ProcessingProperties properties;

    /**
     * 执行命令，返回截断后的输出；失败或超时抛出 {@link FfmpegException}。
     */
    public String run(List<String> command, Duration timeout) {
        Path logFile = null;
        try {
            logFile = Files.createTempFile("ffmpeg-", ".log");
            ProcessBuilder builder = new ProcessBuilder(new ArrayList<>(command));
            builder.redirectErrorStream(true);
            builder.redirectOutput(logFile.toFile());

            Process process;
            try {
                process = builder.start();
            } catch (IOException exception) {
                throw new FfmpegException("FFmpeg 不可用，请检查可执行文件配置：" + command.get(0), exception);
            }

            boolean finished = process.waitFor(Math.max(1, timeout.toMillis()), TimeUnit.MILLISECONDS);
            if (!finished) {
                process.destroyForcibly();
                process.waitFor(5, TimeUnit.SECONDS);
                throw new FfmpegException("视频处理超时（" + timeout.toSeconds() + " 秒）");
            }
            String output = readAll(logFile);
            if (process.exitValue() != 0) {
                throw new FfmpegException("FFmpeg 处理失败（exit=" + process.exitValue() + "）："
                        + tail(output, MAX_LOG_CHARS));
            }
            return output.trim();
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new FfmpegException("视频处理被中断", exception);
        } catch (IOException exception) {
            throw new FfmpegException("无法创建或读取 FFmpeg 日志", exception);
        } finally {
            if (logFile != null) {
                try {
                    Files.deleteIfExists(logFile);
                } catch (IOException exception) {
                    log.warn("删除 FFmpeg 日志失败：{}", logFile, exception);
                }
            }
        }
    }

    private String readAll(Path logFile) {
        try {
            return Files.readString(logFile, StandardCharsets.UTF_8);
        } catch (IOException exception) {
            return "";
        }
    }

    private String tail(String content, int maxChars) {
        if (content.length() <= maxChars) {
            return content.trim();
        }
        return content.substring(content.length() - maxChars).trim();
    }

    public ProcessingProperties getProperties() {
        return properties;
    }
}
