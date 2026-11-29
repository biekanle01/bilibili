package com.example.backend.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.backend.common.BusinessException;
import com.example.backend.common.ErrorCode;
import com.example.backend.common.NotificationTargetType;
import com.example.backend.common.NotificationType;
import com.example.backend.dto.UserSummaryRow;
import com.example.backend.entity.User;
import com.example.backend.event.NotificationCreateEvent;
import com.example.backend.event.NotificationPublisher;
import com.example.backend.mapper.UserFollowMapper;
import com.example.backend.mapper.UserMapper;
import com.example.backend.service.UserBlockService;
import com.example.backend.vo.PageResult;
import com.example.backend.vo.UserSummaryVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UserFollowServiceImplTest {

    private UserFollowMapper followMapper;
    private UserMapper userMapper;
    private NotificationPublisher notificationPublisher;
    private UserBlockService userBlockService;
    private UserFollowServiceImpl followService;

    @BeforeEach
    void setUp() {
        followMapper = mock(UserFollowMapper.class);
        userMapper = mock(UserMapper.class);
        notificationPublisher = mock(NotificationPublisher.class);
        userBlockService = mock(UserBlockService.class);
        followService = new UserFollowServiceImpl(followMapper, userMapper, notificationPublisher,
                userBlockService);
    }

    @Test
    void follow_shouldRejectWhenBlockRelationExists() {
        when(userMapper.selectById(2L)).thenReturn(user(2L, "目标用户"));
        when(userBlockService.hasBlockRelation(1L, 2L)).thenReturn(true);

        BusinessException exception = exceptionOf(() -> followService.follow(1L, 2L));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.FORBIDDEN);
        verify(followMapper, never()).upsertFollow(anyLong(), anyLong());
    }

    @Test
    void isFollowing_shouldHideRelationWhenBlocked() {
        when(userBlockService.hasBlockRelation(1L, 2L)).thenReturn(true);

        assertThat(followService.isFollowing(1L, 2L)).isFalse();
        verify(followMapper, never()).countActive(anyLong(), anyLong());
    }

    @Test
    void follow_shouldUpsertForExistingTarget() {
        when(userMapper.selectById(2L)).thenReturn(user(2L, "目标用户"));

        followService.follow(1L, 2L);

        verify(followMapper).upsertFollow(1L, 2L);
    }

    @Test
    void follow_shouldBeIdempotentOnRepeatedCalls() {
        when(userMapper.selectById(2L)).thenReturn(user(2L, "目标用户"));

        followService.follow(1L, 2L);
        followService.follow(1L, 2L);

        verify(followMapper, times(2)).upsertFollow(1L, 2L);
    }

    @Test
    void follow_shouldRejectSelfFollow() {
        BusinessException exception = exceptionOf(() -> followService.follow(1L, 1L));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.BAD_REQUEST);
        verify(followMapper, never()).upsertFollow(anyLong(), anyLong());
    }

    @Test
    void follow_shouldRejectMissingTarget() {
        when(userMapper.selectById(9L)).thenReturn(null);

        BusinessException exception = exceptionOf(() -> followService.follow(1L, 9L));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.NOT_FOUND);
        verify(followMapper, never()).upsertFollow(anyLong(), anyLong());
    }

    @Test
    void unfollow_shouldSoftDeleteForCurrentUser() {
        when(userMapper.selectById(2L)).thenReturn(user(2L, "目标用户"));

        followService.unfollow(1L, 2L);

        verify(followMapper).softDeleteFollow(1L, 2L);
    }

    @Test
    void unfollow_shouldRejectMissingTarget() {
        when(userMapper.selectById(9L)).thenReturn(null);

        BusinessException exception = exceptionOf(() -> followService.unfollow(1L, 9L));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.NOT_FOUND);
        verify(followMapper, never()).softDeleteFollow(anyLong(), anyLong());
    }

    @Test
    void isFollowing_shouldUseActiveRelation() {
        when(followMapper.countActive(1L, 2L)).thenReturn(1L);

        assertThat(followService.isFollowing(1L, 2L)).isTrue();
    }

    @Test
    void countsShouldDelegateToMapper() {
        when(followMapper.countFollowing(7L)).thenReturn(3L);
        when(followMapper.countFollowers(7L)).thenReturn(5L);

        assertThat(followService.countFollowing(7L)).isEqualTo(3);
        assertThat(followService.countFollowers(7L)).isEqualTo(5);
    }

    @Test
    void pageFollowing_shouldMapRowsAndPagingInfo() {
        Page<UserSummaryRow> mockPage = new Page<>(1, 10, 12);
        mockPage.setRecords(List.of(row(2L, "用户二", true)));
        when(followMapper.selectFollowing(any(), eq(1L))).thenReturn(mockPage);

        PageResult<UserSummaryVO> result = followService.pageFollowing(1L, 1, 10);

        assertThat(result.list()).hasSize(1);
        assertThat(result.list().get(0).id()).isEqualTo("2");
        assertThat(result.list().get(0).followed()).isTrue();
        assertThat(result.total()).isEqualTo(12);
        assertThat(result.hasMore()).isTrue();
    }

    @Test
    void pageFollowers_shouldMapFollowedFlag() {
        Page<UserSummaryRow> mockPage = new Page<>(1, 10, 1);
        mockPage.setRecords(List.of(row(3L, "粉丝", false)));
        when(followMapper.selectFollowers(any(), eq(7L))).thenReturn(mockPage);

        PageResult<UserSummaryVO> result = followService.pageFollowers(7L, 1, 10);

        assertThat(result.list().get(0).id()).isEqualTo("3");
        assertThat(result.list().get(0).followed()).isFalse();
    }

    @Test
    void follow_shouldPublishNotificationOnFirstFollow() {
        when(userMapper.selectById(2L)).thenReturn(user(2L, "目标用户"));
        when(followMapper.countActive(1L, 2L)).thenReturn(0L);

        followService.follow(1L, 2L);

        ArgumentCaptor<NotificationCreateEvent> captor = ArgumentCaptor.forClass(NotificationCreateEvent.class);
        verify(notificationPublisher).publishAfterCommit(captor.capture());
        NotificationCreateEvent event = captor.getValue();
        assertThat(event.recipientId()).isEqualTo(2L);
        assertThat(event.senderId()).isEqualTo(1L);
        assertThat(event.type()).isEqualTo(NotificationType.USER_FOLLOW);
        assertThat(event.targetType()).isEqualTo(NotificationTargetType.USER);
        assertThat(event.targetId()).isEqualTo(1L);
    }

    @Test
    void follow_shouldNotPublishNotificationOnRepeatedFollow() {
        when(userMapper.selectById(2L)).thenReturn(user(2L, "目标用户"));
        when(followMapper.countActive(1L, 2L)).thenReturn(0L, 1L);

        followService.follow(1L, 2L);
        followService.follow(1L, 2L);

        verify(notificationPublisher, times(1)).publishAfterCommit(any());
    }

    private User user(long id, String nickname) {
        User user = new User();
        user.setId(id);
        user.setNickname(nickname);
        return user;
    }

    private UserSummaryRow row(long id, String nickname, boolean followed) {
        UserSummaryRow row = new UserSummaryRow();
        row.setId(id);
        row.setNickname(nickname);
        row.setAvatarUrl("https://example.com/avatar/" + id + ".jpg");
        row.setBio("简介");
        row.setFollowed(followed);
        return row;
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
