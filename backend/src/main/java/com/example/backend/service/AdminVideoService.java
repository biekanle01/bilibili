package com.example.backend.service;

import com.example.backend.dto.AdminVideoQuery;
import com.example.backend.dto.RestoreVideoRequest;
import com.example.backend.dto.TakedownVideoRequest;
import com.example.backend.vo.AdminVideoDetailVO;
import com.example.backend.vo.AdminVideoListVO;
import com.example.backend.vo.AdminVideoOperationVO;
import com.example.backend.vo.PageResult;

/**
 * 管理员视频管理：分页检索、详情、违规下架、恢复与操作记录。
 * 管理员身份由调用方从认证上下文取得，本接口不接受请求参数指定。
 */
public interface AdminVideoService {

    /**
     * 管理员视频分页列表，支持标题/视频 ID/投稿用户搜索与状态筛选。
     */
    PageResult<AdminVideoListVO> pageVideos(AdminVideoQuery query);

    /**
     * 管理员视频详情，包含审核、可见、处理状态与现有统计。
     */
    AdminVideoDetailVO getVideoDetail(long videoId);

    /**
     * 违规下架：仅切换可见状态，不删除视频文件与业务数据。
     */
    AdminVideoDetailVO takedownVideo(long videoId, long adminUserId, TakedownVideoRequest request);

    /**
     * 恢复被管理员下架的视频：仅切换可见状态，处理失败的视频仍不可播放。
     */
    AdminVideoDetailVO restoreVideo(long videoId, long adminUserId, RestoreVideoRequest request);

    /**
     * 指定视频的管理员操作记录分页。
     */
    PageResult<AdminVideoOperationVO> pageOperations(long videoId, int page, int size);
}
