package com.example.backend.vo;

/**
 * 单个可播放清晰度版本。
 */
public record VideoQualityVO(
        String label,
        Integer width,
        Integer height,
        String url,
        Long fileSize) {
}
