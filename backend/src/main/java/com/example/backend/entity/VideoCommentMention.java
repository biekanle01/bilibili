package com.example.backend.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * <p>
 * 评论提及用户关系
 * </p>
 *
 * @author backend
 * @since 2026-11-29
 */
@Getter
@Setter
@ToString
@TableName("video_comment_mention")
public class VideoCommentMention implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 评论 ID
     */
    private Long commentId;

    /**
     * 被提及用户 ID
     */
    private Long mentionedUserId;

    /**
     * 提及时的昵称快照，用于匹配评论正文
     */
    private String mentionedNickname;

    /**
     * 创建时间
     */
    private LocalDateTime createdAt;
}
