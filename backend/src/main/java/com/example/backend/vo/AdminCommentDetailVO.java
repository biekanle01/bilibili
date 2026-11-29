package com.example.backend.vo;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 管理员评论详情视图：完整内容、作者、视频、父评论与相关回复。
 */
public record AdminCommentDetailVO(
        String id,
        String content,
        String userId,
        String nickname,
        String avatarUrl,
        String videoId,
        String videoTitle,
        boolean deleted,
        LocalDateTime createdAt,
        AdminCommentContextVO parent,
        List<AdminCommentContextVO> replies) {
}
