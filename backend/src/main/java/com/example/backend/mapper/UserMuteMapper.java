package com.example.backend.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.backend.dto.UserSummaryRow;
import com.example.backend.entity.UserMute;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * <p>
 * 用户内容屏蔽关系表 Mapper 接口
 * </p>
 *
 * @author backend
 * @since 2026-11-29
 */
public interface UserMuteMapper extends BaseMapper<UserMute> {

    /**
     * 幂等屏蔽：不存在则插入，已取消则恢复并刷新时间。
     */
    int upsertMute(@Param("muterId") long muterId, @Param("mutedId") long mutedId);

    /**
     * 幂等取消屏蔽：只更新当前用户自己的屏蔽关系。
     */
    int softDeleteMute(@Param("muterId") long muterId, @Param("mutedId") long mutedId);

    /**
     * 判断单向屏蔽关系是否存在。
     */
    long countActive(@Param("muterId") long muterId, @Param("mutedId") long mutedId);

    /**
     * 查询当前用户屏蔽的全部用户 ID，用于内容列表前置过滤。
     */
    List<Long> selectMutedUserIds(@Param("muterId") long muterId);

    /**
     * 分页查询我的屏蔽列表，按屏蔽时间倒序。
     */
    Page<UserSummaryRow> selectMuted(Page<UserSummaryRow> page, @Param("userId") long userId);
}
