package com.example.backend.service.impl;

import com.example.backend.common.BusinessException;
import com.example.backend.common.ErrorCode;
import com.example.backend.dto.AdminUserDetailRow;
import com.example.backend.dto.AdminUserOperationRow;
import com.example.backend.dto.AdminUserQuery;
import com.example.backend.dto.AdminUserRow;
import com.example.backend.dto.BanUserRequest;
import com.example.backend.dto.UnbanUserRequest;
import com.example.backend.entity.User;
import com.example.backend.entity.UserAdminOperation;
import com.example.backend.mapper.AdminUserMapper;
import com.example.backend.mapper.UserAdminOperationMapper;
import com.example.backend.mapper.UserMapper;
import com.example.backend.vo.AdminUserDetailVO;
import com.example.backend.vo.AdminUserListVO;
import com.example.backend.vo.AdminUserOperationVO;
import com.example.backend.vo.PageResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AdminUserServiceImplTest {

    private AdminUserMapper adminUserMapper;
    private UserMapper userMapper;
    private UserAdminOperationMapper operationMapper;
    private AdminUserServiceImpl service;

    @BeforeEach
    void setUp() {
        adminUserMapper = mock(AdminUserMapper.class);
        userMapper = mock(UserMapper.class);
        operationMapper = mock(UserAdminOperationMapper.class);
        service = new AdminUserServiceImpl(adminUserMapper, userMapper, operationMapper);
    }

    @Test
    void pageUsers_shouldUseServerSidePaginationAndFilters() {
        AdminUserQuery query = new AdminUserQuery();
        query.setPage(2);
        query.setSize(10);
        query.setUid(5L);
        query.setNickname("  Alice  ");
        query.setStatus("BANNED");
        query.setSort("OLDEST");
        when(adminUserMapper.countUsers(5L, "alice", "BANNED")).thenReturn(21L);
        when(adminUserMapper.selectUserPage(5L, "alice", "BANNED", true, 10L, 10))
                .thenReturn(List.of(userRow(5L, "BANNED", 3L)));

        PageResult<AdminUserListVO> result = service.pageUsers(query);

        assertThat(result.total()).isEqualTo(21);
        assertThat(result.page()).isEqualTo(2);
        assertThat(result.size()).isEqualTo(10);
        assertThat(result.hasMore()).isTrue();
        assertThat(result.list()).hasSize(1);
        assertThat(result.list().get(0).id()).isEqualTo("5");
        assertThat(result.list().get(0).status()).isEqualTo("BANNED");
        assertThat(result.list().get(0).videoCount()).isEqualTo(3);
    }

    @Test
    void pageUsers_shouldEscapeLikeWildcards() {
        AdminUserQuery query = new AdminUserQuery();
        query.setNickname("100%_a");
        when(adminUserMapper.countUsers(isNull(), eq("100/%/_a"), isNull())).thenReturn(0L);

        PageResult<AdminUserListVO> result = service.pageUsers(query);

        assertThat(result.list()).isEmpty();
        verify(adminUserMapper, never())
                .selectUserPage(any(), any(), any(), anyBoolean(), anyLong(), anyInt());
    }

    @Test
    void getUserDetail_shouldReturnStatsAndRecentVideos() {
        when(adminUserMapper.selectUserDetail(5L)).thenReturn(detailRow(5L, "ACTIVE"));
        when(adminUserMapper.selectRecentVideos(5L, 10)).thenReturn(List.of(recentVideo()));

        AdminUserDetailVO detail = service.getUserDetail(5L);

        assertThat(detail.id()).isEqualTo("5");
        assertThat(detail.nickname()).isEqualTo("用户5");
        assertThat(detail.commentCount()).isEqualTo(4);
        assertThat(detail.followerCount()).isEqualTo(6);
        assertThat(detail.followingCount()).isEqualTo(2);
        assertThat(detail.recentVideos()).hasSize(1);
        assertThat(detail.recentVideos().get(0).id()).isEqualTo("100");
    }

    @Test
    void getUserDetail_shouldReturnNotFound() {
        when(adminUserMapper.selectUserDetail(99L)).thenReturn(null);

        BusinessException exception = exceptionOf(() -> service.getUserDetail(99L));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.NOT_FOUND);
    }

    @Test
    void banUser_shouldUpdateStatusAndRecordOperation() {
        when(userMapper.selectById(9L)).thenReturn(user(9L, "USER", "ACTIVE"));
        when(adminUserMapper.banUser(9L, "发布违规内容", 66L)).thenReturn(1);
        when(adminUserMapper.selectUserDetail(9L)).thenReturn(detailRow(9L, "BANNED"));
        when(adminUserMapper.selectRecentVideos(9L, 10)).thenReturn(List.of());

        AdminUserDetailVO detail = service.banUser(9L, 66L, new BanUserRequest(" 发布违规内容 "));

        assertThat(detail.status()).isEqualTo("BANNED");
        ArgumentCaptor<UserAdminOperation> captor = ArgumentCaptor.forClass(UserAdminOperation.class);
        verify(operationMapper).insert(captor.capture());
        UserAdminOperation operation = captor.getValue();
        assertThat(operation.getAdminUserId()).isEqualTo(66L);
        assertThat(operation.getTargetUserId()).isEqualTo(9L);
        assertThat(operation.getOperationType()).isEqualTo("BAN");
        assertThat(operation.getReason()).isEqualTo("发布违规内容");
        assertThat(operation.getCreatedAt()).isNotNull();
    }

    @Test
    void banUser_shouldRejectAdminAccount() {
        when(userMapper.selectById(9L)).thenReturn(user(9L, "ADMIN", "ACTIVE"));

        BusinessException exception = exceptionOf(() ->
                service.banUser(9L, 66L, new BanUserRequest("测试")));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.FORBIDDEN);
        verify(adminUserMapper, never()).banUser(anyLong(), anyString(), anyLong());
    }

    @Test
    void banUser_shouldRejectAlreadyBannedUser() {
        when(userMapper.selectById(9L)).thenReturn(user(9L, "USER", "BANNED"));

        BusinessException exception = exceptionOf(() ->
                service.banUser(9L, 66L, new BanUserRequest("测试")));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.CONFLICT);
        verify(adminUserMapper, never()).banUser(anyLong(), anyString(), anyLong());
        verify(operationMapper, never()).insert(any(UserAdminOperation.class));
    }

    @Test
    void banUser_shouldConflictWhenConcurrentUpdateLoses() {
        when(userMapper.selectById(9L)).thenReturn(user(9L, "USER", "ACTIVE"));
        when(adminUserMapper.banUser(9L, "测试", 66L)).thenReturn(0);

        BusinessException exception = exceptionOf(() ->
                service.banUser(9L, 66L, new BanUserRequest("测试")));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.CONFLICT);
        verify(operationMapper, never()).insert(any(UserAdminOperation.class));
    }

    @Test
    void banUser_shouldRejectBlankReason() {
        when(userMapper.selectById(9L)).thenReturn(user(9L, "USER", "ACTIVE"));

        BusinessException exception = exceptionOf(() ->
                service.banUser(9L, 66L, new BanUserRequest("   ")));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.BAD_REQUEST);
        verify(adminUserMapper, never()).banUser(anyLong(), anyString(), anyLong());
    }

    @Test
    void banUser_shouldReturnNotFoundForMissingUser() {
        when(userMapper.selectById(99L)).thenReturn(null);

        BusinessException exception = exceptionOf(() ->
                service.banUser(99L, 66L, new BanUserRequest("测试")));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.NOT_FOUND);
    }

    @Test
    void unbanUser_shouldRestoreStatusAndRecordOperation() {
        when(userMapper.selectById(9L)).thenReturn(user(9L, "USER", "BANNED"));
        when(adminUserMapper.unbanUser(9L)).thenReturn(1);
        when(adminUserMapper.selectUserDetail(9L)).thenReturn(detailRow(9L, "ACTIVE"));
        when(adminUserMapper.selectRecentVideos(9L, 10)).thenReturn(List.of());

        AdminUserDetailVO detail = service.unbanUser(9L, 66L, new UnbanUserRequest("申诉通过"));

        assertThat(detail.status()).isEqualTo("ACTIVE");
        ArgumentCaptor<UserAdminOperation> captor = ArgumentCaptor.forClass(UserAdminOperation.class);
        verify(operationMapper).insert(captor.capture());
        assertThat(captor.getValue().getOperationType()).isEqualTo("UNBAN");
        assertThat(captor.getValue().getReason()).isEqualTo("申诉通过");
    }

    @Test
    void unbanUser_shouldRejectActiveUser() {
        when(userMapper.selectById(9L)).thenReturn(user(9L, "USER", "ACTIVE"));

        BusinessException exception = exceptionOf(() ->
                service.unbanUser(9L, 66L, new UnbanUserRequest(null)));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.CONFLICT);
        verify(adminUserMapper, never()).unbanUser(anyLong());
    }

    @Test
    void unbanUser_shouldConflictWhenConcurrentUpdateLoses() {
        when(userMapper.selectById(9L)).thenReturn(user(9L, "USER", "BANNED"));
        when(adminUserMapper.unbanUser(9L)).thenReturn(0);

        BusinessException exception = exceptionOf(() ->
                service.unbanUser(9L, 66L, new UnbanUserRequest(null)));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.CONFLICT);
        verify(operationMapper, never()).insert(any(UserAdminOperation.class));
    }

    @Test
    void pageOperations_shouldPageAndMapAdminNickname() {
        when(userMapper.selectById(9L)).thenReturn(user(9L, "USER", "BANNED"));
        when(operationMapper.countByTarget(9L)).thenReturn(3L);
        when(operationMapper.selectPageByTarget(9L, 0L, 20)).thenReturn(List.of(operationRow()));

        PageResult<AdminUserOperationVO> result = service.pageOperations(9L, 1, 20);

        assertThat(result.total()).isEqualTo(3);
        assertThat(result.hasMore()).isFalse();
        assertThat(result.list().get(0).operationType()).isEqualTo("BAN");
        assertThat(result.list().get(0).adminNickname()).isEqualTo("管理员");
        assertThat(result.list().get(0).adminUserId()).isEqualTo("66");
    }

    @Test
    void pageOperations_shouldReturnNotFoundForMissingUser() {
        when(userMapper.selectById(99L)).thenReturn(null);

        BusinessException exception = exceptionOf(() -> service.pageOperations(99L, 1, 20));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.NOT_FOUND);
    }

    private User user(long id, String role, String status) {
        User user = new User();
        user.setId(id);
        user.setRole(role);
        user.setStatus(status);
        user.setIsDeleted(0);
        return user;
    }

    private AdminUserRow userRow(long id, String status, long videoCount) {
        AdminUserRow row = new AdminUserRow();
        row.setId(id);
        row.setUsername("user" + id);
        row.setNickname("用户" + id);
        row.setRole("USER");
        row.setStatus(status);
        row.setCreatedAt(LocalDateTime.of(2026, 11, 20, 10, 0));
        row.setVideoCount(videoCount);
        return row;
    }

    private AdminUserDetailRow detailRow(long id, String status) {
        AdminUserDetailRow row = new AdminUserDetailRow();
        row.setId(id);
        row.setUsername("user" + id);
        row.setNickname("用户" + id);
        row.setBio("简介");
        row.setRole("USER");
        row.setStatus(status);
        row.setCreatedAt(LocalDateTime.of(2026, 11, 20, 10, 0));
        row.setVideoCount(3L);
        row.setCommentCount(4L);
        row.setFollowerCount(6L);
        row.setFollowingCount(2L);
        return row;
    }

    private com.example.backend.dto.AdminRecentVideoRow recentVideo() {
        com.example.backend.dto.AdminRecentVideoRow row = new com.example.backend.dto.AdminRecentVideoRow();
        row.setId(100L);
        row.setTitle("视频");
        row.setPlayCount(10L);
        row.setProcessingStatus("COMPLETED");
        row.setCreatedAt(LocalDateTime.of(2026, 11, 21, 10, 0));
        return row;
    }

    private AdminUserOperationRow operationRow() {
        AdminUserOperationRow row = new AdminUserOperationRow();
        row.setId(1L);
        row.setAdminUserId(66L);
        row.setAdminNickname("管理员");
        row.setTargetUserId(9L);
        row.setOperationType("BAN");
        row.setReason("违规");
        row.setCreatedAt(LocalDateTime.of(2026, 11, 22, 10, 0));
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
