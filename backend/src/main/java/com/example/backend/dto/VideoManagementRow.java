package com.example.backend.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 我的投稿联表查询行，包含点赞统计。
 */
@Data
public class VideoManagementRow {

    private Long id;

    private String title;

    private String description;

    private String coverUrl;

    private Integer durationSec;

    private Long playCount;

    private Long likeCount;

    private Long categoryId;

    private String processingStatus;

    private String processingError;

    private LocalDateTime createdAt;
}
