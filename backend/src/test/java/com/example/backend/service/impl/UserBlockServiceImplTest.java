package com.example.backend.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.backend.common.BusinessException;
import com.example.backend.common.ErrorCode;
import com.example.backend.dto.UserSummaryRow;
import com.example.backend.entity.User;
import com.example.backend.mapper.UserBlockMapper;
import com.example.backend.mapper.UserFollowMapper;
import com.example.backend.mapper.UserMapper;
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

class UserBlockServiceImplTest {

    private UserBlockMapper blockMapper;
    private UserFollowMapper followMapper;
    private UserMapper userMapper;
    private UserBlockServiceImpl blockService;

    @BeforeEach
    void setUp() {
        blockMapper = mock(UserBlockMapper.class);
        followMapper = mock(UserFollowMapper.class);
        userMapper = mock(UserMapper.class);
        blockService = new UserBlockServiceImpl(blockMapper, followMapper, userMapper);
    }

    @Test
    void block_shouldUpsertAndRemoveFollowsBothDirections() {
        when(userMapper.selectById(2L)).thenReturn(user(2L));

        blockService.block(1L, 2L);

        verify(blockMapper).upsertBlock(1L, 2L);
        verify(followMapper).softDeleteFollow(1L, 2L);
        verify(followMapper).softDeleteFollow(2L, 1L);
    }

    @Test
    void block_shouldBeIdempotentOnRepeatedCalls() {
        when(userMapper.selectById(2L)).thenReturn(user(2L));

        blockService.block(1L, 2L);
        blockService.block(1L, 2L);

        verify(blockMapper, times(2)).upsertBlock(1L, 2L);
    }

    @Test
    void block_shouldRejectSelfBlock() {
        BusinessException exception = exceptionOf(() -> blockService.block(1L, 1L));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.BAD_REQUEST);
        verify(blockMapper, never()).upsertBlock(anyLong(), anyLong());
    }

    @Test
    void block_shouldRejectMissingTarget() {
        when(userMapper.selectById(9L)).thenReturn(null);

        BusinessException exception = exceptionOf(() -> blockService.block(1L, 9L));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.NOT_FOUND);
        verify(blockMapper, never()).upsertBlock(anyLong(), anyLong());
    }

    @Test
    void unblock_shouldOnlyRemoveOwnRelationAndNotRestoreFollows() {
        when(userMapper.selectById(2L)).thenReturn(user(2L));

        blockService.unblock(1L, 2L);

        verify(blockMapper).softDeleteBlock(1L, 2L);
        verify(followMapper, never()).upsertFollow(anyLong(), anyLong());
    }

    @Test
    void hasBlockRelation_shouldUseEitherDirection() {
        when(blockMapper.countBetween(1L, 2L)).thenReturn(1L);

        assertThat(blockService.hasBlockRelation(1L, 2L)).isTrue();
    }

    @Test
    void hasBlockRelation_shouldBeFalseForSelf() {
        assertThat(blockService.hasBlockRelation(1L, 1L)).isFalse();
        verify(blockMapper, never()).countBetween(anyLong(), anyLong());
    }

    @Test
    void pageBlocked_shouldMapRowsAndPagingInfo() {
        Page<UserSummaryRow> mockPage = new Page<>(1, 10, 12);
        mockPage.setRecords(List.of(row(2L, "被拉黑用户")));
        when(blockMapper.selectBlocked(any(), eq(1L))).thenReturn(mockPage);

        PageResult<UserSummaryVO> result = blockService.pageBlocked(1L, 1, 10);

        assertThat(result.list()).hasSize(1);
        assertThat(result.list().get(0).id()).isEqualTo("2");
        assertThat(result.total()).isEqualTo(12);
        assertThat(result.hasMore()).isTrue();
    }

    private User user(long id) {
        User user = new User();
        user.setId(id);
        user.setNickname("用户" + id);
        return user;
    }

    private UserSummaryRow row(long id, String nickname) {
        UserSummaryRow row = new UserSummaryRow();
        row.setId(id);
        row.setNickname(nickname);
        row.setAvatarUrl("https://example.com/avatar/" + id + ".jpg");
        row.setBio("简介");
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
