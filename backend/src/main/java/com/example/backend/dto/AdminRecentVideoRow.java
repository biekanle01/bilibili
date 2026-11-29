package com.example.backend.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 管理端最近投稿行：管理首页联表带出投稿人昵称，用户详情带出播放量，避免 N+1。
 */
@Data
public class AdminRecentVideoRow {

    private Long id;

    private String title;

    private String coverUrl;

    private Long playCount;

    private String processingStatus;

    private String uploaderNickname;

    private LocalDateTime createdAt;
}
