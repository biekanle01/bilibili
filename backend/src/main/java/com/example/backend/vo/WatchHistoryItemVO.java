package com.example.backend.vo;

import java.time.LocalDateTime;

/**
 * 观看历史条目。
 * id 与 videoId 使用字符串返回，避免前端 JavaScript 大整数精度丢失。
 */
public record WatchHistoryItemVO(
        String id,
        String videoId,
        String title,
        String coverUrl,
        String upName,
        Integer durationSec,
        Integer progressSeconds,
        LocalDateTime lastWatchedAt) {
}
