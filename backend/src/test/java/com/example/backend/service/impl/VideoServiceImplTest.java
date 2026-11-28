package com.example.backend.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.backend.common.BusinessException;
import com.example.backend.common.ErrorCode;
import com.example.backend.entity.Video;
import com.example.backend.mapper.VideoMapper;
import com.example.backend.vo.PageResult;
import com.example.backend.vo.VideoDetailVO;
import com.example.backend.vo.VideoListItemVO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentMatchers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class VideoServiceImplTest {

    @Mock
    private VideoMapper videoMapper;

    @InjectMocks
    private VideoServiceImpl videoService;

    @Test
    void pageVideos_shouldMapRecordsAndComputeHasMore() {
        Page<Video> mockPage = new Page<>(1, 12, 20);
        mockPage.setRecords(List.of(sampleVideo(1L)));
        when(videoMapper.selectPage(ArgumentMatchers.<Page<Video>>any(),
                ArgumentMatchers.<LambdaQueryWrapper<Video>>any())).thenReturn(mockPage);

        PageResult<VideoListItemVO> result = videoService.pageVideos(1, 12);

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
        when(videoMapper.selectPage(ArgumentMatchers.<Page<Video>>any(),
                ArgumentMatchers.<LambdaQueryWrapper<Video>>any())).thenReturn(mockPage);

        PageResult<VideoListItemVO> result = videoService.pageVideos(2, 12);

        assertThat(result.list()).isEmpty();
        assertThat(result.hasMore()).isFalse();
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

    private Video sampleVideo(long id) {
        Video video = new Video();
        video.setId(id);
        video.setTitle("测试视频");
        video.setCoverUrl("https://example.com/cover/1.jpg");
        video.setVideoUrl("https://example.com/video/1.mp4");
        video.setDurationSec(183);
        video.setPlayCount(12345L);
        video.setUpName("测试 UP 主");
        video.setDescription("测试简介");
        video.setCreatedAt(LocalDateTime.of(2026, 11, 20, 21, 30));
        video.setIsDeleted(0);
        return video;
    }
}
