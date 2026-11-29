package com.example.backend.service.impl;

import com.example.backend.common.BusinessException;
import com.example.backend.common.DanmakuType;
import com.example.backend.common.ErrorCode;
import com.example.backend.common.SensitiveWordChecker;
import com.example.backend.common.VideoProcessingStatus;
import com.example.backend.config.DanmakuProperties;
import com.example.backend.dto.CreateDanmakuRequest;
import com.example.backend.dto.DanmakuQuery;
import com.example.backend.dto.ReportDanmakuRequest;
import com.example.backend.entity.Video;
import com.example.backend.entity.VideoDanmaku;
import com.example.backend.mapper.VideoDanmakuMapper;
import com.example.backend.mapper.VideoDanmakuReportMapper;
import com.example.backend.mapper.VideoMapper;
import com.example.backend.service.UserBlockService;
import com.example.backend.vo.DanmakuSegmentVO;
import com.example.backend.vo.DanmakuVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class VideoDanmakuServiceImplTest {

    private VideoDanmakuMapper danmakuMapper;
    private VideoDanmakuReportMapper reportMapper;
    private VideoMapper videoMapper;
    private SensitiveWordChecker sensitiveWordChecker;
    private UserBlockService userBlockService;
    private VideoDanmakuServiceImpl service;

    @BeforeEach
    void setUp() {
        danmakuMapper = mock(VideoDanmakuMapper.class);
        reportMapper = mock(VideoDanmakuReportMapper.class);
        videoMapper = mock(VideoMapper.class);
        sensitiveWordChecker = mock(SensitiveWordChecker.class);
        userBlockService = mock(UserBlockService.class);
        DanmakuProperties properties = new DanmakuProperties();
        service = new VideoDanmakuServiceImpl(
                danmakuMapper, reportMapper, videoMapper, sensitiveWordChecker, properties,
                userBlockService);
    }

    @Test
    void pageDanmaku_shouldReturnWindowAndHasMore() {
        when(videoMapper.selectById(1L)).thenReturn(playableVideo());
        when(danmakuMapper.selectByTimeRange(1L, 0L, 30_000L, 3, null))
                .thenReturn(List.of(danmaku(1L, 1000L), danmaku(2L, 2000L), danmaku(3L, 3000L)));

        DanmakuQuery query = new DanmakuQuery();
        query.setLimit(2);

        DanmakuSegmentVO result = service.pageDanmaku(1L, query, null);

        assertThat(result.fromMs()).isZero();
        assertThat(result.toMs()).isEqualTo(30_000L);
        assertThat(result.hasMore()).isTrue();
        assertThat(result.list()).hasSize(2);
        assertThat(result.list().get(0).id()).isEqualTo("1");
    }

    @Test
    void pageDanmaku_shouldRejectWindowOverSixtySeconds() {
        when(videoMapper.selectById(1L)).thenReturn(playableVideo());
        DanmakuQuery query = new DanmakuQuery();
        query.setFromMs(0L);
        query.setToMs(60_001L);

        assertError(() -> service.pageDanmaku(1L, query, null), ErrorCode.BAD_REQUEST);
        verify(danmakuMapper, never()).selectByTimeRange(anyLong(), anyLong(), anyLong(), anyInt(), any());
    }

    @Test
    void pageDanmaku_shouldRejectMissingOrUnplayableVideo() {
        when(videoMapper.selectById(9L)).thenReturn(null);
        assertError(() -> service.pageDanmaku(9L, new DanmakuQuery(), null), ErrorCode.NOT_FOUND);

        Video processing = playableVideo();
        processing.setProcessingStatus(VideoProcessingStatus.PROCESSING.name());
        when(videoMapper.selectById(2L)).thenReturn(processing);
        assertError(() -> service.pageDanmaku(2L, new DanmakuQuery(), null), ErrorCode.NOT_FOUND);
    }

    @Test
    void createDanmaku_shouldRejectBlockedVideoOwner() {
        Video video = playableVideo();
        video.setUserId(2L);
        when(videoMapper.selectById(1L)).thenReturn(video);
        when(userBlockService.hasBlockRelation(7L, 2L)).thenReturn(true);

        assertError(() -> service.createDanmaku(
                        1L, 7L, request("前方高能", 12_000L, "scroll", "#ffffff", "medium")),
                ErrorCode.FORBIDDEN);
        verify(danmakuMapper, never()).insert(any(VideoDanmaku.class));
    }

    @Test
    void createDanmaku_shouldPersistValidatedComment() {
        when(videoMapper.selectById(1L)).thenReturn(playableVideo());
        when(sensitiveWordChecker.contains(anyString())).thenReturn(false);
        when(danmakuMapper.selectLatestCreatedAt(7L)).thenReturn(null);
        when(danmakuMapper.countByUserSince(eq(7L), any())).thenReturn(0L);
        when(danmakuMapper.countDuplicate(eq(7L), eq(1L), anyString(), any())).thenReturn(0L);
        doAnswer(invocation -> {
            VideoDanmaku argument = invocation.getArgument(0);
            argument.setId(11L);
            return 1;
        }).when(danmakuMapper).insert(any(VideoDanmaku.class));

        DanmakuVO result = service.createDanmaku(
                1L, 7L, request("前方高能", 12_000L, "scroll", "#ffffff", "medium"));

        assertThat(result.id()).isEqualTo("11");
        assertThat(result.userId()).isEqualTo("7");
        assertThat(result.type()).isEqualTo(DanmakuType.SCROLL.name());

        ArgumentCaptor<VideoDanmaku> captor = ArgumentCaptor.forClass(VideoDanmaku.class);
        verify(danmakuMapper).insert(captor.capture());
        assertThat(captor.getValue().getContent()).isEqualTo("前方高能");
        assertThat(captor.getValue().getStatus()).isEqualTo("NORMAL");
        assertThat(captor.getValue().getColor()).isEqualTo("#FFFFFF");
    }

    @Test
    void createDanmaku_shouldRejectSensitiveContent() {
        when(videoMapper.selectById(1L)).thenReturn(playableVideo());
        when(sensitiveWordChecker.contains("敏感词")).thenReturn(true);

        assertError(() -> service.createDanmaku(
                1L, 7L, request("敏感词", 1000L, "SCROLL", "#FFFFFF", "MEDIUM")),
                ErrorCode.CONTENT_SENSITIVE);
        verify(danmakuMapper, never()).insert(any(VideoDanmaku.class));
    }

    @Test
    void createDanmaku_shouldRejectInvalidFields() {
        when(videoMapper.selectById(1L)).thenReturn(playableVideo());

        assertError(() -> service.createDanmaku(
                1L, 7L, request("a".repeat(101), 1000L, "SCROLL", "#FFFFFF", "MEDIUM")),
                ErrorCode.BAD_REQUEST);
        assertError(() -> service.createDanmaku(
                1L, 7L, request("含换行\n内容", 1000L, "SCROLL", "#FFFFFF", "MEDIUM")),
                ErrorCode.BAD_REQUEST);
        assertError(() -> service.createDanmaku(
                1L, 7L, request("内容", 1000L, "LEFT", "#FFFFFF", "MEDIUM")),
                ErrorCode.BAD_REQUEST);
        assertError(() -> service.createDanmaku(
                1L, 7L, request("内容", 1000L, "SCROLL", "#123456", "MEDIUM")),
                ErrorCode.BAD_REQUEST);
        assertError(() -> service.createDanmaku(
                1L, 7L, request("内容", 1000L, "SCROLL", "#FFFFFF", "HUGE")),
                ErrorCode.BAD_REQUEST);
        assertError(() -> service.createDanmaku(
                1L, 7L, request("内容", 200_000L, "SCROLL", "#FFFFFF", "MEDIUM")),
                ErrorCode.BAD_REQUEST);
    }

    @Test
    void createDanmaku_shouldEnforceMinimumInterval() {
        when(videoMapper.selectById(1L)).thenReturn(playableVideo());
        when(sensitiveWordChecker.contains(anyString())).thenReturn(false);
        when(danmakuMapper.selectLatestCreatedAt(7L)).thenReturn(LocalDateTime.now());

        assertError(() -> service.createDanmaku(
                1L, 7L, request("内容", 1000L, "SCROLL", "#FFFFFF", "MEDIUM")),
                ErrorCode.TOO_MANY_REQUESTS);
    }

    @Test
    void createDanmaku_shouldEnforceWindowLimit() {
        when(videoMapper.selectById(1L)).thenReturn(playableVideo());
        when(sensitiveWordChecker.contains(anyString())).thenReturn(false);
        when(danmakuMapper.selectLatestCreatedAt(7L)).thenReturn(LocalDateTime.now().minusMinutes(2));
        when(danmakuMapper.countByUserSince(eq(7L), any())).thenReturn(20L);

        assertError(() -> service.createDanmaku(
                1L, 7L, request("内容", 1000L, "SCROLL", "#FFFFFF", "MEDIUM")),
                ErrorCode.TOO_MANY_REQUESTS);
    }

    @Test
    void createDanmaku_shouldRejectDuplicateContent() {
        when(videoMapper.selectById(1L)).thenReturn(playableVideo());
        when(sensitiveWordChecker.contains(anyString())).thenReturn(false);
        when(danmakuMapper.selectLatestCreatedAt(7L)).thenReturn(LocalDateTime.now().minusMinutes(2));
        when(danmakuMapper.countByUserSince(eq(7L), any())).thenReturn(0L);
        when(danmakuMapper.countDuplicate(eq(7L), eq(1L), eq("重复"), any())).thenReturn(1L);

        assertError(() -> service.createDanmaku(
                1L, 7L, request("重复", 1000L, "SCROLL", "#FFFFFF", "MEDIUM")),
                ErrorCode.BAD_REQUEST);
    }

    @Test
    void deleteDanmaku_shouldOnlyAllowAuthor() {
        when(danmakuMapper.selectById(5L)).thenReturn(danmaku(5L, 1000L));

        service.deleteDanmaku(5L, 7L);
        verify(danmakuMapper).deleteById(5L);

        assertError(() -> service.deleteDanmaku(5L, 8L), ErrorCode.FORBIDDEN);
    }

    @Test
    void deleteDanmaku_shouldReturnNotFound() {
        when(danmakuMapper.selectById(99L)).thenReturn(null);

        assertError(() -> service.deleteDanmaku(99L, 7L), ErrorCode.NOT_FOUND);
    }

    @Test
    void reportDanmaku_shouldPersistReport() {
        when(danmakuMapper.selectById(5L)).thenReturn(danmaku(5L, 1000L));
        when(reportMapper.selectCount(any())).thenReturn(0L);

        service.reportDanmaku(5L, 7L, new ReportDanmakuRequest("攻击性内容", "补充说明"));

        ArgumentCaptor<com.example.backend.entity.VideoDanmakuReport> captor =
                ArgumentCaptor.forClass(com.example.backend.entity.VideoDanmakuReport.class);
        verify(reportMapper).insert(captor.capture());
        assertThat(captor.getValue().getReason()).isEqualTo("攻击性内容");
        assertThat(captor.getValue().getStatus()).isEqualTo("PENDING");
    }

    @Test
    void reportDanmaku_shouldRejectDuplicateAndMissing() {
        when(danmakuMapper.selectById(5L)).thenReturn(danmaku(5L, 1000L));
        when(reportMapper.selectCount(any())).thenReturn(1L);

        assertError(() -> service.reportDanmaku(
                5L, 7L, new ReportDanmakuRequest("重复举报", null)), ErrorCode.DUPLICATE_REPORT);

        when(danmakuMapper.selectById(99L)).thenReturn(null);
        assertError(() -> service.reportDanmaku(
                99L, 7L, new ReportDanmakuRequest("原因", null)), ErrorCode.NOT_FOUND);
    }

    private CreateDanmakuRequest request(String content, long time, String type, String color, String fontSize) {
        return new CreateDanmakuRequest(content, time, type, color, fontSize);
    }

    private Video playableVideo() {
        Video video = new Video();
        video.setId(1L);
        video.setProcessingStatus(VideoProcessingStatus.COMPLETED.name());
        video.setDurationSec(100);
        return video;
    }

    private VideoDanmaku danmaku(long id, long timeOffsetMs) {
        VideoDanmaku danmaku = new VideoDanmaku();
        danmaku.setId(id);
        danmaku.setVideoId(1L);
        danmaku.setUserId(7L);
        danmaku.setContent("弹幕");
        danmaku.setTimeOffsetMs(timeOffsetMs);
        danmaku.setType("SCROLL");
        danmaku.setColor("#FFFFFF");
        danmaku.setFontSize("MEDIUM");
        danmaku.setStatus("NORMAL");
        danmaku.setCreatedAt(LocalDateTime.now());
        return danmaku;
    }

    private void assertError(Runnable runnable, ErrorCode expected) {
        assertThatThrownBy(runnable::run)
                .isInstanceOf(BusinessException.class)
                .satisfies(exception -> assertThat(((BusinessException) exception).getErrorCode())
                        .isEqualTo(expected));
    }
}
