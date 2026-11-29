package com.example.backend.vo;

import java.time.LocalDateTime;

/**
 * 管理员视频列表项，只暴露必要字段。
 */
public record AdminVideoListVO(
        String id,
        String coverUrl,
        String title,
        String userId,
        String uploaderNickname,
        LocalDateTime createdAt,
        String reviewStatus,
        String processingStatus,
        String visibilityStatus) {
}
