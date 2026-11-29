package com.example.backend.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.backend.common.BusinessException;
import com.example.backend.common.ErrorCode;
import com.example.backend.common.SensitiveWordChecker;
import com.example.backend.common.VideoProcessingStatus;
import com.example.backend.config.MinioProperties;
import com.example.backend.dto.UpdateVideoRequest;
import com.example.backend.dto.VideoManagementPageQuery;
import com.example.backend.dto.VideoManagementRow;
import com.example.backend.entity.Video;
import com.example.backend.entity.VideoCategory;
import com.example.backend.mapper.VideoCategoryMapper;
import com.example.backend.mapper.VideoMapper;
import com.example.backend.service.VideoQualityService;
import com.example.backend.storage.StorageService;
import com.example.backend.vo.PageResult;
import com.example.backend.vo.VideoManagementVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class VideoManagementServiceImplTest {

    private static final long USER_ID = 7L;
    private static final long VIDEO_ID = 1L;

    private VideoMapper videoMapper;
    private VideoCategoryMapper categoryMapper;
    private SensitiveWordChecker sensitiveWordChecker;
    private StorageService storageService;
    private VideoQualityService videoQualityService;
    private VideoManagementServiceImpl service;

    @BeforeEach
    void setUp() {
        videoMapper = mock(VideoMapper.class);
        categoryMapper = mock(VideoCategoryMapper.class);
        sensitiveWordChecker = mock(SensitiveWordChecker.class);
        storageService = mock(StorageService.class);
        videoQualityService = mock(VideoQualityService.class);
        MinioProperties minioProperties = new MinioProperties();
        minioProperties.setBucket("bilibili-media");
        service = new VideoManagementServiceImpl(
                videoMapper, categoryMapper, sensitiveWordChecker, storageService, minioProperties,
                videoQualityService);
    }

    @Test
    void pageMyVideos_shouldMapRowsAndPassFilters() {
        VideoManagementPageQuery query = new VideoManagementPageQuery();
        query.setPage(2);
        query.setSize(10);
        query.setStatus("FAILED");
        query.setKeyword("100%");
        Page<VideoManagementRow> mockPage = new Page<>(2, 10, 15);
        mockPage.setRecords(List.of(row()));
        when(videoMapper.selectManagedVideos(any(), eq(USER_ID), eq("FAILED"), eq("100/%")))
                .thenReturn(mockPage);

        PageResult<VideoManagementVO> result = service.pageMyVideos(USER_ID, query);

        assertThat(result.list()).hasSize(1);
        assertThat(result.list().get(0).id()).isEqualTo("1");
        assertThat(result.list().get(0).likeCount()).isEqualTo(3);
        assertThat(result.list().get(0).processingStatus()).isEqualTo("FAILED");
        assertThat(result.page()).isEqualTo(2);
        assertThat(result.total()).isEqualTo(15);
    }

    @Test
    void updateVideo_shouldUpdateOwnedCompletedVideo() {
        when(videoMapper.selectById(VIDEO_ID)).thenReturn(ownedVideo(VideoProcessingStatus.COMPLETED));
        when(categoryMapper.selectById(3L)).thenReturn(new VideoCategory());
        when(sensitiveWordChecker.contains(any())).thenReturn(false);
        when(videoMapper.updateManagedVideo(VIDEO_ID, USER_ID, "新标题", "新简介", 3L)).thenReturn(1);
        when(videoMapper.selectManagedVideo(VIDEO_ID, USER_ID)).thenReturn(row());

        VideoManagementVO result = service.updateVideo(USER_ID, VIDEO_ID,
                new UpdateVideoRequest(" 新标题 ", " 新简介 ", 3L));

        assertThat(result.id()).isEqualTo("1");
        verify(videoMapper).updateManagedVideo(VIDEO_ID, USER_ID, "新标题", "新简介", 3L);
    }

    @Test
    void updateVideo_shouldRejectOtherUsersVideo() {
        Video video = ownedVideo(VideoProcessingStatus.COMPLETED);
        video.setUserId(99L);
        when(videoMapper.selectById(VIDEO_ID)).thenReturn(video);

        BusinessException exception = exceptionOf(() -> service.updateVideo(USER_ID, VIDEO_ID,
                new UpdateVideoRequest("标题", "简介", 3L)));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.FORBIDDEN);
        verify(videoMapper, never()).updateManagedVideo(anyLong(), anyLong(), any(), any(), anyLong());
    }

    @Test
    void updateVideo_shouldRejectMissingVideo() {
        when(videoMapper.selectById(VIDEO_ID)).thenReturn(null);

        BusinessException exception = exceptionOf(() -> service.updateVideo(USER_ID, VIDEO_ID,
                new UpdateVideoRequest("标题", "简介", 3L)));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.NOT_FOUND);
    }

    @Test
    void updateVideo_shouldRejectProcessingVideo() {
        when(videoMapper.selectById(VIDEO_ID)).thenReturn(ownedVideo(VideoProcessingStatus.PROCESSING));

        BusinessException exception = exceptionOf(() -> service.updateVideo(USER_ID, VIDEO_ID,
                new UpdateVideoRequest("标题", "简介", 3L)));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.BAD_REQUEST);
        verify(videoMapper, never()).updateManagedVideo(anyLong(), anyLong(), any(), any(), anyLong());
    }

    @Test
    void updateVideo_shouldRejectBlankTitle() {
        when(videoMapper.selectById(VIDEO_ID)).thenReturn(ownedVideo(VideoProcessingStatus.COMPLETED));

        BusinessException exception = exceptionOf(() -> service.updateVideo(USER_ID, VIDEO_ID,
                new UpdateVideoRequest("   ", "简介", 3L)));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.BAD_REQUEST);
    }

    @Test
    void updateVideo_shouldRejectTooLongDescription() {
        when(videoMapper.selectById(VIDEO_ID)).thenReturn(ownedVideo(VideoProcessingStatus.COMPLETED));

        BusinessException exception = exceptionOf(() -> service.updateVideo(USER_ID, VIDEO_ID,
                new UpdateVideoRequest("标题", "a".repeat(2001), 3L)));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.BAD_REQUEST);
    }

    @Test
    void updateVideo_shouldRejectMissingCategory() {
        when(videoMapper.selectById(VIDEO_ID)).thenReturn(ownedVideo(VideoProcessingStatus.COMPLETED));
        when(categoryMapper.selectById(3L)).thenReturn(null);

        BusinessException exception = exceptionOf(() -> service.updateVideo(USER_ID, VIDEO_ID,
                new UpdateVideoRequest("标题", "简介", 3L)));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.BAD_REQUEST);
    }

    @Test
    void updateVideo_shouldRejectSensitiveContent() {
        when(videoMapper.selectById(VIDEO_ID)).thenReturn(ownedVideo(VideoProcessingStatus.COMPLETED));
        when(categoryMapper.selectById(3L)).thenReturn(new VideoCategory());
        when(sensitiveWordChecker.contains("标题")).thenReturn(true);

        BusinessException exception = exceptionOf(() -> service.updateVideo(USER_ID, VIDEO_ID,
                new UpdateVideoRequest("标题", "简介", 3L)));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.CONTENT_SENSITIVE);
    }

    @Test
    void updateVideo_shouldReturnNotFoundWhenConditionalUpdateFails() {
        when(videoMapper.selectById(VIDEO_ID)).thenReturn(ownedVideo(VideoProcessingStatus.COMPLETED));
        when(categoryMapper.selectById(3L)).thenReturn(new VideoCategory());
        when(sensitiveWordChecker.contains(any())).thenReturn(false);
        when(videoMapper.updateManagedVideo(anyLong(), anyLong(), any(), any(), anyLong())).thenReturn(0);

        BusinessException exception = exceptionOf(() -> service.updateVideo(USER_ID, VIDEO_ID,
                new UpdateVideoRequest("标题", "简介", 3L)));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.NOT_FOUND);
    }

    @Test
    void deleteVideo_shouldSoftDeleteAndCleanOwnedMedia() {
        when(videoMapper.selectById(VIDEO_ID)).thenReturn(ownedVideo(VideoProcessingStatus.COMPLETED));
        when(videoMapper.softDeleteManagedVideo(VIDEO_ID, USER_ID)).thenReturn(1);

        service.deleteVideo(USER_ID, VIDEO_ID);

        verify(videoMapper).softDeleteManagedVideo(VIDEO_ID, USER_ID);
        verify(storageService).delete("videos/uploads/7/upload.mp4");
        verify(storageService).delete("videos/processed/1/a.mp4");
        verify(storageService).delete("covers/generated/1/a.jpg");
    }

    @Test
    void deleteVideo_shouldAllowProcessingVideo() {
        when(videoMapper.selectById(VIDEO_ID)).thenReturn(ownedVideo(VideoProcessingStatus.PROCESSING));
        when(videoMapper.softDeleteManagedVideo(VIDEO_ID, USER_ID)).thenReturn(1);

        service.deleteVideo(USER_ID, VIDEO_ID);

        verify(videoMapper).softDeleteManagedVideo(VIDEO_ID, USER_ID);
    }

    @Test
    void deleteVideo_shouldRejectOtherUsersVideo() {
        Video video = ownedVideo(VideoProcessingStatus.COMPLETED);
        video.setUserId(99L);
        when(videoMapper.selectById(VIDEO_ID)).thenReturn(video);

        BusinessException exception = exceptionOf(() -> service.deleteVideo(USER_ID, VIDEO_ID));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.FORBIDDEN);
        verify(videoMapper, never()).softDeleteManagedVideo(anyLong(), anyLong());
    }

    @Test
    void deleteVideo_shouldRejectMissingVideo() {
        when(videoMapper.selectById(VIDEO_ID)).thenReturn(null);

        BusinessException exception = exceptionOf(() -> service.deleteVideo(USER_ID, VIDEO_ID));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.NOT_FOUND);
    }

    @Test
    void deleteVideo_shouldNotFailWhenMediaCleanupFails() {
        when(videoMapper.selectById(VIDEO_ID)).thenReturn(ownedVideo(VideoProcessingStatus.COMPLETED));
        when(videoMapper.softDeleteManagedVideo(VIDEO_ID, USER_ID)).thenReturn(1);
        doThrow(new RuntimeException("minio down")).when(storageService).delete(any(String.class));

        assertThatCode(() -> service.deleteVideo(USER_ID, VIDEO_ID)).doesNotThrowAnyException();
        verify(videoMapper).softDeleteManagedVideo(VIDEO_ID, USER_ID);
    }

    private Video ownedVideo(VideoProcessingStatus status) {
        Video video = new Video();
        video.setId(VIDEO_ID);
        video.setUserId(USER_ID);
        video.setSourceObjectKey("videos/uploads/7/upload.mp4");
        video.setVideoUrl("http://localhost:9000/bilibili-media/videos/processed/1/a.mp4");
        video.setCoverUrl("http://localhost:9000/bilibili-media/covers/generated/1/a.jpg");
        video.setProcessingStatus(status.name());
        return video;
    }

    private VideoManagementRow row() {
        VideoManagementRow row = new VideoManagementRow();
        row.setId(VIDEO_ID);
        row.setTitle("测试视频");
        row.setDescription("简介");
        row.setCoverUrl("https://example.com/cover.jpg");
        row.setDurationSec(120);
        row.setPlayCount(100L);
        row.setLikeCount(3L);
        row.setCategoryId(3L);
        row.setProcessingStatus("FAILED");
        row.setProcessingError("转码失败");
        row.setCreatedAt(LocalDateTime.of(2026, 11, 29, 10, 0));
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
