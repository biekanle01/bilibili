package com.example.backend.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.backend.dto.UserSummaryRow;
import com.example.backend.entity.UserFollow;
import org.apache.ibatis.annotations.Param;

/**
 * <p>
 * 用户关注关系表 Mapper 接口
 * </p>
 *
 * @author backend
 * @since 2026-11-29
 */
public interface UserFollowMapper extends BaseMapper<UserFollow> {

    /**
     * 幂等关注：不存在则插入，已取消则恢复并刷新关注时间。
     */
    int upsertFollow(@Param("followerId") long followerId, @Param("followingId") long followingId);

    /**
     * 幂等取消关注：只更新自己的有效关注关系。
     */
    int softDeleteFollow(@Param("followerId") long followerId, @Param("followingId") long followingId);

    /**
     * 判断关注关系是否存在。
     */
    long countActive(@Param("followerId") long followerId, @Param("followingId") long followingId);

    /**
     * 当前用户关注的人数。
     */
    long countFollowing(@Param("userId") long userId);

    /**
     * 当前用户的粉丝数。
     */
    long countFollowers(@Param("userId") long userId);

    /**
     * 分页查询我的关注列表，按关注时间倒序。
     */
    Page<UserSummaryRow> selectFollowing(Page<UserSummaryRow> page, @Param("userId") long userId);

    /**
     * 分页查询我的粉丝列表，并标记我是否已关注每个粉丝。
     */
    Page<UserSummaryRow> selectFollowers(Page<UserSummaryRow> page, @Param("userId") long userId);
}
