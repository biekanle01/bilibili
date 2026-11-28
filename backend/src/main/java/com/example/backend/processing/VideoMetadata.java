package com.example.backend.processing;

/**
 * 视频元信息。
 */
public record VideoMetadata(
        double durationSeconds,
        int width,
        int height,
        String codec,
        long fileSize) {
}
