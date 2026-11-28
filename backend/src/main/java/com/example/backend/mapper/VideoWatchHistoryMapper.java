package com.example.backend.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.backend.dto.WatchHistoryRow;
import com.example.backend.entity.VideoWatchHistory;
import org.apache.ibatis.annotations.Param;

/**
 * <p>
 * 视频观看历史表 Mapper 接口
 * </p>
 *
 * @author backend
 * @since 2026-11-29
 */
public interface VideoWatchHistoryMapper extends BaseMapper<VideoWatchHistory> {

    /**
     * 幂等写入观看进度：不存在则插入，已存在则更新进度与最后观看时间。
     * 依赖 (user_id, video_id) 唯一索引保证同一用户同一视频只有一条记录。
     */
    int upsertProgress(@Param("userId") long userId,
                       @Param("videoId") long videoId,
                       @Param("progressSeconds") int progressSeconds,
                       @Param("durationSeconds") int durationSeconds);

    /**
     * 删除当前用户的一条观看历史。
     */
    int softDeleteOne(@Param("userId") long userId, @Param("videoId") long videoId);

    /**
     * 清空当前用户的全部观看历史。
     */
    int softDeleteAll(@Param("userId") long userId);

    /**
     * 查询当前用户对指定视频的有效观看历史，视频不可见时返回 null。
     */
    WatchHistoryRow selectHistoryDetail(@Param("userId") long userId, @Param("videoId") long videoId);

    /**
     * 分页查询当前用户观看历史，按最后观看时间倒序，过滤已删除/未完成视频。
     */
    Page<WatchHistoryRow> selectHistoryPage(Page<WatchHistoryRow> page, @Param("userId") long userId);
}
