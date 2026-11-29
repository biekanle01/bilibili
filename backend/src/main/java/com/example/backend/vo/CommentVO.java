package com.example.backend.vo;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 评论展示信息，不包含逻辑删除标记等内部字段。
 */
public record CommentVO(
        String id,
        String videoId,
        String userId,
        String nickname,
        String parentId,
        String parentNickname,
        String content,
        List<CommentMentionVO> mentions,
        LocalDateTime createdAt) {
}
