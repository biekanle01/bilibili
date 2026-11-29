package com.example.backend.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 管理首页最近投稿行，联表带出投稿人昵称，避免 N+1。
 */
@Data
public class AdminRecentVideoRow {

    private Long id;

    private String title;

    private String coverUrl;

    private String processingStatus;

    private String uploaderNickname;

    private LocalDateTime createdAt;
}
