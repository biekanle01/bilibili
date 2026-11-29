package com.example.backend.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.backend.common.BusinessException;
import com.example.backend.common.ErrorCode;
import com.example.backend.common.NotificationTargetType;
import com.example.backend.common.NotificationType;
import com.example.backend.dto.NotificationRow;
import com.example.backend.entity.UserNotification;
import com.example.backend.event.NotificationCreateEvent;
import com.example.backend.mapper.UserNotificationMapper;
import com.example.backend.realtime.NotificationRealtimeEvent;
import com.example.backend.service.UserBlockService;
import com.example.backend.vo.NotificationVO;
import com.example.backend.vo.PageResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class NotificationServiceImplTest {

    private UserNotificationMapper notificationMapper;
    private UserBlockService userBlockService;
    private ApplicationEventPublisher eventPublisher;
    private NotificationServiceImpl notificationService;

    @BeforeEach
    void setUp() {
        notificationMapper = mock(UserNotificationMapper.class);
        userBlockService = mock(UserBlockService.class);
        eventPublisher = mock(ApplicationEventPublisher.class);
        notificationService = new NotificationServiceImpl(notificationMapper, userBlockService, eventPublisher);
    }

    @Test
    void createNotification_shouldSkipBlockedRelation() {
        when(userBlockService.hasBlockRelation(2L, 1L)).thenReturn(true);
        NotificationCreateEvent event = new NotificationCreateEvent(
                2L, 1L, NotificationType.VIDEO_LIKE, NotificationTargetType.VIDEO, 10L, null, null);

        notificationService.createNotification(event);

        verify(notificationMapper, never()).insert(any(UserNotification.class));
    }

    @Test
    void createNotification_shouldPersistEventFields() {
        NotificationCreateEvent event = new NotificationCreateEvent(
                2L, 1L, NotificationType.VIDEO_LIKE, NotificationTargetType.VIDEO, 10L, null, null);

        notificationService.createNotification(event);

        ArgumentCaptor<UserNotification> captor = ArgumentCaptor.forClass(UserNotification.class);
        verify(notificationMapper).insert(captor.capture());
        UserNotification saved = captor.getValue();
        assertThat(saved.getRecipientId()).isEqualTo(2L);
        assertThat(saved.getSenderId()).isEqualTo(1L);
        assertThat(saved.getType()).isEqualTo("VIDEO_LIKE");
        assertThat(saved.getTargetType()).isEqualTo("VIDEO");
        assertThat(saved.getTargetId()).isEqualTo(10L);
        assertThat(saved.getIsRead()).isZero();
    }

    @Test
    void createNotification_shouldSkipSelfNotification() {
        NotificationCreateEvent event = new NotificationCreateEvent(
                1L, 1L, NotificationType.USER_FOLLOW, NotificationTargetType.USER, 1L, null, null);

        notificationService.createNotification(event);

        verify(notificationMapper, never()).insert(any(UserNotification.class));
    }

    @Test
    void createNotification_shouldPublishRealtimeEventWithPersistedNotification() {
        NotificationCreateEvent event = new NotificationCreateEvent(
                2L, 1L, NotificationType.VIDEO_LIKE, NotificationTargetType.VIDEO, 10L, null, null);
        doAnswer(invocation -> {
            UserNotification saved = invocation.getArgument(0);
            saved.setId(9L);
            return 1;
        }).when(notificationMapper).insert(any(UserNotification.class));
        when(notificationMapper.selectRowById(9L))
                .thenReturn(row(9L, NotificationType.VIDEO_LIKE, NotificationTargetType.VIDEO, 10L, null));
        when(notificationMapper.countUnread(2L)).thenReturn(3L);

        NotificationVO result = notificationService.createNotification(event);

        assertThat(result).isNotNull();
        assertThat(result.id()).isEqualTo("9");
        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);
        verify(eventPublisher).publishEvent(captor.capture());
        NotificationRealtimeEvent realtimeEvent = (NotificationRealtimeEvent) captor.getValue();
        assertThat(realtimeEvent.recipientId()).isEqualTo(2L);
        assertThat(realtimeEvent.notification()).isNotNull();
        assertThat(realtimeEvent.notification().id()).isEqualTo("9");
        assertThat(realtimeEvent.unreadCount()).isEqualTo(3L);
    }

    @Test
    void createNotification_shouldStillPersistWhenNotificationHasNoRealtimePayload() {
        NotificationCreateEvent event = new NotificationCreateEvent(
                2L, 1L, NotificationType.VIDEO_LIKE, NotificationTargetType.VIDEO, 10L, null, null);

        NotificationVO result = notificationService.createNotification(event);

        assertThat(result).isNull();
        verify(notificationMapper).insert(any(UserNotification.class));
        verify(eventPublisher).publishEvent(any(NotificationRealtimeEvent.class));
    }

    @Test
    void pageNotifications_shouldMapVideoAndCommentTargets() {
        NotificationRow like = row(9L, NotificationType.VIDEO_LIKE, NotificationTargetType.VIDEO, 10L, null);
        NotificationRow reply = row(8L, NotificationType.COMMENT_REPLY, NotificationTargetType.COMMENT, 5L, 10L);
        reply.setContent("回复内容");
        Page<NotificationRow> mockPage = new Page<>(2, 20, 41);
        mockPage.setRecords(List.of(like, reply));
        when(notificationMapper.selectPageByRecipient(any(), eq(7L))).thenReturn(mockPage);

        PageResult<NotificationVO> result = notificationService.pageNotifications(7L, 2, 20);

        assertThat(result.total()).isEqualTo(41);
        assertThat(result.hasMore()).isTrue();
        assertThat(result.list()).hasSize(2);
        assertThat(result.list().get(0).targetId()).isEqualTo("10");
        assertThat(result.list().get(0).videoId()).isEqualTo("10");
        assertThat(result.list().get(1).targetId()).isEqualTo("5");
        assertThat(result.list().get(1).videoId()).isEqualTo("10");
        assertThat(result.list().get(1).senderNickname()).isEqualTo("爱丽丝");
    }

    @Test
    void pageNotifications_shouldTolerateDeletedSender() {
        NotificationRow row = row(7L, NotificationType.VIDEO_COMMENT, NotificationTargetType.VIDEO, 10L, null);
        row.setSenderNickname(null);
        row.setSenderAvatarUrl(null);
        Page<NotificationRow> mockPage = new Page<>(1, 20, 1);
        mockPage.setRecords(List.of(row));
        when(notificationMapper.selectPageByRecipient(any(), eq(7L))).thenReturn(mockPage);

        PageResult<NotificationVO> result = notificationService.pageNotifications(7L, 1, 20);

        assertThat(result.list()).hasSize(1);
        assertThat(result.list().get(0).senderNickname()).isNull();
        assertThat(result.list().get(0).videoId()).isEqualTo("10");
    }

    @Test
    void countUnread_shouldDelegateToMapper() {
        when(notificationMapper.countUnread(7L)).thenReturn(4L);

        assertThat(notificationService.countUnread(7L)).isEqualTo(4L);
    }

    @Test
    void markRead_shouldRejectMissingNotification() {
        when(notificationMapper.selectById(5L)).thenReturn(null);

        BusinessException exception = exceptionOf(() -> notificationService.markRead(5L, 7L));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.NOT_FOUND);
    }

    @Test
    void markRead_shouldRejectOtherRecipient() {
        UserNotification notification = notification(5L, 2L, 0);
        when(notificationMapper.selectById(5L)).thenReturn(notification);

        BusinessException exception = exceptionOf(() -> notificationService.markRead(5L, 7L));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.FORBIDDEN);
        verify(notificationMapper, never()).markRead(5L, 7L);
    }

    @Test
    void markRead_shouldUpdateOwnUnreadNotification() {
        when(notificationMapper.selectById(5L)).thenReturn(notification(5L, 7L, 0));
        when(notificationMapper.countUnread(7L)).thenReturn(2L);

        notificationService.markRead(5L, 7L);

        verify(notificationMapper).markRead(5L, 7L);
        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);
        verify(eventPublisher).publishEvent(captor.capture());
        NotificationRealtimeEvent realtimeEvent = (NotificationRealtimeEvent) captor.getValue();
        assertThat(realtimeEvent.notification()).isNull();
        assertThat(realtimeEvent.unreadCount()).isEqualTo(2L);
    }

    @Test
    void markRead_shouldSkipAlreadyReadNotification() {
        when(notificationMapper.selectById(5L)).thenReturn(notification(5L, 7L, 1));

        notificationService.markRead(5L, 7L);

        verify(notificationMapper, never()).markRead(5L, 7L);
        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    void markAllRead_shouldUpdateAllForRecipientAndPublishUnreadCount() {
        when(notificationMapper.countUnread(7L)).thenReturn(0L);

        notificationService.markAllRead(7L);

        verify(notificationMapper).markAllRead(7L);
        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);
        verify(eventPublisher).publishEvent(captor.capture());
        NotificationRealtimeEvent realtimeEvent = (NotificationRealtimeEvent) captor.getValue();
        assertThat(realtimeEvent.unreadCount()).isZero();
    }

    private NotificationRow row(long id, NotificationType type, NotificationTargetType targetType,
                                long targetId, Long videoId) {
        NotificationRow row = new NotificationRow();
        row.setId(id);
        row.setSenderId(1L);
        row.setSenderNickname("爱丽丝");
        row.setSenderAvatarUrl("https://example.com/avatar.jpg");
        row.setType(type.name());
        row.setTargetType(targetType.name());
        row.setTargetId(targetId);
        row.setVideoId(videoId);
        row.setIsRead(0);
        row.setCreatedAt(LocalDateTime.of(2026, 11, 29, 10, 0));
        return row;
    }

    private UserNotification notification(long id, long recipientId, int isRead) {
        UserNotification notification = new UserNotification();
        notification.setId(id);
        notification.setRecipientId(recipientId);
        notification.setIsRead(isRead);
        return notification;
    }

    private BusinessException exceptionOf(Runnable action) {
        try {
            action.run();
        } catch (BusinessException exception) {
            return exception;
        }
        throw new AssertionError("预期抛出 BusinessException");
    }
}
