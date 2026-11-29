package com.example.backend.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 通知列表联表查询行：附带触发用户的公开资料。
 */
@Data
public class NotificationRow {

    private Long id;

    private Long senderId;

    private String senderNickname;

    private String senderAvatarUrl;

    private String type;

    private String targetType;

    private Long targetId;

    private Long videoId;

    private String content;

    private Integer isRead;

    private LocalDateTime createdAt;
}
