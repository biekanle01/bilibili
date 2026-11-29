package com.example.backend.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 管理员评论操作记录，仅追加，不随评论删除而清理。
 */
@Data
@TableName("admin_comment_operation")
public class AdminCommentOperation {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long commentId;

    private Long videoId;

    private String contentType;

    private String action;

    private String reason;

    private Long operatorUserId;

    private LocalDateTime createdAt;
}
