package com.example.backend.processing;

/**
 * 单个清晰度生成目标，尺寸保持原视频宽高比并取偶数。
 */
public record QualityTarget(
        String label,
        int rank,
        int width,
        int height,
        int targetShortSide,
        boolean portrait) {
}
