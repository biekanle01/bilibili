package com.example.backend.service.impl;

import com.example.backend.common.AvatarReviewStatus;
import com.example.backend.common.BusinessException;
import com.example.backend.common.ErrorCode;
import com.example.backend.config.AvatarProperties;
import com.example.backend.entity.User;
import com.example.backend.entity.UserAvatarHistory;
import com.example.backend.mapper.UserAvatarHistoryMapper;
import com.example.backend.mapper.UserMapper;
import com.example.backend.storage.StorageService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AvatarHistoryServiceImplTest {

    private UserMapper userMapper;
    private UserAvatarHistoryMapper historyMapper;
    private StorageService storageService;
    private AvatarHistoryServiceImpl service;

    @BeforeEach
    void setUp() {
        userMapper = mock(UserMapper.class);
        historyMapper = mock(UserAvatarHistoryMapper.class);
        storageService = mock(StorageService.class);
        AvatarProperties properties = new AvatarProperties();
        properties.setMaxHistoryRecords(20);
        service = new AvatarHistoryServiceImpl(userMapper, historyMapper, storageService, properties);
    }

    @Test
    void restore_pendingAvatarShouldBeRejected() {
        when(historyMapper.selectById(1L)).thenReturn(history(1L, 5L, AvatarReviewStatus.PENDING, false));

        assertThatThrownBy(() -> service.restore(5L, 1L, 0))
                .isInstanceOf(BusinessException.class)
                .satisfies(error -> org.assertj.core.api.Assertions
                        .assertThat(((BusinessException) error).getErrorCode())
                        .isEqualTo(ErrorCode.AVATAR_PENDING_REVIEW));
        verify(userMapper, never()).updateAvatar(anyLong(), anyString(), anyInt());
    }

    @Test
    void restore_rejectedAvatarShouldBeRejected() {
        when(historyMapper.selectById(1L)).thenReturn(history(1L, 5L, AvatarReviewStatus.REJECTED, false));

        assertThatThrownBy(() -> service.restore(5L, 1L, 0))
                .isInstanceOf(BusinessException.class)
                .satisfies(error -> org.assertj.core.api.Assertions
                        .assertThat(((BusinessException) error).getErrorCode())
                        .isEqualTo(ErrorCode.AVATAR_REVIEW_REJECTED));
    }

    @Test
    void restore_approvedAvatarShouldApplyWithOptimisticLock() {
        UserAvatarHistory pending = history(1L, 5L, AvatarReviewStatus.APPROVED, false);
        when(historyMapper.selectById(1L)).thenReturn(pending);
        when(userMapper.updateAvatar(5L, pending.getAvatarUrl(), 2)).thenReturn(1);

        service.restore(5L, 1L, 2);

        verify(userMapper).updateAvatar(5L, pending.getAvatarUrl(), 2);
        verify(historyMapper).clearCurrent(5L);
        verify(historyMapper).markCurrent(1L, 5L);
    }

    @Test
    void restore_shouldRejectStaleVersion() {
        UserAvatarHistory pending = history(1L, 5L, AvatarReviewStatus.APPROVED, false);
        when(historyMapper.selectById(1L)).thenReturn(pending);
        when(userMapper.updateAvatar(5L, pending.getAvatarUrl(), 1)).thenReturn(0);

        assertThatThrownBy(() -> service.restore(5L, 1L, 1))
                .isInstanceOf(BusinessException.class)
                .satisfies(error -> org.assertj.core.api.Assertions
                        .assertThat(((BusinessException) error).getErrorCode())
                        .isEqualTo(ErrorCode.PROFILE_VERSION_CONFLICT));
    }

    @Test
    void delete_currentAvatarShouldBeRefused() {
        when(historyMapper.selectById(1L)).thenReturn(history(1L, 5L, AvatarReviewStatus.APPROVED, true));

        assertThatThrownBy(() -> service.delete(5L, 1L))
                .isInstanceOf(BusinessException.class);
        verify(historyMapper, never()).deleteById(anyLong());
    }

    @Test
    void delete_historyAvatarShouldRemoveRecordAndObject() {
        UserAvatarHistory item = history(1L, 5L, AvatarReviewStatus.APPROVED, false);
        when(historyMapper.selectById(1L)).thenReturn(item);

        service.delete(5L, 1L);

        verify(historyMapper).deleteById(1L);
        verify(storageService).delete(item.getObjectKey());
    }

    private UserAvatarHistory history(long id, long userId, AvatarReviewStatus status, boolean current) {
        UserAvatarHistory history = new UserAvatarHistory();
        history.setId(id);
        history.setUserId(userId);
        history.setObjectKey("avatars/" + userId + "/" + id + ".png");
        history.setAvatarUrl("http://localhost:9000/bilibili-media/avatars/" + userId + "/" + id + ".png");
        history.setImageFormat("png");
        history.setFileSize(100L);
        history.setReviewStatus(status.name());
        history.setIsCurrent(current ? 1 : 0);
        history.setCreatedAt(LocalDateTime.now());
        return history;
    }
}
