package com.example.backend.vo;

import java.time.LocalDateTime;

/**
 * 视频管理操作记录项。
 */
public record AdminVideoOperationVO(
        String id,
        String videoId,
        String adminUserId,
        String adminNickname,
        String operationType,
        String reason,
        LocalDateTime createdAt) {
}
