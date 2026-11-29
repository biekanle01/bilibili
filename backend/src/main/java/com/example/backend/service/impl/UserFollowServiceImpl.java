package com.example.backend.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.example.backend.common.BusinessException;
import com.example.backend.common.ErrorCode;
import com.example.backend.common.NotificationTargetType;
import com.example.backend.common.NotificationType;
import com.example.backend.dto.UserSummaryRow;
import com.example.backend.entity.UserFollow;
import com.example.backend.event.NotificationCreateEvent;
import com.example.backend.event.NotificationPublisher;
import com.example.backend.mapper.UserFollowMapper;
import com.example.backend.mapper.UserMapper;
import com.example.backend.service.UserBlockService;
import com.example.backend.service.UserFollowService;
import com.example.backend.vo.PageResult;
import com.example.backend.vo.UserSummaryVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * <p>
 * 用户关注关系表 服务实现类
 * </p>
 *
 * @author backend
 * @since 2026-11-29
 */
@Service
@RequiredArgsConstructor
public class UserFollowServiceImpl extends ServiceImpl<UserFollowMapper, UserFollow>
        implements UserFollowService {

    private static final String USER_NOT_FOUND = "用户不存在或已注销";
    private static final String SELF_FOLLOW = "不能关注自己";

    private final UserFollowMapper followMapper;
    private final UserMapper userMapper;
    private final NotificationPublisher notificationPublisher;
    private final UserBlockService userBlockService;

    @Override
    @Transactional
    public void follow(long currentUserId, long targetUserId) {
        if (currentUserId == targetUserId) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, SELF_FOLLOW);
        }
        if (userMapper.selectById(targetUserId) == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, USER_NOT_FOUND);
        }
        if (userBlockService.hasBlockRelation(currentUserId, targetUserId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "存在拉黑关系，无法关注");
        }
        boolean alreadyFollowing = followMapper.countActive(currentUserId, targetUserId) > 0;
        // 唯一索引 + upsert 保证并发重复关注不会产生重复记录。
        followMapper.upsertFollow(currentUserId, targetUserId);
        // 仅首次有效关注触发通知，重复关注不产生重复通知。
        if (!alreadyFollowing) {
            notificationPublisher.publishAfterCommit(new NotificationCreateEvent(
                    targetUserId, currentUserId, NotificationType.USER_FOLLOW,
                    NotificationTargetType.USER, currentUserId, null, null));
        }
    }

    @Override
    @Transactional
    public void unfollow(long currentUserId, long targetUserId) {
        if (currentUserId == targetUserId) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, SELF_FOLLOW);
        }
        if (userMapper.selectById(targetUserId) == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, USER_NOT_FOUND);
        }
        // 只更新当前登录用户自己的关注关系，重复取消幂等。
        followMapper.softDeleteFollow(currentUserId, targetUserId);
    }

    @Override
    public boolean isFollowing(long followerId, long followingId) {
        if (userBlockService.hasBlockRelation(followerId, followingId)) {
            return false;
        }
        return followMapper.countActive(followerId, followingId) > 0;
    }

    @Override
    public long countFollowing(long userId) {
        return followMapper.countFollowing(userId);
    }

    @Override
    public long countFollowers(long userId) {
        return followMapper.countFollowers(userId);
    }

    @Override
    public PageResult<UserSummaryVO> pageFollowing(long userId, int page, int size) {
        Page<UserSummaryRow> result = followMapper.selectFollowing(new Page<>(page, size), userId);
        return toPageResult(result, page, size);
    }

    @Override
    public PageResult<UserSummaryVO> pageFollowers(long userId, int page, int size) {
        Page<UserSummaryRow> result = followMapper.selectFollowers(new Page<>(page, size), userId);
        return toPageResult(result, page, size);
    }

    private PageResult<UserSummaryVO> toPageResult(Page<UserSummaryRow> result, int page, int size) {
        List<UserSummaryVO> list = result.getRecords().stream()
                .map(this::toVO)
                .toList();
        boolean hasMore = (long) page * size < result.getTotal();
        return new PageResult<>(list, result.getCurrent(), result.getSize(), result.getTotal(), hasMore);
    }

    private UserSummaryVO toVO(UserSummaryRow row) {
        return new UserSummaryVO(
                String.valueOf(row.getId()),
                row.getNickname(),
                row.getAvatarUrl(),
                row.getBio(),
                Boolean.TRUE.equals(row.getFollowed()));
    }
}
