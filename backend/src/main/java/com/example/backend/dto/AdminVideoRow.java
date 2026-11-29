package com.example.backend.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 管理员视频列表行：只包含列表展示所需字段，不包含对象 Key 等存储内部信息。
 */
@Data
public class AdminVideoRow {

    private Long id;

    private String coverUrl;

    private String title;

    private Long userId;

    private String uploaderNickname;

    private LocalDateTime createdAt;

    private String reviewStatus;

    private String processingStatus;

    private String visibilityStatus;
}
