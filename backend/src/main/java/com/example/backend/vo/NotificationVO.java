package com.example.backend.vo;

import java.time.LocalDateTime;

/**
 * 通知展示信息：只暴露触发用户公开资料与业务关联 ID。
 */
public record NotificationVO(
        String id,
        String type,
        String targetType,
        String targetId,
        String videoId,
        String senderId,
        String senderNickname,
        String senderAvatarUrl,
        String content,
        boolean read,
        LocalDateTime createdAt) {
}
