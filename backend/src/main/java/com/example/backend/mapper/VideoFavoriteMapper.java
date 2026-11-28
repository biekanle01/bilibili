package com.example.backend.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.backend.entity.Video;
import com.example.backend.entity.VideoFavorite;
import org.apache.ibatis.annotations.Param;

/**
 * <p>
 * 视频收藏表 Mapper 接口
 * </p>
 *
 * @author backend
 * @since 2026-11-29
 */
public interface VideoFavoriteMapper extends BaseMapper<VideoFavorite> {

    /**
     * 幂等收藏：不存在则插入，已取消则恢复并刷新收藏时间。
     */
    int upsertFavorite(@Param("userId") long userId, @Param("videoId") long videoId);

    /**
     * 幂等取消收藏：只更新已收藏的记录。
     */
    int softDeleteFavorite(@Param("userId") long userId, @Param("videoId") long videoId);

    /**
     * 统计视频的有效收藏数。
     */
    long countByVideoId(@Param("videoId") long videoId);

    /**
     * 判断用户是否已收藏该视频。
     */
    long countActive(@Param("userId") long userId, @Param("videoId") long videoId);

    /**
     * 分页查询用户收藏的有效视频，按收藏时间倒序，避免 N+1。
     */
    Page<Video> selectFavoriteVideos(Page<Video> page, @Param("userId") long userId);
}
