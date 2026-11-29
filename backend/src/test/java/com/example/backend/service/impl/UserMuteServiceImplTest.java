package com.example.backend.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.backend.common.BusinessException;
import com.example.backend.common.ErrorCode;
import com.example.backend.dto.UserSummaryRow;
import com.example.backend.entity.User;
import com.example.backend.mapper.UserMapper;
import com.example.backend.mapper.UserMuteMapper;
import com.example.backend.vo.PageResult;
import com.example.backend.vo.UserSummaryVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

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

class UserMuteServiceImplTest {

    private UserMuteMapper muteMapper;
    private UserMapper userMapper;
    private UserMuteServiceImpl muteService;

    @BeforeEach
    void setUp() {
        muteMapper = mock(UserMuteMapper.class);
        userMapper = mock(UserMapper.class);
        muteService = new UserMuteServiceImpl(muteMapper, userMapper);
    }

    @Test
    void mute_shouldUpsertForExistingTarget() {
        when(userMapper.selectById(2L)).thenReturn(user(2L));

        muteService.mute(1L, 2L);

        verify(muteMapper).upsertMute(1L, 2L);
    }

    @Test
    void mute_shouldBeIdempotentOnRepeatedCalls() {
        when(userMapper.selectById(2L)).thenReturn(user(2L));

        muteService.mute(1L, 2L);
        muteService.mute(1L, 2L);

        verify(muteMapper, times(2)).upsertMute(1L, 2L);
    }

    @Test
    void mute_shouldRejectSelfMute() {
        BusinessException exception = exceptionOf(() -> muteService.mute(1L, 1L));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.BAD_REQUEST);
        verify(muteMapper, never()).upsertMute(anyLong(), anyLong());
    }

    @Test
    void mute_shouldRejectMissingTarget() {
        when(userMapper.selectById(9L)).thenReturn(null);

        BusinessException exception = exceptionOf(() -> muteService.mute(1L, 9L));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.NOT_FOUND);
        verify(muteMapper, never()).upsertMute(anyLong(), anyLong());
    }

    @Test
    void unmute_shouldSoftDeleteOwnRelation() {
        when(userMapper.selectById(2L)).thenReturn(user(2L));

        muteService.unmute(1L, 2L);

        verify(muteMapper).softDeleteMute(1L, 2L);
    }

    @Test
    void isMuted_shouldUseActiveRelation() {
        when(muteMapper.countActive(1L, 2L)).thenReturn(1L);

        assertThat(muteService.isMuted(1L, 2L)).isTrue();
    }

    @Test
    void pageMuted_shouldMapRowsAndPagingInfo() {
        Page<UserSummaryRow> mockPage = new Page<>(2, 10, 11);
        mockPage.setRecords(List.of(row(3L)));
        when(muteMapper.selectMuted(any(), eq(1L))).thenReturn(mockPage);

        PageResult<UserSummaryVO> result = muteService.pageMuted(1L, 2, 10);

        assertThat(result.list()).hasSize(1);
        assertThat(result.list().get(0).id()).isEqualTo("3");
        assertThat(result.page()).isEqualTo(2);
        assertThat(result.hasMore()).isFalse();
    }

    private User user(long id) {
        User user = new User();
        user.setId(id);
        user.setNickname("用户" + id);
        return user;
    }

    private UserSummaryRow row(long id) {
        UserSummaryRow row = new UserSummaryRow();
        row.setId(id);
        row.setNickname("被屏蔽用户");
        row.setFollowed(false);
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
