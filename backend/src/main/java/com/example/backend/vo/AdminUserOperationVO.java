package com.example.backend.vo;

import java.time.LocalDateTime;

/**
 * 用户管理操作记录视图。
 */
public record AdminUserOperationVO(
        String id,
        String adminUserId,
        String adminNickname,
        String targetUserId,
        String operationType,
        String reason,
        LocalDateTime createdAt) {
}
