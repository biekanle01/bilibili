package com.example.backend.dto;

import lombok.Data;

/**
 * 评论提及关系查询行。
 */
@Data
public class CommentMentionRow {

    private Long commentId;

    private Long mentionedUserId;

    private String mentionedNickname;
}
