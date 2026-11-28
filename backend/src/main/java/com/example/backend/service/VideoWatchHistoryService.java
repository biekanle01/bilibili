package com.example.backend.service;

import com.baomidou.mybatisplus.spring.service.IService;
import com.example.backend.entity.VideoWatchHistory;
import com.example.backend.vo.PageResult;
import com.example.backend.vo.WatchHistoryItemVO;

/**
 * <p>
 * 视频观看历史表 服务类
 * </p>
 *
 * @author backend
 * @since 2026-11-29
 */
public interface VideoWatchHistoryService extends IService<VideoWatchHistory> {

    /**
     * 新增或更新当前用户对指定视频的观看进度。
     */
    void saveProgress(long videoId, long userId, int progressSeconds, int durationSeconds);

    /**
     * 分页查询当前用户观看历史，按最后观看时间倒序。
     */
    PageResult<WatchHistoryItemVO> pageHistory(long userId, int page, int size);

    /**
     * 查询当前用户对指定视频的观看历史，无记录或视频不可见时返回 null。
     */
    WatchHistoryItemVO getHistory(long videoId, long userId);

    /**
     * 删除当前用户对指定视频的观看历史，幂等。
     */
    void deleteHistory(long videoId, long userId);

    /**
     * 清空当前用户的全部观看历史，幂等。
     */
    void clearHistory(long userId);
}
