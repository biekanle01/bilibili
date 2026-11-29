package com.example.backend.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.backend.common.BusinessException;
import com.example.backend.common.ErrorCode;
import com.example.backend.entity.User;
import com.example.backend.entity.Video;
import com.example.backend.mapper.UserMapper;
import com.example.backend.mapper.VideoMapper;
import com.example.backend.service.UserBlockService;
import com.example.backend.service.UserFollowService;
import com.example.backend.service.UserMuteService;
import com.example.backend.vo.PageResult;
import com.example.backend.vo.SpaceProfileVO;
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
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UserSpaceServiceImplTest {

    private UserMapper userMapper;
    private VideoMapper videoMapper;
    private UserFollowService followService;
    private UserBlockService blockService;
    private UserMuteService muteService;
    private UserSpaceServiceImpl spaceService;

    @BeforeEach
    void setUp() {
        userMapper = mock(UserMapper.class);
        videoMapper = mock(VideoMapper.class);
        followService = mock(UserFollowService.class);
        blockService = mock(UserBlockService.class);
        muteService = mock(UserMuteService.class);
        spaceService = new UserSpaceServiceImpl(userMapper, videoMapper, followService,
                blockService, muteService);
    }

    @Test
    void getSpaceProfile_shouldReturnAnonymousDefaults() {
        when(userMapper.selectById(2L)).thenReturn(user(2L));
        when(videoMapper.countPublishedByUserId(2L)).thenReturn(4L);
        when(followService.countFollowing(2L)).thenReturn(5L);
        when(followService.countFollowers(2L)).thenReturn(8L);

        SpaceProfileVO result = spaceService.getSpaceProfile(2L, null);

        assertThat(result.id()).isEqualTo("2");
        assertThat(result.nickname()).isEqualTo("UP 主");
        assertThat(result.bio()).isEqualTo("简介");
        assertThat(result.videoCount()).isEqualTo(4);
        assertThat(result.followingCount()).isEqualTo(5);
        assertThat(result.followerCount()).isEqualTo(8);
        assertThat(result.followed()).isFalse();
        assertThat(result.self()).isFalse();
        verify(followService, never()).isFollowing(anyLong(), anyLong());
    }

    @Test
    void getSpaceProfile_shouldIncludeViewerFollowState() {
        when(userMapper.selectById(2L)).thenReturn(user(2L));
        when(followService.isFollowing(1L, 2L)).thenReturn(true);

        SpaceProfileVO result = spaceService.getSpaceProfile(2L, 1L);

        assertThat(result.followed()).isTrue();
        assertThat(result.self()).isFalse();
    }

    @Test
    void getSpaceProfile_shouldMarkSelfAndNeverFollowed() {
        when(userMapper.selectById(1L)).thenReturn(user(1L));

        SpaceProfileVO result = spaceService.getSpaceProfile(1L, 1L);

        assertThat(result.self()).isTrue();
        assertThat(result.followed()).isFalse();
        verify(followService, never()).isFollowing(anyLong(), anyLong());
    }

    @Test
    void getSpaceProfile_shouldRejectMissingUser() {
        when(userMapper.selectById(9L)).thenReturn(null);

        BusinessException exception = exceptionOf(() -> spaceService.getSpaceProfile(9L, null));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.NOT_FOUND);
    }

    @Test
    void pageUserVideos_shouldMapPublishedVideos() {
        Page<Video> mockPage = new Page<>(2, 10, 15);
        mockPage.setRecords(List.of(video(3L, "视频三")));
        when(userMapper.selectById(2L)).thenReturn(user(2L));
        when(videoMapper.selectPublishedByUserId(any(), eq(2L))).thenReturn(mockPage);

        PageResult<VideoListItemVO> result = spaceService.pageUserVideos(2L, 2, 10, null);

        assertThat(result.list()).hasSize(1);
        assertThat(result.list().get(0).id()).isEqualTo("3");
        assertThat(result.list().get(0).title()).isEqualTo("视频三");
        assertThat(result.page()).isEqualTo(2);
        assertThat(result.total()).isEqualTo(15);
        assertThat(result.hasMore()).isFalse();
    }

    @Test
    void pageUserVideos_shouldRejectMissingUser() {
        when(userMapper.selectById(9L)).thenReturn(null);

        BusinessException exception = exceptionOf(() -> spaceService.pageUserVideos(9L, 1, 10, null));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.NOT_FOUND);
        verify(videoMapper, never()).selectPublishedByUserId(any(), anyLong());
    }

    @Test
    void pageUserVideos_shouldReturnEmptyWhenViewerMutedOwner() {
        when(userMapper.selectById(2L)).thenReturn(user(2L));
        when(muteService.isMuted(1L, 2L)).thenReturn(true);

        PageResult<VideoListItemVO> result = spaceService.pageUserVideos(2L, 1, 10, 1L);

        assertThat(result.list()).isEmpty();
        assertThat(result.total()).isZero();
        verify(videoMapper, never()).selectPublishedByUserId(any(), anyLong());
    }

    @Test
    void getSpaceProfile_shouldExposeBlockAndMuteFlags() {
        when(userMapper.selectById(2L)).thenReturn(user(2L));
        when(blockService.hasBlocked(1L, 2L)).thenReturn(true);
        when(muteService.isMuted(1L, 2L)).thenReturn(true);

        SpaceProfileVO result = spaceService.getSpaceProfile(2L, 1L);

        assertThat(result.blocked()).isTrue();
        assertThat(result.muted()).isTrue();
    }

    private User user(long id) {
        User user = new User();
        user.setId(id);
        user.setNickname("UP 主");
        user.setBio("简介");
        user.setAvatarUrl("https://example.com/avatar/" + id + ".jpg");
        user.setCreatedAt(LocalDateTime.of(2026, 11, 29, 10, 0));
        return user;
    }

    private Video video(long id, String title) {
        Video video = new Video();
        video.setId(id);
        video.setTitle(title);
        video.setCoverUrl("https://example.com/cover/" + id + ".jpg");
        video.setDurationSec(120);
        video.setPlayCount(100L);
        video.setUpName("UP 主");
        video.setCreatedAt(LocalDateTime.of(2026, 11, 29, 10, 0));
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
