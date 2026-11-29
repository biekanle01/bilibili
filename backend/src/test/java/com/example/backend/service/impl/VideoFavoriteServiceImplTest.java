package com.example.backend.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.backend.common.BusinessException;
import com.example.backend.common.ErrorCode;
import com.example.backend.common.VideoProcessingStatus;
import com.example.backend.entity.Video;
import com.example.backend.mapper.VideoFavoriteMapper;
import com.example.backend.mapper.VideoMapper;
import com.example.backend.service.UserFavoriteFolderService;
import com.example.backend.vo.FavoriteStatusVO;
import com.example.backend.vo.PageResult;
import com.example.backend.vo.VideoListItemVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class VideoFavoriteServiceImplTest {

    private VideoFavoriteMapper favoriteMapper;
    private VideoMapper videoMapper;
    private UserFavoriteFolderService folderService;
    private VideoFavoriteServiceImpl favoriteService;

    @BeforeEach
    void setUp() {
        favoriteMapper = mock(VideoFavoriteMapper.class);
        videoMapper = mock(VideoMapper.class);
        folderService = mock(UserFavoriteFolderService.class);
        favoriteService = new VideoFavoriteServiceImpl(favoriteMapper, videoMapper, folderService);
    }

    @Test
    void getStatus_shouldReturnFalseForAnonymous() {
        when(videoMapper.selectById(1L)).thenReturn(visibleVideo());
        when(favoriteMapper.countByVideoId(1L)).thenReturn(12L);

        FavoriteStatusVO result = favoriteService.getStatus(1L, null);

        assertThat(result.favorited()).isFalse();
        assertThat(result.favoriteCount()).isEqualTo(12L);
        assertThat(result.folderId()).isNull();
        verify(favoriteMapper, never()).selectActiveFolderId(anyLong(), anyLong());
    }

    @Test
    void getStatus_shouldReturnFavoritedFolderForUser() {
        when(videoMapper.selectById(1L)).thenReturn(visibleVideo());
        when(favoriteMapper.selectActiveFolderId(7L, 1L)).thenReturn(5L);
        when(favoriteMapper.countByVideoId(1L)).thenReturn(12L);

        FavoriteStatusVO result = favoriteService.getStatus(1L, 7L);

        assertThat(result.favorited()).isTrue();
        assertThat(result.favoriteCount()).isEqualTo(12L);
        assertThat(result.folderId()).isEqualTo("5");
    }

    @Test
    void getStatus_shouldRejectMissingVideo() {
        when(videoMapper.selectById(9L)).thenReturn(null);

        BusinessException exception = exceptionOf(() -> favoriteService.getStatus(9L, 7L));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.NOT_FOUND);
        verify(favoriteMapper, never()).countByVideoId(9L);
    }

    @Test
    void favorite_shouldUseDefaultFolderWhenNotSpecified() {
        when(videoMapper.selectById(1L)).thenReturn(visibleVideo());
        when(favoriteMapper.selectActiveFolderId(7L, 1L)).thenReturn(null);
        when(folderService.getDefaultFolderId(7L)).thenReturn(5L);
        when(favoriteMapper.countByVideoId(1L)).thenReturn(13L);

        FavoriteStatusVO result = favoriteService.favorite(1L, 7L, null);

        verify(favoriteMapper).upsertFavorite(7L, 1L, 5L);
        assertThat(result.favorited()).isTrue();
        assertThat(result.favoriteCount()).isEqualTo(13L);
        assertThat(result.folderId()).isEqualTo("5");
    }

    @Test
    void favorite_shouldUseSpecifiedFolder() {
        when(videoMapper.selectById(1L)).thenReturn(visibleVideo());
        when(favoriteMapper.selectActiveFolderId(7L, 1L)).thenReturn(null);
        when(folderService.requireOwnedFolderId(7L, 9L)).thenReturn(9L);
        when(favoriteMapper.countByVideoId(1L)).thenReturn(13L);

        FavoriteStatusVO result = favoriteService.favorite(1L, 7L, 9L);

        verify(favoriteMapper).upsertFavorite(7L, 1L, 9L);
        assertThat(result.folderId()).isEqualTo("9");
    }

    @Test
    void favorite_withoutFolder_shouldKeepExistingFolder() {
        when(videoMapper.selectById(1L)).thenReturn(visibleVideo());
        when(favoriteMapper.selectActiveFolderId(7L, 1L)).thenReturn(9L);
        when(favoriteMapper.countByVideoId(1L)).thenReturn(13L);

        FavoriteStatusVO result = favoriteService.favorite(1L, 7L, null);

        verify(favoriteMapper, never()).upsertFavorite(anyLong(), anyLong(), anyLong());
        verify(folderService, never()).getDefaultFolderId(anyLong());
        assertThat(result.folderId()).isEqualTo("9");
    }

    @Test
    void favorite_shouldBeIdempotentOnRepeatedCalls() {
        when(videoMapper.selectById(1L)).thenReturn(visibleVideo());
        when(favoriteMapper.selectActiveFolderId(7L, 1L)).thenReturn(null);
        when(folderService.getDefaultFolderId(7L)).thenReturn(5L);
        when(favoriteMapper.countByVideoId(1L)).thenReturn(13L);

        favoriteService.favorite(1L, 7L, null);
        favoriteService.favorite(1L, 7L, null);

        verify(favoriteMapper, times(2)).upsertFavorite(7L, 1L, 5L);
    }

    @Test
    void favorite_shouldNotUpdateWhenAlreadyInTargetFolder() {
        when(videoMapper.selectById(1L)).thenReturn(visibleVideo());
        when(favoriteMapper.selectActiveFolderId(7L, 1L)).thenReturn(9L);
        when(folderService.requireOwnedFolderId(7L, 9L)).thenReturn(9L);
        when(favoriteMapper.countByVideoId(1L)).thenReturn(13L);

        favoriteService.favorite(1L, 7L, 9L);

        verify(favoriteMapper, never()).upsertFavorite(anyLong(), anyLong(), anyLong());
    }

    @Test
    void favorite_shouldRejectMissingVideo() {
        when(videoMapper.selectById(9L)).thenReturn(null);

        BusinessException exception = exceptionOf(() -> favoriteService.favorite(9L, 7L, null));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.NOT_FOUND);
        verify(favoriteMapper, never()).upsertFavorite(anyLong(), anyLong(), anyLong());
    }

    @Test
    void moveFavorite_shouldChangeFolderWithoutChangingCount() {
        when(videoMapper.selectById(1L)).thenReturn(visibleVideo());
        when(favoriteMapper.selectActiveFolderId(7L, 1L)).thenReturn(5L);
        when(folderService.requireOwnedFolderId(7L, 9L)).thenReturn(9L);
        when(favoriteMapper.countByVideoId(1L)).thenReturn(13L);

        FavoriteStatusVO result = favoriteService.moveFavorite(1L, 7L, 9L);

        verify(favoriteMapper).updateFavoriteFolder(7L, 1L, 9L);
        assertThat(result.favoriteCount()).isEqualTo(13L);
        assertThat(result.folderId()).isEqualTo("9");
    }

    @Test
    void moveFavorite_toSameFolder_shouldBeNoop() {
        when(videoMapper.selectById(1L)).thenReturn(visibleVideo());
        when(favoriteMapper.selectActiveFolderId(7L, 1L)).thenReturn(9L);
        when(folderService.requireOwnedFolderId(7L, 9L)).thenReturn(9L);
        when(favoriteMapper.countByVideoId(1L)).thenReturn(13L);

        favoriteService.moveFavorite(1L, 7L, 9L);

        verify(favoriteMapper, never()).updateFavoriteFolder(anyLong(), anyLong(), anyLong());
    }

    @Test
    void moveFavorite_shouldRejectWhenNotFavorited() {
        when(videoMapper.selectById(1L)).thenReturn(visibleVideo());
        when(favoriteMapper.selectActiveFolderId(7L, 1L)).thenReturn(null);

        BusinessException exception = exceptionOf(() -> favoriteService.moveFavorite(1L, 7L, 9L));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.NOT_FOUND);
        verify(favoriteMapper, never()).updateFavoriteFolder(anyLong(), anyLong(), anyLong());
    }

    @Test
    void moveFavorite_shouldRejectOtherUsersFolder() {
        when(videoMapper.selectById(1L)).thenReturn(visibleVideo());
        when(favoriteMapper.selectActiveFolderId(7L, 1L)).thenReturn(5L);
        when(folderService.requireOwnedFolderId(7L, 9L))
                .thenThrow(new BusinessException(ErrorCode.NOT_FOUND, "收藏夹不存在"));

        BusinessException exception = exceptionOf(() -> favoriteService.moveFavorite(1L, 7L, 9L));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.NOT_FOUND);
        verify(favoriteMapper, never()).updateFavoriteFolder(anyLong(), anyLong(), anyLong());
    }

    @Test
    void unfavorite_shouldSoftDeleteAndReturnLatestCount() {
        when(videoMapper.selectById(1L)).thenReturn(visibleVideo());
        when(favoriteMapper.countByVideoId(1L)).thenReturn(12L);

        FavoriteStatusVO result = favoriteService.unfavorite(1L, 7L);

        verify(favoriteMapper).softDeleteFavorite(7L, 1L);
        assertThat(result.favorited()).isFalse();
        assertThat(result.favoriteCount()).isEqualTo(12L);
        assertThat(result.folderId()).isNull();
    }

    @Test
    void unfavorite_shouldBeIdempotentOnRepeatedCalls() {
        when(videoMapper.selectById(1L)).thenReturn(visibleVideo());
        when(favoriteMapper.countByVideoId(1L)).thenReturn(12L);

        favoriteService.unfavorite(1L, 7L);
        favoriteService.unfavorite(1L, 7L);

        verify(favoriteMapper, times(2)).softDeleteFavorite(7L, 1L);
    }

    @Test
    void unfavorite_shouldRejectMissingVideo() {
        when(videoMapper.selectById(9L)).thenReturn(null);

        BusinessException exception = exceptionOf(() -> favoriteService.unfavorite(9L, 7L));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.NOT_FOUND);
        verify(favoriteMapper, never()).softDeleteFavorite(7L, 9L);
    }

    @Test
    void pageFavorites_shouldQueryDefaultFolder() {
        Page<Video> mockPage = new Page<>(2, 12, 25);
        mockPage.setRecords(List.of(video(3L, "视频三"), video(2L, "视频二")));
        when(folderService.getDefaultFolderId(7L)).thenReturn(5L);
        when(favoriteMapper.selectFavoriteVideos(any(), eq(7L), eq(5L))).thenReturn(mockPage);

        PageResult<VideoListItemVO> result = favoriteService.pageFavorites(7L, 2, 12);

        assertThat(result.list()).hasSize(2);
        assertThat(result.list().get(0).id()).isEqualTo("3");
        assertThat(result.list().get(0).title()).isEqualTo("视频三");
        assertThat(result.page()).isEqualTo(2);
        assertThat(result.size()).isEqualTo(12);
        assertThat(result.total()).isEqualTo(25);
        assertThat(result.hasMore()).isTrue();
    }

    @Test
    void pageFavorites_shouldReturnEmptyPage() {
        Page<Video> mockPage = new Page<>(1, 12, 0);
        mockPage.setRecords(List.of());
        when(folderService.getDefaultFolderId(7L)).thenReturn(5L);
        when(favoriteMapper.selectFavoriteVideos(any(), eq(7L), eq(5L))).thenReturn(mockPage);

        PageResult<VideoListItemVO> result = favoriteService.pageFavorites(7L, 1, 12);

        assertThat(result.list()).isEmpty();
        assertThat(result.total()).isZero();
        assertThat(result.hasMore()).isFalse();
    }

    private Video visibleVideo() {
        Video video = new Video();
        video.setProcessingStatus(VideoProcessingStatus.COMPLETED.name());
        return video;
    }

    private Video video(long id, String title) {
        Video video = new Video();
        video.setProcessingStatus(VideoProcessingStatus.COMPLETED.name());
        video.setId(id);
        video.setTitle(title);
        video.setCoverUrl("https://example.com/cover/" + id + ".jpg");
        video.setVideoUrl("https://example.com/video/" + id + ".mp4");
        video.setDurationSec(120);
        video.setPlayCount(100L);
        video.setUpName("UP 主");
        video.setCreatedAt(LocalDateTime.of(2026, 11, 29, 10, 0));
        video.setIsDeleted(0);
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
