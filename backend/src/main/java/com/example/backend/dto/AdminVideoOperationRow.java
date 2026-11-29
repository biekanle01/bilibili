package com.example.backend.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 视频管理操作记录行，联表带出管理员昵称。
 */
@Data
public class AdminVideoOperationRow {

    private Long id;

    private Long videoId;

    private Long adminUserId;

    private String adminNickname;

    private String operationType;

    private String reason;

    private LocalDateTime createdAt;
}
