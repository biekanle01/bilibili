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
     * 幂等收藏：不存在则插入，已取消则恢复；显式指定收藏夹时同步更新 folder_id。
     */
    int upsertFavorite(@Param("userId") long userId,
                       @Param("videoId") long videoId,
                       @Param("folderId") long folderId);

    /**
     * 幂等取消收藏：只更新已收藏的记录。
     */
    int softDeleteFavorite(@Param("userId") long userId, @Param("videoId") long videoId);

    /**
     * 统计视频的有效收藏数，与收藏夹无关。
     */
    long countByVideoId(@Param("videoId") long videoId);

    /**
     * 查询用户有效收藏记录所在收藏夹；未收藏返回 null。
     */
    Long selectActiveFolderId(@Param("userId") long userId, @Param("videoId") long videoId);

    /**
     * 将有效收藏记录移动到目标收藏夹。
     */
    int updateFavoriteFolder(@Param("userId") long userId,
                             @Param("videoId") long videoId,
                             @Param("folderId") long folderId);

    /**
     * 删除收藏夹前，将该收藏夹内的有效收藏迁移到默认收藏夹。
     */
    int moveFavoritesToFolder(@Param("userId") long userId,
                              @Param("fromFolderId") long fromFolderId,
                              @Param("toFolderId") long toFolderId);

    /**
     * 分页查询指定收藏夹内的有效视频，按收藏时间倒序，避免 N+1。
     */
    Page<Video> selectFavoriteVideos(Page<Video> page,
                                     @Param("userId") long userId,
                                     @Param("folderId") long folderId);
}
