package com.example.backend.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 视频评论实体。
 */
@Data
@TableName("video_comment")
public class VideoComment {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long videoId;

    private Long userId;

    @TableField("parent_comment_id")
    private Long parentId;

    private String content;

    private LocalDateTime createdAt;

    @TableLogic
    private Integer isDeleted;
}
