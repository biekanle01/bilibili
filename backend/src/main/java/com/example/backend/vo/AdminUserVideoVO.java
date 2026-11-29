package com.example.backend.vo;

import java.time.LocalDateTime;

/**
 * 管理员用户详情中的最近投稿项。
 */
public record AdminUserVideoVO(
        String id,
        String title,
        String coverUrl,
        long playCount,
        String processingStatus,
        LocalDateTime createdAt) {
}
