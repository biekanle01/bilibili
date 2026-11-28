package com.example.backend.service;

import com.baomidou.mybatisplus.spring.service.IService;
import com.example.backend.entity.UserFollow;
import com.example.backend.vo.PageResult;
import com.example.backend.vo.UserSummaryVO;

/**
 * <p>
 * 用户关注关系表 服务类
 * </p>
 *
 * @author backend
 * @since 2026-11-29
 */
public interface UserFollowService extends IService<UserFollow> {

    /**
     * 关注目标用户，重复调用幂等。
     */
    void follow(long currentUserId, long targetUserId);

    /**
     * 取消关注目标用户，重复调用幂等。
     */
    void unfollow(long currentUserId, long targetUserId);

    /**
     * 当前用户是否关注目标用户。
     */
    boolean isFollowing(long followerId, long followingId);

    /**
     * 当前用户关注的人数。
     */
    long countFollowing(long userId);

    /**
     * 当前用户的粉丝数。
     */
    long countFollowers(long userId);

    /**
     * 分页查询我的关注列表。
     */
    PageResult<UserSummaryVO> pageFollowing(long userId, int page, int size);

    /**
     * 分页查询我的粉丝列表。
     */
    PageResult<UserSummaryVO> pageFollowers(long userId, int page, int size);
}
