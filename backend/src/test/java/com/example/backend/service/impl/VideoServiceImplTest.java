package com.example.backend.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.backend.common.BusinessException;
import com.example.backend.common.ErrorCode;
import com.example.backend.common.VideoProcessingStatus;
import com.example.backend.dto.VideoPageQuery;
import com.example.backend.entity.Video;
import com.example.backend.entity.VideoCategory;
import com.example.backend.mapper.VideoCategoryMapper;
import com.example.backend.mapper.VideoMapper;
import com.example.backend.service.VideoQualityService;
import com.example.backend.vo.PageResult;
import com.example.backend.vo.VideoDetailVO;
import com.example.backend.vo.VideoListItemVO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class VideoServiceImplTest {

    @Mock
    private VideoMapper videoMapper;

    @Mock
    private VideoCategoryMapper categoryMapper;

    @Mock
    private VideoQualityService videoQualityService;

    @InjectMocks
    private VideoServiceImpl videoService;

    @Test
    void pageVideos_shouldMapRecordsAndComputeHasMore() {
        Page<Video> mockPage = new Page<>(1, 12, 20);
        mockPage.setRecords(List.of(sampleVideo(1L)));
        when(videoMapper.searchVideos(any(), any(), any(), any(), any())).thenReturn(mockPage);

        PageResult<VideoListItemVO> result = videoService.pageVideos(query(1, 12), null);

        assertThat(result.list()).hasSize(1);
        assertThat(result.list().get(0).id()).isEqualTo("1");
        assertThat(result.list().get(0).title()).isEqualTo("测试视频");
        assertThat(result.page()).isEqualTo(1);
        assertThat(result.size()).isEqualTo(12);
        assertThat(result.total()).isEqualTo(20);
        assertThat(result.hasMore()).isTrue();
    }

    @Test
    void pageVideos_shouldReportNoMoreOnLastPage() {
        Page<Video> mockPage = new Page<>(2, 12, 24);
        mockPage.setRecords(List.of());
        when(videoMapper.searchVideos(any(), any(), any(), any(), any())).thenReturn(mockPage);

        PageResult<VideoListItemVO> result = videoService.pageVideos(query(2, 12), null);

        assertThat(result.list()).isEmpty();
        assertThat(result.hasMore()).isFalse();
    }

    @Test
    void pageVideos_shouldTrimKeywordAndUseDefaultSort() {
        Page<Video> mockPage = new Page<>(1, 12, 0);
        mockPage.setRecords(List.of());
        when(videoMapper.searchVideos(any(), any(), any(), any(), any())).thenReturn(mockPage);

        VideoPageQuery request = query(1, 12);
        request.setKeyword("  Java  ");
        videoService.pageVideos(request, null);

        ArgumentCaptor<String> keyword = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> sort = ArgumentCaptor.forClass(String.class);
        verify(videoMapper).searchVideos(any(), keyword.capture(), any(), sort.capture(), any());
        assertThat(keyword.getValue()).isEqualTo("Java");
        assertThat(sort.getValue()).isEqualTo("recommend");
    }

    @Test
    void pageVideos_shouldTreatBlankKeywordAsNoSearch() {
        Page<Video> mockPage = new Page<>(1, 12, 0);
        mockPage.setRecords(List.of());
        when(videoMapper.searchVideos(any(), any(), any(), any(), any())).thenReturn(mockPage);

        VideoPageQuery request = query(1, 12);
        request.setKeyword("   ");
        videoService.pageVideos(request, null);

        ArgumentCaptor<String> keyword = ArgumentCaptor.forClass(String.class);
        verify(videoMapper).searchVideos(any(), keyword.capture(), any(), any(), any());
        assertThat(keyword.getValue()).isNull();
    }

    @Test
    void pageVideos_shouldEscapeLikeWildcards() {
        Page<Video> mockPage = new Page<>(1, 12, 0);
        mockPage.setRecords(List.of());
        when(videoMapper.searchVideos(any(), any(), any(), any(), any())).thenReturn(mockPage);

        VideoPageQuery request = query(1, 12);
        request.setKeyword("100%_off/");
        videoService.pageVideos(request, null);

        ArgumentCaptor<String> keyword = ArgumentCaptor.forClass(String.class);
        verify(videoMapper).searchVideos(any(), keyword.capture(), any(), any(), any());
        assertThat(keyword.getValue()).isEqualTo("100/%/_off//");
    }

    @Test
    void pageVideos_shouldRejectMissingCategory() {
        when(categoryMapper.selectById(99L)).thenReturn(null);

        VideoPageQuery request = query(1, 12);
        request.setCategoryId(99L);

        BusinessException exception = catchThrowableOfType(
                () -> videoService.pageVideos(request, null), BusinessException.class);

        assertThat(exception).isNotNull();
        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.BAD_REQUEST);
        verify(videoMapper, never()).searchVideos(any(), any(), any(), any(), any());
    }

    @Test
    void pageVideos_shouldPassCategoryWhenExists() {
        when(categoryMapper.selectById(3L)).thenReturn(new VideoCategory());
        Page<Video> mockPage = new Page<>(1, 12, 0);
        mockPage.setRecords(List.of());
        when(videoMapper.searchVideos(any(), any(), any(), any(), any())).thenReturn(mockPage);

        VideoPageQuery request = query(1, 12);
        request.setCategoryId(3L);
        videoService.pageVideos(request, null);

        ArgumentCaptor<Long> categoryId = ArgumentCaptor.forClass(Long.class);
        verify(videoMapper).searchVideos(any(), any(), categoryId.capture(), any(), any());
        assertThat(categoryId.getValue()).isEqualTo(3L);
    }

    @Test
    void pageVideos_shouldRejectUnsupportedSort() {
        VideoPageQuery request = query(1, 12);
        request.setSort("hot");

        BusinessException exception = catchThrowableOfType(
                () -> videoService.pageVideos(request, null), BusinessException.class);

        assertThat(exception).isNotNull();
        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.BAD_REQUEST);
        verify(videoMapper, never()).searchVideos(any(), any(), any(), any(), any());
    }

    @Test
    void getVideoDetail_shouldThrowNotFoundWhenNotCompleted() {
        Video video = sampleVideo(1L);
        video.setProcessingStatus(VideoProcessingStatus.PENDING.name());
        when(videoMapper.selectById(1L)).thenReturn(video);

        BusinessException exception = catchThrowableOfType(
                () -> videoService.getVideoDetail(1L), BusinessException.class);

        assertThat(exception).isNotNull();
        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.NOT_FOUND);
    }

    @Test
    void getProcessingStatus_shouldReturnStatusAndError() {
        Video video = sampleVideo(1L);
        video.setProcessingStatus(VideoProcessingStatus.FAILED.name());
        video.setProcessingError("转码失败");
        when(videoMapper.selectById(1L)).thenReturn(video);

        var status = videoService.getProcessingStatus(1L);

        assertThat(status.status()).isEqualTo("FAILED");
        assertThat(status.error()).isEqualTo("转码失败");
    }

    @Test
    void getVideoDetail_shouldReturnMappedDetail() {
        when(videoMapper.selectById(1L)).thenReturn(sampleVideo(1L));

        VideoDetailVO detail = videoService.getVideoDetail(1L);

        assertThat(detail.id()).isEqualTo("1");
        assertThat(detail.videoUrl()).isEqualTo("https://example.com/video/1.mp4");
        assertThat(detail.description()).isEqualTo("测试简介");
        assertThat(detail.createdAt()).isEqualTo(LocalDateTime.of(2026, 11, 20, 21, 30));
    }

    @Test
    void getVideoDetail_shouldThrowNotFoundWhenMissing() {
        when(videoMapper.selectById(999L)).thenReturn(null);

        BusinessException exception = catchThrowableOfType(
                () -> videoService.getVideoDetail(999L), BusinessException.class);

        assertThat(exception).isNotNull();
        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.NOT_FOUND);
        assertThat(exception.getMessage()).isEqualTo("视频不存在或已删除");
    }

    @Test
    void incrementPlayCount_shouldReturnLatestCount() {
        Video updated = sampleVideo(1L);
        updated.setPlayCount(12346L);
        when(videoMapper.incrementPlayCount(1L)).thenReturn(1);
        when(videoMapper.selectById(1L)).thenReturn(updated);

        long playCount = videoService.incrementPlayCount(1L);

        assertThat(playCount).isEqualTo(12346L);
        verify(videoMapper).incrementPlayCount(1L);
    }

    @Test
    void incrementPlayCount_shouldThrowNotFoundWhenNoRowAffected() {
        when(videoMapper.incrementPlayCount(404L)).thenReturn(0);

        BusinessException exception = catchThrowableOfType(
                () -> videoService.incrementPlayCount(404L), BusinessException.class);

        assertThat(exception).isNotNull();
        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.NOT_FOUND);
    }

    @Test
    void getVideoDetail_shouldHideAdminTakedownVideo() {
        Video video = sampleVideo(1L);
        video.setVisibilityStatus("HIDDEN");
        when(videoMapper.selectById(1L)).thenReturn(video);

        BusinessException exception = catchThrowableOfType(
                () -> videoService.getVideoDetail(1L), BusinessException.class);

        assertThat(exception).isNotNull();
        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.NOT_FOUND);
    }

    @Test
    void getVideoDetail_shouldHideReviewRejectedVideo() {
        Video video = sampleVideo(1L);
        video.setReviewStatus("REJECTED");
        when(videoMapper.selectById(1L)).thenReturn(video);

        BusinessException exception = catchThrowableOfType(
                () -> videoService.getVideoDetail(1L), BusinessException.class);

        assertThat(exception).isNotNull();
        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.NOT_FOUND);
    }

    @Test
    void getProcessingStatus_shouldHideAdminTakedownVideo() {
        Video video = sampleVideo(1L);
        video.setVisibilityStatus("HIDDEN");
        when(videoMapper.selectById(1L)).thenReturn(video);

        BusinessException exception = catchThrowableOfType(
                () -> videoService.getProcessingStatus(1L), BusinessException.class);

        assertThat(exception).isNotNull();
        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.NOT_FOUND);
    }

    @Test
    void listVideoQualities_shouldHideAdminTakedownVideo() {
        Video video = sampleVideo(1L);
        video.setVisibilityStatus("HIDDEN");
        when(videoMapper.selectById(1L)).thenReturn(video);

        BusinessException exception = catchThrowableOfType(
                () -> videoService.listVideoQualities(1L), BusinessException.class);

        assertThat(exception).isNotNull();
        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.NOT_FOUND);
        verify(videoQualityService, never()).listAvailable(1L);
    }

    private VideoPageQuery query(int page, int size) {
        VideoPageQuery query = new VideoPageQuery();
        query.setPage(page);
        query.setSize(size);
        return query;
    }

    private Video sampleVideo(long id) {
        Video video = new Video();
        video.setProcessingStatus(VideoProcessingStatus.COMPLETED.name());
        video.setId(id);
        video.setTitle("测试视频");
        video.setCoverUrl("https://example.com/cover/1.jpg");
        video.setVideoUrl("https://example.com/video/1.mp4");
        video.setDurationSec(183);
        video.setPlayCount(12345L);
        video.setUpName("测试 UP 主");
        video.setCategoryId(1L);
        video.setDescription("测试简介");
        video.setCreatedAt(LocalDateTime.of(2026, 11, 20, 21, 30));
        video.setIsDeleted(0);
        return video;
    }
}
