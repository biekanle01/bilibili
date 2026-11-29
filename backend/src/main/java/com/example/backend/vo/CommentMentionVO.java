package com.example.backend.vo;

/**
 * 评论中的提及用户：nickname 为提及时的快照，用于匹配正文中的 @文本。
 */
public record CommentMentionVO(
        String userId,
        String nickname) {
}
