package com.example.backend.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 用户管理操作记录行，联表带出管理员昵称。
 */
@Data
public class AdminUserOperationRow {

    private Long id;

    private Long adminUserId;

    private String adminNickname;

    private Long targetUserId;

    private String operationType;

    private String reason;

    private LocalDateTime createdAt;
}
