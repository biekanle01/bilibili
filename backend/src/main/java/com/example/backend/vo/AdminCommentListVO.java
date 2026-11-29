package com.example.backend.vo;

import java.time.LocalDateTime;

/**
 * 管理员评论列表视图，仅包含列表展示所需字段。
 */
public record AdminCommentListVO(
        String id,
        String content,
        String userId,
        String nickname,
        String videoId,
        String videoTitle,
        String parentId,
        boolean deleted,
        LocalDateTime createdAt) {
}
