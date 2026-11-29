package com.example.backend.vo;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 管理员视频详情：复用现有视频详情与清晰度能力，附带审核、可见与统计信息。
 */
public record AdminVideoDetailVO(
        String id,
        String title,
        String description,
        String coverUrl,
        String videoUrl,
        Integer durationSec,
        String userId,
        String uploaderNickname,
        String uploaderUsername,
        String uploaderAvatarUrl,
        LocalDateTime createdAt,
        String categoryId,
        String categoryName,
        String reviewStatus,
        String processingStatus,
        String processingError,
        String visibilityStatus,
        long playCount,
        long likeCount,
        long favoriteCount,
        List<VideoQualityVO> qualities) {
}
