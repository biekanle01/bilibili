package com.example.backend.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.backend.entity.Video;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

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
     */
    Page<Video> searchVideos(Page<Video> page,
                             @Param("keyword") String keyword,
                             @Param("categoryId") Long categoryId,
                             @Param("sort") String sort);
}
