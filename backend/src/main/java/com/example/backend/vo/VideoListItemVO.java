package com.example.backend.vo;

import java.time.LocalDateTime;

/**
 * 视频列表项。
 * id 使用字符串返回，避免前端 JavaScript 大整数精度丢失。
 */
public record VideoListItemVO(
        String id,
        String title,
        String coverUrl,
        Integer durationSec,
        Long playCount,
        String upName,
        LocalDateTime createdAt) {
}
