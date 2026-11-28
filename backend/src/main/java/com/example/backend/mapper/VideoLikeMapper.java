package com.example.backend.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.backend.entity.VideoLike;
import org.apache.ibatis.annotations.Param;

/**
 * <p>
 * 视频点赞表 Mapper 接口
 * </p>
 *
 * @author backend
 * @since 2026-11-29
 */
public interface VideoLikeMapper extends BaseMapper<VideoLike> {

    /**
     * 幂等点赞：不存在则插入，存在则恢复为未删除状态。
     */
    int upsertLike(@Param("videoId") long videoId, @Param("userId") long userId);

    /**
     * 幂等取消点赞：只更新已点赞的记录。
     */
    int softDeleteLike(@Param("videoId") long videoId, @Param("userId") long userId);

    /**
     * 统计视频的有效点赞数。
     */
    long countByVideoId(@Param("videoId") long videoId);

    /**
     * 判断用户是否已点赞该视频。
     */
    long countActive(@Param("videoId") long videoId, @Param("userId") long userId);
}
