package com.example.backend.vo;

import java.time.LocalDateTime;

/**
 * 评论上下文视图：用于父评论与回复列表，帮助管理员判断违规内容。
 */
public record AdminCommentContextVO(
        String id,
        String userId,
        String nickname,
        String content,
        boolean deleted,
        LocalDateTime createdAt) {
}
