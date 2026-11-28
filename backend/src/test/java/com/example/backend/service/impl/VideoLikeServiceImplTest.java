package com.example.backend.service.impl;

import com.example.backend.common.BusinessException;
import com.example.backend.common.ErrorCode;
import com.example.backend.common.VideoProcessingStatus;
import com.example.backend.entity.Video;
import com.example.backend.mapper.VideoLikeMapper;
import com.example.backend.mapper.VideoMapper;
import com.example.backend.vo.LikeStatusVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class VideoLikeServiceImplTest {

    private VideoLikeMapper likeMapper;
    private VideoMapper videoMapper;
    private VideoLikeServiceImpl likeService;

    @BeforeEach
    void setUp() {
        likeMapper = mock(VideoLikeMapper.class);
        videoMapper = mock(VideoMapper.class);
        likeService = new VideoLikeServiceImpl(likeMapper, videoMapper);
    }

    @Test
    void getStatus_shouldReturnFalseForAnonymous() {
        when(videoMapper.selectById(1L)).thenReturn(visibleVideo());
        when(likeMapper.countByVideoId(1L)).thenReturn(12L);

        LikeStatusVO result = likeService.getStatus(1L, null);

        assertThat(result.liked()).isFalse();
        assertThat(result.likeCount()).isEqualTo(12L);
        verify(likeMapper, never()).countActive(1L, 0L);
    }

    @Test
    void getStatus_shouldReturnLikedForUserWhoLiked() {
        when(videoMapper.selectById(1L)).thenReturn(visibleVideo());
        when(likeMapper.countActive(1L, 7L)).thenReturn(1L);
        when(likeMapper.countByVideoId(1L)).thenReturn(12L);

        LikeStatusVO result = likeService.getStatus(1L, 7L);

        assertThat(result.liked()).isTrue();
        assertThat(result.likeCount()).isEqualTo(12L);
    }

    @Test
    void getStatus_shouldRejectMissingVideo() {
        when(videoMapper.selectById(9L)).thenReturn(null);

        BusinessException exception = exceptionOf(() -> likeService.getStatus(9L, 7L));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.NOT_FOUND);
        verify(likeMapper, never()).countByVideoId(9L);
    }

    @Test
    void like_shouldUpsertAndReturnLatestCount() {
        when(videoMapper.selectById(1L)).thenReturn(visibleVideo());
        when(likeMapper.countByVideoId(1L)).thenReturn(13L);

        LikeStatusVO result = likeService.like(1L, 7L);

        verify(likeMapper).upsertLike(1L, 7L);
        assertThat(result.liked()).isTrue();
        assertThat(result.likeCount()).isEqualTo(13L);
    }

    @Test
    void like_shouldRejectMissingVideo() {
        when(videoMapper.selectById(9L)).thenReturn(null);

        BusinessException exception = exceptionOf(() -> likeService.like(9L, 7L));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.NOT_FOUND);
        verify(likeMapper, never()).upsertLike(9L, 7L);
    }

    @Test
    void unlike_shouldBeIdempotentAndReturnLatestCount() {
        when(videoMapper.selectById(1L)).thenReturn(visibleVideo());
        when(likeMapper.countByVideoId(1L)).thenReturn(12L);

        LikeStatusVO result = likeService.unlike(1L, 7L);

        verify(likeMapper).softDeleteLike(1L, 7L);
        assertThat(result.liked()).isFalse();
        assertThat(result.likeCount()).isEqualTo(12L);
    }

    private Video visibleVideo() {
        Video video = new Video();
        video.setProcessingStatus(VideoProcessingStatus.COMPLETED.name());
        return video;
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
