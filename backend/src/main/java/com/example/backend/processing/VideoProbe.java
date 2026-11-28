package com.example.backend.processing;

import com.example.backend.config.ProcessingProperties;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.nio.file.Path;
import java.time.Duration;
import java.util.List;

/**
 * 通过 FFprobe 读取视频时长、分辨率与编码信息。
 */
@Component
@RequiredArgsConstructor
public class VideoProbe {

    private final FfmpegRunner runner;

    private final ProcessingProperties properties;

    private final ObjectMapper objectMapper = new ObjectMapper();

    public VideoMetadata probe(Path file) {
        List<String> command = List.of(
                properties.getFfprobePath(),
                "-v", "error",
                "-print_format", "json",
                "-show_format",
                "-show_streams",
                file.toString());
        String output = runner.run(command,
                Duration.ofSeconds(Math.min(properties.getTimeoutSeconds(), 120)));
        try {
            JsonNode root = objectMapper.readTree(output);
            JsonNode videoStream = null;
            for (JsonNode stream : root.path("streams")) {
                if ("video".equals(stream.path("codec_type").asText())) {
                    videoStream = stream;
                    break;
                }
            }
            if (videoStream == null) {
                throw new FfmpegException("视频缺少视频流");
            }
            int width = videoStream.path("width").asInt(0);
            int height = videoStream.path("height").asInt(0);
            String codec = videoStream.path("codec_name").asText("");
            double duration = root.path("format").path("duration").asDouble(0);
            if (duration <= 0) {
                duration = videoStream.path("duration").asDouble(0);
            }
            long size = root.path("format").path("size").asLong(0);
            if (duration <= 0) {
                throw new FfmpegException("无法读取视频时长");
            }
            if (width <= 0 || height <= 0) {
                throw new FfmpegException("无法读取视频分辨率");
            }
            return new VideoMetadata(duration, width, height, codec, size);
        } catch (FfmpegException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new FfmpegException("解析视频元信息失败", exception);
        }
    }
}
