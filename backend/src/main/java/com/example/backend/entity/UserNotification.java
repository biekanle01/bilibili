package com.example.backend.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 站内通知实体：接收者、触发者、通知类型与关联业务对象。
 */
@Data
@TableName("user_notification")
public class UserNotification {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long recipientId;

    private Long senderId;

    private String type;

    private String targetType;

    private Long targetId;

    private Long videoId;

    private String content;

    private Integer isRead;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    @TableLogic
    private Integer isDeleted;
}
