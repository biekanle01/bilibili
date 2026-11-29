package com.example.backend.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.backend.entity.VideoDanmaku;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * <p>
 * 视频弹幕表 Mapper 接口
 * </p>
 *
 * @author backend
 * @since 2026-11-29
 */
public interface VideoDanmakuMapper extends BaseMapper<VideoDanmaku> {

    /**
     * 查询指定视频、指定时间窗口内的正常弹幕，按时间和 ID 稳定排序。
     */
    List<VideoDanmaku> selectByTimeRange(@Param("videoId") long videoId,
                                         @Param("fromMs") long fromMs,
                                         @Param("toMs") long toMs,
                                         @Param("limit") int limit,
                                         @Param("viewerId") Long viewerId);

    /**
     * 查询用户最近一条弹幕时间，用于最小发送间隔。
     */
    LocalDateTime selectLatestCreatedAt(@Param("userId") long userId);

    /**
     * 统计用户在指定时间之后发送的弹幕数量。
     */
    long countByUserSince(@Param("userId") long userId, @Param("since") LocalDateTime since);

    /**
     * 统计同用户同视频在指定时间之后的重复内容数量。
     */
    long countDuplicate(@Param("userId") long userId,
                        @Param("videoId") long videoId,
                        @Param("content") String content,
                        @Param("since") LocalDateTime since);
}
