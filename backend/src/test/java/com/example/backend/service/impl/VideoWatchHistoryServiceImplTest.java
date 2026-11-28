package com.example.backend.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.backend.common.BusinessException;
import com.example.backend.common.ErrorCode;
import com.example.backend.common.VideoProcessingStatus;
import com.example.backend.dto.WatchHistoryRow;
import com.example.backend.entity.Video;
import com.example.backend.mapper.VideoMapper;
import com.example.backend.mapper.VideoWatchHistoryMapper;
import com.example.backend.vo.PageResult;
import com.example.backend.vo.WatchHistoryItemVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class VideoWatchHistoryServiceImplTest {

    private VideoWatchHistoryMapper historyMapper;
    private VideoMapper videoMapper;
    private VideoWatchHistoryServiceImpl historyService;

    @BeforeEach
    void setUp() {
        historyMapper = mock(VideoWatchHistoryMapper.class);
        videoMapper = mock(VideoMapper.class);
        historyService = new VideoWatchHistoryServiceImpl(historyMapper, videoMapper);
    }

    @Test
    void saveProgress_shouldUpsertForPlayableVideo() {
        when(videoMapper.selectById(1L)).thenReturn(playableVideo(120));

        historyService.saveProgress(1L, 7L, 42, 120);

        verify(historyMapper).upsertProgress(7L, 1L, 42, 120);
    }

    @Test
    void saveProgress_shouldBeIdempotentForRepeatedWatching() {
        when(videoMapper.selectById(1L)).thenReturn(playableVideo(120));

        historyService.saveProgress(1L, 7L, 20, 120);
        historyService.saveProgress(1L, 7L, 80, 120);

        verify(historyMapper).upsertProgress(7L, 1L, 20, 120);
        verify(historyMapper).upsertProgress(7L, 1L, 80, 120);
        verify(historyMapper, times(2)).upsertProgress(anyLong(), anyLong(), anyInt(), anyInt());
    }

    @Test
    void saveProgress_shouldUseServerDurationAndClampOutOfRangeProgress() {
        when(videoMapper.selectById(1L)).thenReturn(playableVideo(120));

        historyService.saveProgress(1L, 7L, 999, 120);

        verify(historyMapper).upsertProgress(7L, 1L, 120, 120);
    }

    @Test
    void saveProgress_shouldRejectNegativeProgress() {
        when(videoMapper.selectById(1L)).thenReturn(playableVideo(120));

        BusinessException exception = exceptionOf(() -> historyService.saveProgress(1L, 7L, -1, 120));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.BAD_REQUEST);
        verify(historyMapper, never()).upsertProgress(anyLong(), anyLong(), anyInt(), anyInt());
    }

    @Test
    void saveProgress_shouldRejectNonPositiveDuration() {
        when(videoMapper.selectById(1L)).thenReturn(playableVideo(120));

        BusinessException exception = exceptionOf(() -> historyService.saveProgress(1L, 7L, 10, 0));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.BAD_REQUEST);
        verify(historyMapper, never()).upsertProgress(anyLong(), anyLong(), anyInt(), anyInt());
    }

    @Test
    void saveProgress_shouldRejectMissingVideo() {
        when(videoMapper.selectById(9L)).thenReturn(null);

        BusinessException exception = exceptionOf(() -> historyService.saveProgress(9L, 7L, 10, 100));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.NOT_FOUND);
        verify(historyMapper, never()).upsertProgress(anyLong(), anyLong(), anyInt(), anyInt());
    }

    @Test
    void saveProgress_shouldRejectUnprocessedVideo() {
        Video video = playableVideo(120);
        video.setProcessingStatus(VideoProcessingStatus.PROCESSING.name());
        when(videoMapper.selectById(1L)).thenReturn(video);

        BusinessException exception = exceptionOf(() -> historyService.saveProgress(1L, 7L, 10, 100));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.NOT_FOUND);
        verify(historyMapper, never()).upsertProgress(anyLong(), anyLong(), anyInt(), anyInt());
    }

    @Test
    void pageHistory_shouldMapRowsAndPagingInfo() {
        Page<WatchHistoryRow> mockPage = new Page<>(2, 10, 25);
        mockPage.setRecords(List.of(row(3L, "视频三"), row(2L, "视频二")));
        when(historyMapper.selectHistoryPage(any(), eq(7L))).thenReturn(mockPage);

        PageResult<WatchHistoryItemVO> result = historyService.pageHistory(7L, 2, 10);

        assertThat(result.list()).hasSize(2);
        assertThat(result.list().get(0).id()).isEqualTo("1003");
        assertThat(result.list().get(0).videoId()).isEqualTo("3");
        assertThat(result.list().get(0).title()).isEqualTo("视频三");
        assertThat(result.page()).isEqualTo(2);
        assertThat(result.size()).isEqualTo(10);
        assertThat(result.total()).isEqualTo(25);
        assertThat(result.hasMore()).isTrue();
    }

    @Test
    void pageHistory_shouldReturnEmptyPage() {
        Page<WatchHistoryRow> mockPage = new Page<>(1, 10, 0);
        mockPage.setRecords(List.of());
        when(historyMapper.selectHistoryPage(any(), eq(7L))).thenReturn(mockPage);

        PageResult<WatchHistoryItemVO> result = historyService.pageHistory(7L, 1, 10);

        assertThat(result.list()).isEmpty();
        assertThat(result.total()).isZero();
        assertThat(result.hasMore()).isFalse();
    }

    @Test
    void getHistory_shouldReturnNullWhenNoRecord() {
        when(historyMapper.selectHistoryDetail(7L, 1L)).thenReturn(null);

        assertThat(historyService.getHistory(1L, 7L)).isNull();
    }

    @Test
    void getHistory_shouldMapExistingRecord() {
        when(historyMapper.selectHistoryDetail(7L, 1L)).thenReturn(row(1L, "视频一"));

        WatchHistoryItemVO result = historyService.getHistory(1L, 7L);

        assertThat(result).isNotNull();
        assertThat(result.videoId()).isEqualTo("1");
        assertThat(result.progressSeconds()).isEqualTo(30);
    }

    @Test
    void deleteHistory_shouldSoftDeleteForCurrentUser() {
        historyService.deleteHistory(1L, 7L);

        verify(historyMapper).softDeleteOne(7L, 1L);
    }

    @Test
    void clearHistory_shouldSoftDeleteAllForCurrentUser() {
        historyService.clearHistory(7L);

        verify(historyMapper).softDeleteAll(7L);
    }

    private Video playableVideo(int duration) {
        Video video = new Video();
        video.setProcessingStatus(VideoProcessingStatus.COMPLETED.name());
        video.setDurationSec(duration);
        return video;
    }

    private WatchHistoryRow row(long videoId, String title) {
        WatchHistoryRow row = new WatchHistoryRow();
        row.setId(videoId + 1000);
        row.setVideoId(videoId);
        row.setTitle(title);
        row.setCoverUrl("https://example.com/cover/" + videoId + ".jpg");
        row.setUpName("UP 主");
        row.setDurationSec(120);
        row.setProgressSeconds(30);
        row.setLastWatchedAt(LocalDateTime.of(2026, 11, 29, 10, 0));
        return row;
    }

    private BusinessException exceptionOf(Runnable action) {
        try {
            action.run();
        } catch (BusinessException exception) {
            return exception;
        }
        throw new AssertionError("预期抛出 BusinessException");
    }
}
