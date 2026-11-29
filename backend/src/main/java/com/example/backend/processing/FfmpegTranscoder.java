package com.example.backend.processing;

import com.example.backend.config.ProcessingProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Locale;

/**
 * 使用 FFmpeg 生成标准化播放 MP4 与封面图。
 */
@Component
@RequiredArgsConstructor
public class FfmpegTranscoder {

    private final FfmpegRunner runner;

    private final ProcessingProperties properties;

    /**
     * 转码为 H.264 + AAC 的浏览器兼容 MP4，保持比例并补齐偶数尺寸。
     */
    public void transcode(Path input, Path output) {
        List<String> command = List.of(
                properties.getFfmpegPath(),
                "-y",
                "-i", input.toString(),
                "-map", "0:v:0",
                "-map", "0:a:0?",
                "-c:v", "libx264",
                "-preset", "veryfast",
                "-crf", "23",
                "-pix_fmt", "yuv420p",
                "-vf", "scale=trunc(iw/2)*2:trunc(ih/2)*2",
                "-c:a", "aac",
                "-b:a", "128k",
                "-movflags", "+faststart",
                output.toString());
        runner.run(command, Duration.ofSeconds(properties.getTimeoutSeconds()));
    }

    /**
     * 在视频前段提取一帧作为封面，短视频也能安全取帧。
     */
    public void generateCover(Path input, Path cover, double durationSeconds) {
        generateCoverAt(input, cover, coverTimestamp(durationSeconds));
    }

    /**
     * 在指定时间点截取一帧作为封面，供用户自定义封面使用。
     */
    public void generateCoverAt(Path input, Path cover, double timestampSeconds) {
        double timestamp = Math.max(0, timestampSeconds);
        List<String> command = List.of(
                properties.getFfmpegPath(),
                "-y",
                "-ss", String.format(Locale.ROOT, "%.3f", timestamp),
                "-i", input.toString(),
                "-frames:v", "1",
                "-vf", "scale=640:-2",
                "-q:v", "3",
                cover.toString());
        runner.run(command, Duration.ofSeconds(Math.min(properties.getTimeoutSeconds(), 120)));
    }

    static double coverTimestamp(double durationSeconds) {
        if (durationSeconds >= 10) {
            return Math.min(5, durationSeconds * 0.1);
        }
        if (durationSeconds >= 2) {
            return durationSeconds / 2;
        }
        return 0;
    }

    public static void requirePositiveSize(Path file, String label) {
        try {
            if (!Files.isRegularFile(file) || Files.size(file) <= 0) {
                throw new FfmpegException(label + "生成失败：文件不存在或为空");
            }
        } catch (java.io.IOException exception) {
            throw new FfmpegException(label + "生成失败：无法读取文件", exception);
        }
    }
}
