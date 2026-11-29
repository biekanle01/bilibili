package com.example.backend.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 管理员查看用户最近投稿的视频行。
 */
@Data
public class AdminRecentVideoRow {

    private Long id;

    private String title;

    private String coverUrl;

    private Long playCount;

    private String processingStatus;

    private LocalDateTime createdAt;
}
