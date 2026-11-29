package com.example.backend.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.backend.common.BusinessException;
import com.example.backend.common.ErrorCode;
import com.example.backend.common.NotificationTargetType;
import com.example.backend.dto.NotificationRow;
import com.example.backend.entity.UserNotification;
import com.example.backend.event.NotificationCreateEvent;
import com.example.backend.mapper.UserNotificationMapper;
import com.example.backend.realtime.NotificationRealtimeEvent;
import com.example.backend.service.NotificationService;
import com.example.backend.service.UserBlockService;
import com.example.backend.vo.NotificationVO;
import com.example.backend.vo.PageResult;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;

/**
 * 站内通知实现：所有用户维度均使用调用方传入的 JWT 当前用户 ID。
 */
@Service
@RequiredArgsConstructor
public class NotificationServiceImpl implements NotificationService {

    private static final String NOTIFICATION_NOT_FOUND = "通知不存在";
    private static final String NO_PERMISSION = "无权操作该通知";

    private final UserNotificationMapper notificationMapper;
    private final UserBlockService userBlockService;
    private final ApplicationEventPublisher eventPublisher;

    @Override
    @Transactional
    public NotificationVO createNotification(NotificationCreateEvent event) {
        if (event == null || Objects.equals(event.recipientId(), event.senderId())) {
            return null;
        }
        // 拉黑关系中的双方不再产生新的关注、评论等通知；历史通知保留不删除。
        if (userBlockService.hasBlockRelation(event.recipientId(), event.senderId())) {
            return null;
        }
        UserNotification notification = new UserNotification();
        notification.setRecipientId(event.recipientId());
        notification.setSenderId(event.senderId());
        notification.setType(event.type().name());
        notification.setTargetType(event.targetType().name());
        notification.setTargetId(event.targetId());
        notification.setVideoId(event.videoId());
        notification.setContent(event.content());
        notification.setIsRead(0);
        notificationMapper.insert(notification);

        NotificationVO notificationVO = null;
        if (notification.getId() != null) {
            NotificationRow row = notificationMapper.selectRowById(notification.getId());
            if (row != null) {
                notificationVO = toVO(row);
            }
        }
        // 事务提交后再推送 SSE，未读数量以本次事务内的真实查询结果为准。
        eventPublisher.publishEvent(new NotificationRealtimeEvent(
                event.recipientId(), notificationVO, notificationMapper.countUnread(event.recipientId())));
        return notificationVO;
    }

    @Override
    public PageResult<NotificationVO> pageNotifications(long recipientId, int page, int size) {
        Page<NotificationRow> result = notificationMapper.selectPageByRecipient(
                new Page<>(page, size), recipientId);
        List<NotificationVO> list = result.getRecords().stream()
                .map(this::toVO)
                .toList();
        boolean hasMore = (long) page * size < result.getTotal();
        return new PageResult<>(list, result.getCurrent(), result.getSize(), result.getTotal(), hasMore);
    }

    @Override
    public long countUnread(long recipientId) {
        return notificationMapper.countUnread(recipientId);
    }

    @Override
    @Transactional
    public void markRead(long notificationId, long recipientId) {
        UserNotification notification = notificationMapper.selectById(notificationId);
        if (notification == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, NOTIFICATION_NOT_FOUND);
        }
        if (!Objects.equals(notification.getRecipientId(), recipientId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN, NO_PERMISSION);
        }
        if (!Integer.valueOf(1).equals(notification.getIsRead())) {
            notificationMapper.markRead(notificationId, recipientId);
            publishUnreadCount(recipientId);
        }
    }

    @Override
    @Transactional
    public void markAllRead(long recipientId) {
        notificationMapper.markAllRead(recipientId);
        publishUnreadCount(recipientId);
    }

    private void publishUnreadCount(long recipientId) {
        eventPublisher.publishEvent(new NotificationRealtimeEvent(
                recipientId, null, notificationMapper.countUnread(recipientId)));
    }

    private NotificationVO toVO(NotificationRow row) {
        String targetId = String.valueOf(row.getTargetId());
        String videoId = NotificationTargetType.VIDEO.name().equals(row.getTargetType())
                ? targetId
                : (row.getVideoId() == null ? null : String.valueOf(row.getVideoId()));
        return new NotificationVO(
                String.valueOf(row.getId()),
                row.getType(),
                row.getTargetType(),
                targetId,
                videoId,
                row.getSenderId() == null ? null : String.valueOf(row.getSenderId()),
                row.getSenderNickname(),
                row.getSenderAvatarUrl(),
                row.getContent(),
                Integer.valueOf(1).equals(row.getIsRead()),
                row.getCreatedAt());
    }
}
