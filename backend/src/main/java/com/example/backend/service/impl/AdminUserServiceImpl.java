package com.example.backend.service.impl;

import com.example.backend.common.AdminUserOperationType;
import com.example.backend.common.BusinessException;
import com.example.backend.common.ErrorCode;
import com.example.backend.common.ProfileValidation;
import com.example.backend.common.UserRole;
import com.example.backend.common.UserStatus;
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
import com.example.backend.service.AdminUserService;
import com.example.backend.vo.AdminUserDetailVO;
import com.example.backend.vo.AdminUserListVO;
import com.example.backend.vo.AdminUserOperationVO;
import com.example.backend.vo.AdminUserVideoVO;
import com.example.backend.vo.PageResult;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

/**
 * 管理员用户管理实现：所有操作都基于现有 app_user 与内容表，不删除用户业务数据。
 */
@Service
@RequiredArgsConstructor
public class AdminUserServiceImpl implements AdminUserService {

    private static final String USER_NOT_FOUND = "用户不存在或已注销";
    private static final String PROTECTED_ADMIN = "不允许封禁管理员账号";
    private static final String ALREADY_BANNED = "该用户已被封禁";
    private static final String NOT_BANNED = "该用户当前未被封禁";
    private static final int RECENT_VIDEO_LIMIT = 10;
    private static final int MAX_REASON_LENGTH = 500;
    private static final int MAX_PAGE_SIZE = 50;

    private final AdminUserMapper adminUserMapper;
    private final UserMapper userMapper;
    private final UserAdminOperationMapper operationMapper;

    @Override
    public PageResult<AdminUserListVO> pageUsers(AdminUserQuery query) {
        Long uid = query.getUid();
        String status = normalize(query.getStatus());
        String nickname = normalizeNickname(query.getNickname());
        boolean oldestFirst = "OLDEST".equals(normalize(query.getSort()));

        long total = adminUserMapper.countUsers(uid, nickname, status);
        int page = Math.max(query.getPage(), 1);
        int size = Math.min(Math.max(query.getSize(), 1), MAX_PAGE_SIZE);
        if (total == 0) {
            return new PageResult<>(List.of(), page, size, 0, false);
        }
        long offset = (long) (page - 1) * size;
        List<AdminUserListVO> list = adminUserMapper
                .selectUserPage(uid, nickname, status, oldestFirst, offset, size)
                .stream()
                .map(this::toListVO)
                .toList();
        boolean hasMore = (long) page * size < total;
        return new PageResult<>(list, page, size, total, hasMore);
    }

    @Override
    public AdminUserDetailVO getUserDetail(long userId) {
        return toDetailVO(requireDetail(userId));
    }

    @Override
    @Transactional
    public AdminUserDetailVO banUser(long userId, long adminUserId, BanUserRequest request) {
        User target = requireUser(userId);
        if (UserRole.ADMIN.name().equals(target.getRole())) {
            throw new BusinessException(ErrorCode.FORBIDDEN, PROTECTED_ADMIN);
        }
        String reason = requireReason(request.reason(), "reason: 封禁原因不能为空");
        if (UserStatus.BANNED.name().equals(normalizeStatus(target.getStatus()))) {
            throw new BusinessException(ErrorCode.CONFLICT, ALREADY_BANNED);
        }
        // 带 status = ACTIVE 条件的原子更新：并发封禁时只有一个事务能成功
        if (adminUserMapper.banUser(userId, reason, adminUserId) == 0) {
            throw new BusinessException(ErrorCode.CONFLICT, ALREADY_BANNED);
        }
        saveOperation(adminUserId, userId, AdminUserOperationType.BAN, reason);
        return getUserDetail(userId);
    }

    @Override
    @Transactional
    public AdminUserDetailVO unbanUser(long userId, long adminUserId, UnbanUserRequest request) {
        User target = requireUser(userId);
        if (!UserStatus.BANNED.name().equals(normalizeStatus(target.getStatus()))) {
            throw new BusinessException(ErrorCode.CONFLICT, NOT_BANNED);
        }
        String reason = normalizeReason(request == null ? null : request.reason());
        if (adminUserMapper.unbanUser(userId) == 0) {
            throw new BusinessException(ErrorCode.CONFLICT, NOT_BANNED);
        }
        saveOperation(adminUserId, userId, AdminUserOperationType.UNBAN, reason);
        return getUserDetail(userId);
    }

    @Override
    public PageResult<AdminUserOperationVO> pageOperations(long userId, int page, int size) {
        requireUser(userId);
        int safePage = Math.max(page, 1);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        long total = operationMapper.countByTarget(userId);
        if (total == 0) {
            return new PageResult<>(List.of(), safePage, safeSize, 0, false);
        }
        long offset = (long) (safePage - 1) * safeSize;
        List<AdminUserOperationVO> list = operationMapper
                .selectPageByTarget(userId, offset, safeSize)
                .stream()
                .map(this::toOperationVO)
                .toList();
        boolean hasMore = (long) safePage * safeSize < total;
        return new PageResult<>(list, safePage, safeSize, total, hasMore);
    }

    private User requireUser(long userId) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, USER_NOT_FOUND);
        }
        return user;
    }

    private AdminUserDetailRow requireDetail(long userId) {
        AdminUserDetailRow row = adminUserMapper.selectUserDetail(userId);
        if (row == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, USER_NOT_FOUND);
        }
        return row;
    }

    private void saveOperation(long adminUserId, long targetUserId,
                               AdminUserOperationType type, String reason) {
        UserAdminOperation operation = new UserAdminOperation();
        operation.setAdminUserId(adminUserId);
        operation.setTargetUserId(targetUserId);
        operation.setOperationType(type.name());
        operation.setReason(reason);
        operation.setCreatedAt(LocalDateTime.now());
        operationMapper.insert(operation);
    }

    private String requireReason(String rawReason, String blankMessage) {
        String reason = normalize(rawReason);
        if (reason == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, blankMessage);
        }
        return normalizeReason(reason);
    }

    private String normalizeReason(String rawReason) {
        String reason = normalize(rawReason);
        if (reason != null && reason.length() > MAX_REASON_LENGTH) {
            throw new BusinessException(ErrorCode.BAD_REQUEST,
                    "reason: 操作原因不能超过 500 个字符");
        }
        return reason;
    }

    /**
     * 昵称搜索与写入口径一致：NFKC + 空白折叠 + 小写，再转义 LIKE 通配符。
     */
    private String normalizeNickname(String rawNickname) {
        String nickname = normalize(rawNickname);
        if (nickname == null) {
            return null;
        }
        String normalized = ProfileValidation.normalize(nickname);
        if (normalized.isEmpty()) {
            return null;
        }
        return escapeLike(normalized);
    }

    private String escapeLike(String value) {
        return value.replace("/", "//")
                .replace("%", "/%")
                .replace("_", "/_");
    }

    private String normalizeStatus(String status) {
        return status == null ? UserStatus.ACTIVE.name() : status;
    }

    private String normalize(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private AdminUserListVO toListVO(AdminUserRow row) {
        return new AdminUserListVO(
                Objects.toString(row.getId(), null),
                row.getUsername(),
                row.getNickname(),
                row.getAvatarUrl(),
                row.getRole(),
                row.getStatus(),
                row.getCreatedAt(),
                row.getVideoCount() == null ? 0 : row.getVideoCount());
    }

    private AdminUserDetailVO toDetailVO(AdminUserDetailRow row) {
        List<AdminUserVideoVO> recentVideos = adminUserMapper
                .selectRecentVideos(row.getId(), RECENT_VIDEO_LIMIT)
                .stream()
                .map(video -> new AdminUserVideoVO(
                        Objects.toString(video.getId(), null),
                        video.getTitle(),
                        video.getCoverUrl(),
                        video.getPlayCount() == null ? 0 : video.getPlayCount(),
                        video.getProcessingStatus(),
                        video.getCreatedAt()))
                .toList();
        return new AdminUserDetailVO(
                Objects.toString(row.getId(), null),
                row.getUsername(),
                row.getNickname(),
                row.getAvatarUrl(),
                row.getBio(),
                row.getRole(),
                row.getStatus(),
                row.getCreatedAt(),
                row.getVideoCount() == null ? 0 : row.getVideoCount(),
                row.getCommentCount() == null ? 0 : row.getCommentCount(),
                row.getFollowerCount() == null ? 0 : row.getFollowerCount(),
                row.getFollowingCount() == null ? 0 : row.getFollowingCount(),
                row.getBanReason(),
                row.getBannedAt(),
                Objects.toString(row.getBannedBy(), null),
                row.getBannedByNickname(),
                recentVideos);
    }

    private AdminUserOperationVO toOperationVO(AdminUserOperationRow row) {
        return new AdminUserOperationVO(
                Objects.toString(row.getId(), null),
                Objects.toString(row.getAdminUserId(), null),
                row.getAdminNickname(),
                Objects.toString(row.getTargetUserId(), null),
                row.getOperationType(),
                row.getReason(),
                row.getCreatedAt());
    }
}
