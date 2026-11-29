package com.example.backend.service;

import com.example.backend.dto.UpdateVideoRequest;
import com.example.backend.dto.VideoManagementPageQuery;
import com.example.backend.vo.PageResult;
import com.example.backend.vo.VideoManagementVO;

/**
 * 当前登录用户的投稿管理：列表、编辑与删除。
 */
public interface VideoManagementService {

    /**
     * 分页查询当前用户的全部投稿，支持状态筛选与标题搜索。
     */
    PageResult<VideoManagementVO> pageMyVideos(long userId, VideoManagementPageQuery query);

    /**
     * 修改自己投稿的标题、简介与分类。
     */
    VideoManagementVO updateVideo(long userId, long videoId, UpdateVideoRequest request);

    /**
     * 逻辑删除自己的投稿，并尽力清理该视频独占的媒体对象。
     */
    void deleteVideo(long userId, long videoId);
}
