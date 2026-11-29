package com.example.backend.vo;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 视频详情。
 * id 使用字符串返回，避免前端 JavaScript 大整数精度丢失。
 */
public record VideoDetailVO(
        String id,
        String userId,
        String title,
        String coverUrl,
        String videoUrl,
        Integer durationSec,
        Long playCount,
        String upName,
        String description,
        LocalDateTime createdAt,
        List<VideoQualityVO> qualities) {
}
