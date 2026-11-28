package com.example.backend.service;

import com.example.backend.vo.PageResult;
import com.example.backend.vo.VideoDetailVO;
import com.example.backend.vo.VideoListItemVO;

/**
 * 视频业务接口。
 */
public interface VideoService {

    /**
     * 分页查询视频列表，按创建时间倒序。
     */
    PageResult<VideoListItemVO> pageVideos(int page, int size);

    /**
     * 查询视频详情，不存在或已删除时抛出 40401 业务异常。
     */
    VideoDetailVO getVideoDetail(long id);

    /**
     * 播放量原子自增并返回最新值。
     */
    long incrementPlayCount(long id);
}
