package com.example.backend.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.backend.entity.VideoUploadTask;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * <p>
 * 视频上传任务表 Mapper 接口
 * </p>
 *
 * @author backend
 * @since 2026-11-29
 */
public interface VideoUploadTaskMapper extends BaseMapper<VideoUploadTask> {

    /**
     * 加行锁查询上传任务，避免并发确认产生重复视频。
     */
    VideoUploadTask selectByUploadIdForUpdate(@Param("uploadId") String uploadId);

    /**
     * 条件更新为已过期，仅对 PENDING 生效。
     */
    int markExpired(@Param("uploadId") String uploadId);

    /**
     * 查询已过期且仍待上传的任务，用于安全清理。
     */
    List<VideoUploadTask> selectExpiredPending(@Param("now") LocalDateTime now,
                                               @Param("limit") int limit);
}
