package com.example.backend.service.impl;

import com.example.backend.common.BusinessException;
import com.example.backend.common.ErrorCode;
import com.example.backend.dto.AdminVideoDetailRow;
import com.example.backend.dto.AdminVideoOperationRow;
import com.example.backend.dto.AdminVideoQuery;
import com.example.backend.dto.AdminVideoRow;
import com.example.backend.dto.RestoreVideoRequest;
import com.example.backend.dto.TakedownVideoRequest;
import com.example.backend.entity.Video;
import com.example.backend.entity.VideoAdminOperation;
import com.example.backend.mapper.AdminVideoMapper;
import com.example.backend.mapper.VideoAdminOperationMapper;
import com.example.backend.mapper.VideoMapper;
import com.example.backend.service.VideoQualityService;
import com.example.backend.vo.AdminVideoDetailVO;
import com.example.backend.vo.AdminVideoListVO;
import com.example.backend.vo.AdminVideoOperationVO;
import com.example.backend.vo.PageResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AdminVideoServiceImplTest {

    private AdminVideoMapper adminVideoMapper;
    private VideoMapper videoMapper;
    private VideoAdminOperationMapper operationMapper;
    private VideoQualityService videoQualityService;
    private AdminVideoServiceImpl service;

    @BeforeEach
    void setUp() {
        adminVideoMapper = mock(AdminVideoMapper.class);
        videoMapper = mock(VideoMapper.class);
        operationMapper = mock(VideoAdminOperationMapper.class);
        videoQualityService = mock(VideoQualityService.class);
        service = new AdminVideoServiceImpl(adminVideoMapper, videoMapper, operationMapper, videoQualityService);
    }

    @Test
    void pageVideos_shouldUseServerSidePaginationAndFilters() {
        AdminVideoQuery query = new AdminVideoQuery();
        query.setPage(2);
        query.setSize(10);
        query.setVideoId(100L);
        query.setTitle(" 100%_测试 ");
        query.setUserId(9L);
        query.setReviewStatus("APPROVED");
        query.setVisibilityStatus("VISIBLE");
        query.setSort("OLDEST");
        when(adminVideoMapper.countVideos(100L, "100/%/_测试", 9L, "APPROVED", "VISIBLE"))
                .thenReturn(21L);
        when(adminVideoMapper.selectVideoPage(100L, "100/%/_测试", 9L, "APPROVED", "VISIBLE",
                true, 10L, 10)).thenReturn(List.of(listRow()));

        PageResult<AdminVideoListVO> result = service.pageVideos(query);

        assertThat(result.total()).isEqualTo(21);
        assertThat(result.page()).isEqualTo(2);
        assertThat(result.size()).isEqualTo(10);
        assertThat(result.hasMore()).isTrue();
        assertThat(result.list()).hasSize(1);
        assertThat(result.list().get(0).id()).isEqualTo("100");
        assertThat(result.list().get(0).userId()).isEqualTo("9");
        assertThat(result.list().get(0).uploaderNickname()).isEqualTo("投稿者");
        assertThat(result.list().get(0).visibilityStatus()).isEqualTo("VISIBLE");
    }

    @Test
    void pageVideos_shouldSkipPageQueryWhenTotalIsZero() {
        AdminVideoQuery query = new AdminVideoQuery();
        when(adminVideoMapper.countVideos(isNull(), isNull(), isNull(), isNull(), isNull()))
                .thenReturn(0L);

        PageResult<AdminVideoListVO> result = service.pageVideos(query);

        assertThat(result.list()).isEmpty();
        assertThat(result.hasMore()).isFalse();
        verify(adminVideoMapper, never()).selectVideoPage(
                any(), any(), any(), any(), any(), anyBoolean(), anyLong(), anyInt());
    }

    @Test
    void getVideoDetail_shouldMapExistingStatisticsAndQualities() {
        when(adminVideoMapper.selectVideoDetail(100L)).thenReturn(detailRow());
        when(videoQualityService.listAvailable(100L)).thenReturn(List.of());

        AdminVideoDetailVO detail = service.getVideoDetail(100L);

        assertThat(detail.id()).isEqualTo("100");
        assertThat(detail.userId()).isEqualTo("9");
        assertThat(detail.categoryName()).isEqualTo("科技");
        assertThat(detail.reviewStatus()).isEqualTo("APPROVED");
        assertThat(detail.processingStatus()).isEqualTo("COMPLETED");
        assertThat(detail.visibilityStatus()).isEqualTo("VISIBLE");
        assertThat(detail.playCount()).isEqualTo(10);
        assertThat(detail.likeCount()).isEqualTo(2);
        assertThat(detail.favoriteCount()).isEqualTo(3);
    }

    @Test
    void getVideoDetail_shouldReturnNotFound() {
        when(adminVideoMapper.selectVideoDetail(99L)).thenReturn(null);

        BusinessException exception = exceptionOf(() -> service.getVideoDetail(99L));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.NOT_FOUND);
    }

    @Test
    void takedownVideo_shouldHideAndRecordOperation() {
        when(videoMapper.selectById(100L)).thenReturn(video("VISIBLE"));
        when(adminVideoMapper.hideVideo(100L)).thenReturn(1);
        when(adminVideoMapper.selectVideoDetail(100L)).thenReturn(detailRow());

        AdminVideoDetailVO detail = service.takedownVideo(
                100L, 66L, new TakedownVideoRequest(" 发布违规内容 "));

        assertThat(detail.id()).isEqualTo("100");
        ArgumentCaptor<VideoAdminOperation> captor = ArgumentCaptor.forClass(VideoAdminOperation.class);
        verify(operationMapper).insert(captor.capture());
        VideoAdminOperation operation = captor.getValue();
        assertThat(operation.getVideoId()).isEqualTo(100L);
        assertThat(operation.getAdminUserId()).isEqualTo(66L);
        assertThat(operation.getOperationType()).isEqualTo("TAKEDOWN");
        assertThat(operation.getReason()).isEqualTo("发布违规内容");
        assertThat(operation.getCreatedAt()).isNotNull();
        // 下架只切换可见状态：不删除视频记录、不删除原始视频文件
        verify(adminVideoMapper, never()).deleteById(anyLong());
        verify(videoMapper, never()).softDeleteManagedVideo(anyLong(), anyLong());
    }

    @Test
    void takedownVideo_shouldRejectBlankReason() {
        when(videoMapper.selectById(100L)).thenReturn(video("VISIBLE"));

        BusinessException exception = exceptionOf(() ->
                service.takedownVideo(100L, 66L, new TakedownVideoRequest("   ")));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.BAD_REQUEST);
        verify(adminVideoMapper, never()).hideVideo(anyLong());
        verify(operationMapper, never()).insert(any(VideoAdminOperation.class));
    }

    @Test
    void takedownVideo_shouldRejectAlreadyHiddenVideo() {
        when(videoMapper.selectById(100L)).thenReturn(video("HIDDEN"));

        BusinessException exception = exceptionOf(() ->
                service.takedownVideo(100L, 66L, new TakedownVideoRequest("违规")));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.CONFLICT);
        verify(adminVideoMapper, never()).hideVideo(anyLong());
        verify(operationMapper, never()).insert(any(VideoAdminOperation.class));
    }

    @Test
    void takedownVideo_shouldConflictWhenConcurrentUpdateLoses() {
        when(videoMapper.selectById(100L)).thenReturn(video("VISIBLE"));
        when(adminVideoMapper.hideVideo(100L)).thenReturn(0);

        BusinessException exception = exceptionOf(() ->
                service.takedownVideo(100L, 66L, new TakedownVideoRequest("违规")));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.CONFLICT);
        verify(operationMapper, never()).insert(any(VideoAdminOperation.class));
    }

    @Test
    void takedownVideo_shouldReturnNotFoundForMissingVideo() {
        when(videoMapper.selectById(99L)).thenReturn(null);

        BusinessException exception = exceptionOf(() ->
                service.takedownVideo(99L, 66L, new TakedownVideoRequest("违规")));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.NOT_FOUND);
    }

    @Test
    void restoreVideo_shouldOnlyRestoreVisibilityAndRecordOperation() {
        when(videoMapper.selectById(100L)).thenReturn(video("HIDDEN"));
        when(adminVideoMapper.restoreVideo(100L)).thenReturn(1);
        when(adminVideoMapper.selectVideoDetail(100L)).thenReturn(detailRow());

        service.restoreVideo(100L, 66L, new RestoreVideoRequest("申诉通过"));

        verify(adminVideoMapper).restoreVideo(100L);
        // 恢复不触碰处理状态：处理失败视频仍不可播放
        verify(videoMapper, never()).markProcessingCompleted(
                anyLong(), anyString(), any(), anyInt(), anyInt(), anyInt(), anyString(), anyLong());
        ArgumentCaptor<VideoAdminOperation> captor = ArgumentCaptor.forClass(VideoAdminOperation.class);
        verify(operationMapper).insert(captor.capture());
        assertThat(captor.getValue().getOperationType()).isEqualTo("RESTORE");
        assertThat(captor.getValue().getReason()).isEqualTo("申诉通过");
    }

    @Test
    void restoreVideo_shouldAllowEmptyReasonAndBody() {
        when(videoMapper.selectById(100L)).thenReturn(video("HIDDEN"));
        when(adminVideoMapper.restoreVideo(100L)).thenReturn(1);
        when(adminVideoMapper.selectVideoDetail(100L)).thenReturn(detailRow());

        service.restoreVideo(100L, 66L, null);

        ArgumentCaptor<VideoAdminOperation> captor = ArgumentCaptor.forClass(VideoAdminOperation.class);
        verify(operationMapper).insert(captor.capture());
        assertThat(captor.getValue().getReason()).isNull();
    }

    @Test
    void restoreVideo_shouldRejectVisibleVideo() {
        when(videoMapper.selectById(100L)).thenReturn(video("VISIBLE"));

        BusinessException exception = exceptionOf(() ->
                service.restoreVideo(100L, 66L, new RestoreVideoRequest(null)));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.CONFLICT);
        verify(adminVideoMapper, never()).restoreVideo(anyLong());
        verify(operationMapper, never()).insert(any(VideoAdminOperation.class));
    }

    @Test
    void pageOperations_shouldPageAndMapAdminNickname() {
        when(videoMapper.selectById(100L)).thenReturn(video("HIDDEN"));
        when(operationMapper.countByVideo(100L)).thenReturn(3L);
        when(operationMapper.selectPageByVideo(100L, 0L, 20)).thenReturn(List.of(operationRow()));

        PageResult<AdminVideoOperationVO> result = service.pageOperations(100L, 1, 20);

        assertThat(result.total()).isEqualTo(3);
        assertThat(result.hasMore()).isFalse();
        assertThat(result.list().get(0).operationType()).isEqualTo("TAKEDOWN");
        assertThat(result.list().get(0).adminNickname()).isEqualTo("管理员");
        assertThat(result.list().get(0).videoId()).isEqualTo("100");
    }

    @Test
    void pageOperations_shouldReturnNotFoundForMissingVideo() {
        when(videoMapper.selectById(99L)).thenReturn(null);

        BusinessException exception = exceptionOf(() -> service.pageOperations(99L, 1, 20));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.NOT_FOUND);
    }

    private Video video(String visibilityStatus) {
        Video video = new Video();
        video.setId(100L);
        video.setUserId(9L);
        video.setProcessingStatus("COMPLETED");
        video.setReviewStatus("APPROVED");
        video.setVisibilityStatus(visibilityStatus);
        video.setIsDeleted(0);
        return video;
    }

    private AdminVideoRow listRow() {
        AdminVideoRow row = new AdminVideoRow();
        row.setId(100L);
        row.setTitle("测试视频");
        row.setCoverUrl("https://example.com/cover.jpg");
        row.setUserId(9L);
        row.setUploaderNickname("投稿者");
        row.setCreatedAt(LocalDateTime.of(2026, 11, 20, 10, 0));
        row.setReviewStatus("APPROVED");
        row.setProcessingStatus("COMPLETED");
        row.setVisibilityStatus("VISIBLE");
        return row;
    }

    private AdminVideoDetailRow detailRow() {
        AdminVideoDetailRow row = new AdminVideoDetailRow();
        row.setId(100L);
        row.setTitle("测试视频");
        row.setDescription("测试简介");
        row.setCoverUrl("https://example.com/cover.jpg");
        row.setVideoUrl("https://example.com/video.mp4");
        row.setDurationSec(120);
        row.setUserId(9L);
        row.setUploaderNickname("投稿者");
        row.setUploaderUsername("uploader");
        row.setCreatedAt(LocalDateTime.of(2026, 11, 20, 10, 0));
        row.setCategoryId(5L);
        row.setCategoryName("科技");
        row.setReviewStatus("APPROVED");
        row.setProcessingStatus("COMPLETED");
        row.setVisibilityStatus("VISIBLE");
        row.setPlayCount(10L);
        row.setLikeCount(2L);
        row.setFavoriteCount(3L);
        return row;
    }

    private AdminVideoOperationRow operationRow() {
        AdminVideoOperationRow row = new AdminVideoOperationRow();
        row.setId(1L);
        row.setVideoId(100L);
        row.setAdminUserId(66L);
        row.setAdminNickname("管理员");
        row.setOperationType("TAKEDOWN");
        row.setReason("违规");
        row.setCreatedAt(LocalDateTime.of(2026, 11, 22, 10, 0));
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
