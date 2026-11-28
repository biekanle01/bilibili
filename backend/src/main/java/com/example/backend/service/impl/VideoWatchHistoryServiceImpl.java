package com.example.backend.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.example.backend.common.BusinessException;
import com.example.backend.common.ErrorCode;
import com.example.backend.common.VideoProcessingStatus;
import com.example.backend.dto.WatchHistoryRow;
import com.example.backend.entity.Video;
import com.example.backend.entity.VideoWatchHistory;
import com.example.backend.mapper.VideoMapper;
import com.example.backend.mapper.VideoWatchHistoryMapper;
import com.example.backend.service.VideoWatchHistoryService;
import com.example.backend.vo.PageResult;
import com.example.backend.vo.WatchHistoryItemVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * <p>
 * 视频观看历史表 服务实现类
 * </p>
 *
 * @author backend
 * @since 2026-11-29
 */
@Service
@RequiredArgsConstructor
public class VideoWatchHistoryServiceImpl extends ServiceImpl<VideoWatchHistoryMapper, VideoWatchHistory>
        implements VideoWatchHistoryService {

    private static final String VIDEO_NOT_FOUND = "视频不存在或已删除";
    private static final String INVALID_PROGRESS = "播放进度不合法";

    private final VideoWatchHistoryMapper historyMapper;
    private final VideoMapper videoMapper;

    @Override
    @Transactional
    public void saveProgress(long videoId, long userId, int progressSeconds, int durationSeconds) {
        Video video = videoMapper.selectById(videoId);
        if (video == null
                || !VideoProcessingStatus.COMPLETED.name().equals(video.getProcessingStatus())) {
            throw new BusinessException(ErrorCode.NOT_FOUND, VIDEO_NOT_FOUND);
        }
        if (progressSeconds < 0 || durationSeconds <= 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, INVALID_PROGRESS);
        }
        int total = video.getDurationSec() != null && video.getDurationSec() > 0
                ? video.getDurationSec()
                : durationSeconds;
        // 进度超出服务端记录的视频时长时做安全修正，避免写入无效位置。
        int safeProgress = Math.min(progressSeconds, total);
        historyMapper.upsertProgress(userId, videoId, safeProgress, total);
    }

    @Override
    public PageResult<WatchHistoryItemVO> pageHistory(long userId, int page, int size) {
        Page<WatchHistoryRow> result = historyMapper.selectHistoryPage(new Page<>(page, size), userId);
        List<WatchHistoryItemVO> list = result.getRecords().stream()
                .map(this::toVO)
                .toList();
        boolean hasMore = (long) page * size < result.getTotal();
        return new PageResult<>(list, result.getCurrent(), result.getSize(), result.getTotal(), hasMore);
    }

    @Override
    public WatchHistoryItemVO getHistory(long videoId, long userId) {
        WatchHistoryRow row = historyMapper.selectHistoryDetail(userId, videoId);
        return row == null ? null : toVO(row);
    }

    @Override
    @Transactional
    public void deleteHistory(long videoId, long userId) {
        historyMapper.softDeleteOne(userId, videoId);
    }

    @Override
    @Transactional
    public void clearHistory(long userId) {
        historyMapper.softDeleteAll(userId);
    }

    private WatchHistoryItemVO toVO(WatchHistoryRow row) {
        return new WatchHistoryItemVO(
                String.valueOf(row.getId()),
                String.valueOf(row.getVideoId()),
                row.getTitle(),
                row.getCoverUrl(),
                row.getUpName(),
                row.getDurationSec(),
                row.getProgressSeconds(),
                row.getLastWatchedAt());
    }
}
