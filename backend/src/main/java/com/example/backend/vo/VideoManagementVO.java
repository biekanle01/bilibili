package com.example.backend.vo;

import java.time.LocalDateTime;

/**
 * 我的投稿管理条目，仅暴露管理页面需要的字段。
 */
public record VideoManagementVO(
        String id,
        String title,
        String description,
        String coverUrl,
        Integer durationSec,
        Long playCount,
        Long likeCount,
        String categoryId,
        String processingStatus,
        String processingError,
        LocalDateTime createdAt) {
}
