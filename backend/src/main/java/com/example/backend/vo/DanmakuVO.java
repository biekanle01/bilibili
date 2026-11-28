package com.example.backend.vo;

import java.time.LocalDateTime;

/**
 * 弹幕展示信息。
 */
public record DanmakuVO(
        String id,
        String videoId,
        String userId,
        String content,
        long timeOffsetMs,
        String type,
        String color,
        String fontSize,
        LocalDateTime createdAt) {
}
