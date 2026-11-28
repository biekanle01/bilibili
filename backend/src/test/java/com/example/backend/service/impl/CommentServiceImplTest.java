package com.example.backend.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.backend.common.BusinessException;
import com.example.backend.common.ErrorCode;
import com.example.backend.common.VideoProcessingStatus;
import com.example.backend.dto.CreateCommentRequest;
import com.example.backend.entity.User;
import com.example.backend.entity.Video;
import com.example.backend.entity.VideoComment;
import com.example.backend.mapper.UserMapper;
import com.example.backend.mapper.VideoCommentMapper;
import com.example.backend.mapper.VideoMapper;
import com.example.backend.vo.CommentVO;
import com.example.backend.vo.PageResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CommentServiceImplTest {

    private VideoCommentMapper commentMapper;
    private VideoMapper videoMapper;
    private UserMapper userMapper;
    private CommentServiceImpl commentService;

    @BeforeEach
    void setUp() {
        commentMapper = mock(VideoCommentMapper.class);
        videoMapper = mock(VideoMapper.class);
        userMapper = mock(UserMapper.class);
        commentService = new CommentServiceImpl(commentMapper, videoMapper, userMapper);
    }

    @Test
    void pageComments_shouldReturnListWithAuthorNickname() {
        when(videoMapper.selectById(1L)).thenReturn(visibleVideo());
        Page<VideoComment> mockPage = new Page<>(1, 10, 12);
        mockPage.setRecords(List.of(comment(1L, 1L, 1L, "第一条"), comment(2L, 1L, 2L, "第二条")));
        when(commentMapper.selectPage(any(), any())).thenReturn(mockPage);
        when(userMapper.selectBatchIds(any())).thenReturn(List.of(
                user(1L, "爱丽丝"), user(2L, "鲍勃")));

        PageResult<CommentVO> result = commentService.pageComments(1L, 1, 10);

        assertThat(result.list()).hasSize(2);
        assertThat(result.list().get(0).nickname()).isEqualTo("爱丽丝");
        assertThat(result.list().get(1).nickname()).isEqualTo("鲍勃");
        assertThat(result.total()).isEqualTo(12);
        assertThat(result.hasMore()).isTrue();
    }

    @Test
    void pageComments_shouldUseFallbackNicknameWhenAuthorMissing() {
        when(videoMapper.selectById(1L)).thenReturn(visibleVideo());
        Page<VideoComment> mockPage = new Page<>(1, 10, 1);
        mockPage.setRecords(List.of(comment(1L, 1L, 99L, "内容")));
        when(commentMapper.selectPage(any(), any())).thenReturn(mockPage);
        when(userMapper.selectBatchIds(any())).thenReturn(List.of());

        PageResult<CommentVO> result = commentService.pageComments(1L, 1, 10);

        assertThat(result.list().get(0).nickname()).isEqualTo("已注销用户");
    }

    @Test
    void pageComments_shouldRejectMissingVideo() {
        when(videoMapper.selectById(99L)).thenReturn(null);

        BusinessException exception = exceptionOf(() -> commentService.pageComments(99L, 1, 10));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.NOT_FOUND);
        verify(commentMapper, never()).selectPage(any(), any());
    }

    @Test
    void createComment_shouldTrimContentAndAttachAuthor() {
        when(videoMapper.selectById(1L)).thenReturn(visibleVideo());
        java.util.concurrent.atomic.AtomicReference<VideoComment> inserted = new java.util.concurrent.atomic.AtomicReference<>();
        when(commentMapper.insert(any(VideoComment.class))).thenAnswer(invocation -> {
            VideoComment comment = invocation.getArgument(0);
            comment.setId(5L);
            inserted.set(comment);
            return 1;
        });
        when(commentMapper.selectById(5L)).thenAnswer(invocation -> {
            VideoComment saved = inserted.get();
            saved.setCreatedAt(LocalDateTime.of(2026, 11, 29, 10, 0));
            return saved;
        });
        when(userMapper.selectById(1L)).thenReturn(user(1L, "爱丽丝"));

        CommentVO result = commentService.createComment(1L, 1L, new CreateCommentRequest("  很棒的视频  "));

        ArgumentCaptor<VideoComment> captor = ArgumentCaptor.forClass(VideoComment.class);
        verify(commentMapper).insert(captor.capture());
        assertThat(captor.getValue().getContent()).isEqualTo("很棒的视频");
        assertThat(result.id()).isEqualTo("5");
        assertThat(result.userId()).isEqualTo("1");
        assertThat(result.content()).isEqualTo("很棒的视频");
        assertThat(result.nickname()).isEqualTo("爱丽丝");
    }

    @Test
    void createComment_shouldRejectBlankContent() {
        when(videoMapper.selectById(1L)).thenReturn(visibleVideo());

        BusinessException exception = exceptionOf(() ->
                commentService.createComment(1L, 1L, new CreateCommentRequest("   ")));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.BAD_REQUEST);
    }

    @Test
    void createComment_shouldRejectTooLongContent() {
        when(videoMapper.selectById(1L)).thenReturn(visibleVideo());

        BusinessException exception = exceptionOf(() ->
                commentService.createComment(1L, 1L, new CreateCommentRequest("评".repeat(501))));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.BAD_REQUEST);
    }

    @Test
    void createComment_shouldRejectMissingVideo() {
        when(videoMapper.selectById(9L)).thenReturn(null);

        BusinessException exception = exceptionOf(() ->
                commentService.createComment(9L, 1L, new CreateCommentRequest("内容")));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.NOT_FOUND);
    }

    @Test
    void deleteComment_shouldRejectMissingComment() {
        when(commentMapper.selectById(7L)).thenReturn(null);

        BusinessException exception = exceptionOf(() -> commentService.deleteComment(7L, 1L));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.NOT_FOUND);
    }

    @Test
    void deleteComment_shouldRejectOtherAuthor() {
        when(commentMapper.selectById(7L)).thenReturn(comment(7L, 1L, 2L, "别人的评论"));

        BusinessException exception = exceptionOf(() -> commentService.deleteComment(7L, 1L));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.FORBIDDEN);
        verify(commentMapper, never()).deleteById(7L);
    }

    @Test
    void deleteComment_shouldDeleteOwnComment() {
        when(commentMapper.selectById(7L)).thenReturn(comment(7L, 1L, 1L, "我的评论"));

        commentService.deleteComment(7L, 1L);

        verify(commentMapper).deleteById(7L);
    }

    private VideoComment comment(long id, long videoId, long userId, String content) {
        VideoComment comment = new VideoComment();
        comment.setId(id);
        comment.setVideoId(videoId);
        comment.setUserId(userId);
        comment.setContent(content);
        comment.setIsDeleted(0);
        comment.setCreatedAt(LocalDateTime.of(2026, 11, 29, 9, 0));
        return comment;
    }

    private User user(long id, String nickname) {
        User user = new User();
        user.setId(id);
        user.setNickname(nickname);
        user.setUsername(nickname);
        return user;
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
