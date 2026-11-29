package com.example.backend.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.backend.dto.AdminVideoDetailRow;
import com.example.backend.dto.AdminVideoRow;
import com.example.backend.entity.Video;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 管理员视频管理数据访问：列表、详情与可见状态切换。
 * 所有更新都带条件，避免并发重复操作。
 */
@Mapper
public interface AdminVideoMapper extends BaseMapper<Video> {

    /**
     * 管理员视频列表总数，筛选条件与列表查询一致。
     */
    long countVideos(@Param("videoId") Long videoId,
                     @Param("title") String title,
                     @Param("userId") Long userId,
                     @Param("reviewStatus") String reviewStatus,
                     @Param("visibilityStatus") String visibilityStatus);

    /**
     * 管理员视频列表：服务端分页，只查询展示所需字段。
     */
    List<AdminVideoRow> selectVideoPage(@Param("videoId") Long videoId,
                                        @Param("title") String title,
                                        @Param("userId") Long userId,
                                        @Param("reviewStatus") String reviewStatus,
                                        @Param("visibilityStatus") String visibilityStatus,
                                        @Param("oldestFirst") boolean oldestFirst,
                                        @Param("offset") long offset,
                                        @Param("limit") int limit);

    /**
     * 管理员视频详情，联表带出投稿用户、分类与互动统计。
     */
    AdminVideoDetailRow selectVideoDetail(@Param("id") long id);

    /**
     * 管理员下架：仅 VISIBLE 视频可下架。
     *
     * @return 受影响行数，0 表示视频不存在、已删除或已下架
     */
    int hideVideo(@Param("id") long id);

    /**
     * 管理员恢复：仅 HIDDEN 视频可恢复，不改变处理状态与审核状态。
     *
     * @return 受影响行数，0 表示视频不存在、已删除或未下架
     */
    int restoreVideo(@Param("id") long id);
}
