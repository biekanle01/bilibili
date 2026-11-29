package com.example.backend.vo;

import java.time.LocalDateTime;

/**
 * 管理员评论操作记录视图。
 */
public record AdminCommentOperationVO(
        String id,
        String commentId,
        String contentType,
        String action,
        String reason,
        String operatorId,
        String operatorNickname,
        LocalDateTime createdAt) {
}
