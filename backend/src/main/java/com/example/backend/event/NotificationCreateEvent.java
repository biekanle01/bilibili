package com.example.backend.event;

import com.example.backend.common.NotificationTargetType;
import com.example.backend.common.NotificationType;

/**
 * 通知创建事件：由互动业务在事务内发布，事务提交后落库。
 */
public record NotificationCreateEvent(
        long recipientId,
        long senderId,
        NotificationType type,
        NotificationTargetType targetType,
        long targetId,
        Long videoId,
        String content) {
}
