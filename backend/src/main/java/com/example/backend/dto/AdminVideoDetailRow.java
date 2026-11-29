package com.example.backend.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 管理员视频详情行：视频资料、投稿用户、分类与统计，不包含存储凭证。
 */
@Data
public class AdminVideoDetailRow {

    private Long id;

    private String title;

    private String description;

    private String coverUrl;

    private String videoUrl;

    private Integer durationSec;

    private Long userId;

    private String uploaderNickname;

    private String uploaderUsername;

    private String uploaderAvatarUrl;

    private LocalDateTime createdAt;

    private Long categoryId;

    private String categoryName;

    private String reviewStatus;

    private String processingStatus;

    private String processingError;

    private String visibilityStatus;

    private Long playCount;

    private Long likeCount;

    private Long favoriteCount;
}
