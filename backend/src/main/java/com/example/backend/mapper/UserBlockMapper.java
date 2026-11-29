package com.example.backend.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.backend.dto.UserSummaryRow;
import com.example.backend.entity.UserBlock;
import org.apache.ibatis.annotations.Param;

/**
 * <p>
 * 用户拉黑关系表 Mapper 接口
 * </p>
 *
 * @author backend
 * @since 2026-11-29
 */
public interface UserBlockMapper extends BaseMapper<UserBlock> {

    /**
     * 幂等拉黑：不存在则插入，已解除则恢复并刷新时间。
     */
    int upsertBlock(@Param("blockerId") long blockerId, @Param("blockedId") long blockedId);

    /**
     * 幂等解除拉黑：只更新当前用户自己的拉黑关系。
     */
    int softDeleteBlock(@Param("blockerId") long blockerId, @Param("blockedId") long blockedId);

    /**
     * 判断单向拉黑关系是否存在。
     */
    long countActive(@Param("blockerId") long blockerId, @Param("blockedId") long blockedId);

    /**
     * 判断任意方向的拉黑关系是否存在，用于互动限制。
     */
    long countBetween(@Param("userId") long userId, @Param("otherUserId") long otherUserId);

    /**
     * 分页查询我的黑名单，按拉黑时间倒序。
     */
    Page<UserSummaryRow> selectBlocked(Page<UserSummaryRow> page, @Param("userId") long userId);
}
