package com.example.backend.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 管理员评论操作记录联表查询行，带出操作人昵称。
 */
@Data
public class AdminCommentOperationRow {

    private Long id;

    private Long commentId;

    private Long videoId;

    private String contentType;

    private String action;

    private String reason;

    private Long operatorUserId;

    private String operatorNickname;

    private LocalDateTime createdAt;
}
