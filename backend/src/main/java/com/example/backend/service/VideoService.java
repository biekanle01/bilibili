package com.example.backend.service;

import com.example.backend.dto.VideoPageQuery;
import com.example.backend.vo.PageResult;
import com.example.backend.vo.VideoDetailVO;
import com.example.backend.vo.VideoListItemVO;
import com.example.backend.vo.VideoProcessingStatusVO;
import com.example.backend.vo.VideoQualityVO;

import java.util.List;

/**
 * 视频业务接口。
 */
public interface VideoService {

    /**
     * 分页查询视频列表，支持关键词搜索、分类筛选与排序。
     *
     * @param viewerId 当前访问者 ID，匿名访问传 null；用于过滤访问者已屏蔽用户的视频
     */
    PageResult<VideoListItemVO> pageVideos(VideoPageQuery query, Long viewerId);

    /**
     * 查询视频详情，不存在或已删除时抛出 40401 业务异常。
     */
    VideoDetailVO getVideoDetail(long id);

    /**
     * 播放量原子自增并返回最新值。
     */
    long incrementPlayCount(long id);

    /**
     * 查询视频处理状态，供投稿后轮询。
     */
    VideoProcessingStatusVO getProcessingStatus(long id);

    /**
     * 查询视频可播放的清晰度列表，仅返回已成功生成的版本。
     */
    List<VideoQualityVO> listVideoQualities(long id);
}
