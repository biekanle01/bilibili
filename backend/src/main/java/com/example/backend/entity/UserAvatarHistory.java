package com.example.backend.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 头像历史记录：当前头像与历史头像解耦，携带审核状态。
 */
@Data
@TableName("user_avatar_history")
public class UserAvatarHistory {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long userId;

    private String objectKey;

    private String avatarUrl;

    private String imageFormat;

    private Long fileSize;

    private Integer width;

    private Integer height;

    private String reviewStatus;

    private String reviewNote;

    private Integer isCurrent;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
