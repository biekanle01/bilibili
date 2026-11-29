package com.example.backend.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.backend.dto.VideoManagementRow;
import com.example.backend.entity.Video;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 视频数据访问层。
 */
@Mapper
public interface VideoMapper extends BaseMapper<Video> {

    /**
     * 原子自增播放量。
     *
     * @param id 视频主键
     * @return 受影响行数，0 表示记录不存在或已逻辑删除
     */
    int incrementPlayCount(@Param("id") Long id);

    /**
     * 视频搜索与筛选分页查询，数据库分页并复用同一套过滤条件。
     *
     * @param page       分页参数
     * @param keyword    已转义的搜索关键词，null 表示不搜索
     * @param categoryId 分类 ID，null 表示不筛选
     * @param sort       排序方式：recommend / latest / most_played
     * @param viewerId   当前访问者 ID，null 表示匿名；用于过滤访问者已屏蔽用户的视频
     */
    Page<Video> searchVideos(Page<Video> page,
                             @Param("keyword") String keyword,
                             @Param("categoryId") Long categoryId,
                             @Param("sort") String sort,
                             @Param("viewerId") Long viewerId);

    /**
     * 查询可处理视频：待处理，或失败但未超过最大尝试次数且已过重试间隔。
     */
    List<Video> selectProcessable(@Param("maxAttempts") int maxAttempts,
                                  @Param("retryBefore") LocalDateTime retryBefore,
                                  @Param("limit") int limit);

    /**
     * 原子领取处理任务；返回 1 表示当前线程获得处理权。
     */
    int claimProcessing(@Param("id") long id, @Param("maxAttempts") int maxAttempts);

    /**
     * 将超时的 PROCESSING 任务重新置为 PENDING，用于服务重启恢复。
     */
    int resetStaleProcessing(@Param("before") LocalDateTime before);

    /**
     * 处理成功：更新播放地址、封面、时长与元信息。
     */
    int markProcessingCompleted(@Param("id") long id,
                                @Param("videoUrl") String videoUrl,
                                @Param("coverUrl") String coverUrl,
                                @Param("durationSec") int durationSec,
                                @Param("width") int width,
                                @Param("height") int height,
                                @Param("codec") String codec,
                                @Param("fileSize") long fileSize);

    /**
     * 处理失败：记录原因并进入 FAILED。
     */
    int markProcessingFailed(@Param("id") long id, @Param("error") String error);

    /**
     * 统计用户已发布的公开视频数。
     */
    long countPublishedByUserId(@Param("userId") long userId);

    /**
     * 分页查询用户已发布的公开视频，按发布时间倒序。
     */
    Page<Video> selectPublishedByUserId(Page<Video> page, @Param("userId") long userId);

    /**
     * 分页查询当前用户的全部投稿，支持状态筛选与标题搜索。
     */
    Page<VideoManagementRow> selectManagedVideos(Page<VideoManagementRow> page,
                                                 @Param("userId") long userId,
                                                 @Param("status") String status,
                                                 @Param("keyword") String keyword);

    /**
     * 查询当前用户的一条投稿管理信息。
     */
    VideoManagementRow selectManagedVideo(@Param("id") long id, @Param("userId") long userId);

    /**
     * 条件更新投稿基础信息，仅允许所有者修改。
     */
    int updateManagedVideo(@Param("id") long id,
                           @Param("userId") long userId,
                           @Param("title") String title,
                           @Param("description") String description,
                           @Param("categoryId") long categoryId);

    /**
     * 条件逻辑删除投稿，仅允许所有者删除。
     */
    int softDeleteManagedVideo(@Param("id") long id, @Param("userId") long userId);

    /**
     * 条件更新投稿封面，仅允许所有者修改。
     */
    int updateVideoCover(@Param("id") long id,
                         @Param("userId") long userId,
                         @Param("coverUrl") String coverUrl);
}
