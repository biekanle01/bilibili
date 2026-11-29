package com.example.backend.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.backend.common.BusinessException;
import com.example.backend.common.ErrorCode;
import com.example.backend.common.NotificationTargetType;
import com.example.backend.common.NotificationType;
import com.example.backend.common.VideoProcessingStatus;
import com.example.backend.dto.CreateCommentRequest;
import com.example.backend.entity.User;
import com.example.backend.entity.Video;
import com.example.backend.entity.VideoComment;
import com.example.backend.event.NotificationCreateEvent;
import com.example.backend.event.NotificationPublisher;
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
import java.util.concurrent.atomic.AtomicReference;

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
    private NotificationPublisher notificationPublisher;
    private CommentServiceImpl commentService;

    @BeforeEach
    void setUp() {
        commentMapper = mock(VideoCommentMapper.class);
        videoMapper = mock(VideoMapper.class);
        userMapper = mock(UserMapper.class);
        notificationPublisher = mock(NotificationPublisher.class);
        commentService = new CommentServiceImpl(commentMapper, videoMapper, userMapper, notificationPublisher);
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

        CommentVO result = commentService.createComment(1L, 1L, new CreateCommentRequest("  很棒的视频  ", null));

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
                commentService.createComment(1L, 1L, new CreateCommentRequest("   ", null)));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.BAD_REQUEST);
    }

    @Test
    void createComment_shouldRejectTooLongContent() {
        when(videoMapper.selectById(1L)).thenReturn(visibleVideo());

        BusinessException exception = exceptionOf(() ->
                commentService.createComment(1L, 1L, new CreateCommentRequest("评".repeat(501), null)));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.BAD_REQUEST);
    }

    @Test
    void createComment_shouldRejectMissingVideo() {
        when(videoMapper.selectById(9L)).thenReturn(null);

        BusinessException exception = exceptionOf(() ->
                commentService.createComment(9L, 1L, new CreateCommentRequest("内容", null)));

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

    @Test
    void pageComments_shouldExposeParentNicknameForReply() {
        when(videoMapper.selectById(1L)).thenReturn(visibleVideo());
        VideoComment reply = comment(2L, 1L, 1L, "回复内容");
        reply.setParentId(1L);
        Page<VideoComment> mockPage = new Page<>(1, 10, 1);
        mockPage.setRecords(List.of(reply));
        when(commentMapper.selectPage(any(), any())).thenReturn(mockPage);
        when(commentMapper.selectBatchIds(any())).thenReturn(List.of(comment(1L, 1L, 2L, "父评论")));
        when(userMapper.selectBatchIds(any())).thenReturn(List.of(
                user(1L, "爱丽丝"), user(2L, "鲍勃")));

        PageResult<CommentVO> result = commentService.pageComments(1L, 1, 10);

        assertThat(result.list().get(0).parentId()).isEqualTo("1");
        assertThat(result.list().get(0).parentNickname()).isEqualTo("鲍勃");
    }

    @Test
    void createComment_shouldPublishVideoCommentNotificationToVideoOwner() {
        when(videoMapper.selectById(1L)).thenReturn(visibleVideoOf(2L));
        stubInsertedComment(5L);
        when(userMapper.selectById(1L)).thenReturn(user(1L, "爱丽丝"));

        commentService.createComment(1L, 1L, new CreateCommentRequest("很棒的视频", null));

        ArgumentCaptor<NotificationCreateEvent> captor = ArgumentCaptor.forClass(NotificationCreateEvent.class);
        verify(notificationPublisher).publishAfterCommit(captor.capture());
        NotificationCreateEvent event = captor.getValue();
        assertThat(event.recipientId()).isEqualTo(2L);
        assertThat(event.senderId()).isEqualTo(1L);
        assertThat(event.type()).isEqualTo(NotificationType.VIDEO_COMMENT);
        assertThat(event.targetType()).isEqualTo(NotificationTargetType.VIDEO);
        assertThat(event.targetId()).isEqualTo(1L);
        assertThat(event.content()).isEqualTo("很棒的视频");
    }

    @Test
    void createComment_shouldNotPublishWhenCommentingOwnVideo() {
        when(videoMapper.selectById(1L)).thenReturn(visibleVideoOf(1L));
        stubInsertedComment(5L);
        when(userMapper.selectById(1L)).thenReturn(user(1L, "爱丽丝"));

        commentService.createComment(1L, 1L, new CreateCommentRequest("自己的视频", null));

        verify(notificationPublisher, never()).publishAfterCommit(any());
    }

    @Test
    void createReply_shouldNotifyParentCommentAuthorOnly() {
        when(videoMapper.selectById(1L)).thenReturn(visibleVideoOf(2L));
        when(commentMapper.selectById(3L)).thenReturn(comment(3L, 1L, 2L, "父评论"));
        stubInsertedComment(5L);
        when(userMapper.selectById(1L)).thenReturn(user(1L, "爱丽丝"));
        when(userMapper.selectById(2L)).thenReturn(user(2L, "鲍勃"));

        CommentVO result = commentService.createComment(
                1L, 1L, new CreateCommentRequest("回复内容", 3L));

        ArgumentCaptor<NotificationCreateEvent> captor = ArgumentCaptor.forClass(NotificationCreateEvent.class);
        verify(notificationPublisher).publishAfterCommit(captor.capture());
        NotificationCreateEvent event = captor.getValue();
        assertThat(event.recipientId()).isEqualTo(2L);
        assertThat(event.senderId()).isEqualTo(1L);
        assertThat(event.type()).isEqualTo(NotificationType.COMMENT_REPLY);
        assertThat(event.targetType()).isEqualTo(NotificationTargetType.COMMENT);
        assertThat(event.targetId()).isEqualTo(5L);
        assertThat(event.videoId()).isEqualTo(1L);
        assertThat(result.parentId()).isEqualTo("3");
        assertThat(result.parentNickname()).isEqualTo("鲍勃");
    }

    @Test
    void createReply_shouldNotNotifyWhenReplyingToSelf() {
        when(videoMapper.selectById(1L)).thenReturn(visibleVideoOf(2L));
        when(commentMapper.selectById(3L)).thenReturn(comment(3L, 1L, 1L, "自己的评论"));
        stubInsertedComment(5L);
        when(userMapper.selectById(1L)).thenReturn(user(1L, "爱丽丝"));

        commentService.createComment(1L, 1L, new CreateCommentRequest("自回复", 3L));

        verify(notificationPublisher, never()).publishAfterCommit(any());
    }

    @Test
    void createReply_shouldRejectParentFromAnotherVideo() {
        when(videoMapper.selectById(1L)).thenReturn(visibleVideo());
        when(commentMapper.selectById(3L)).thenReturn(comment(3L, 2L, 2L, "别的视频的评论"));

        BusinessException exception = exceptionOf(() ->
                commentService.createComment(1L, 1L, new CreateCommentRequest("回复", 3L)));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.BAD_REQUEST);
        verify(commentMapper, never()).insert(any(VideoComment.class));
    }

    @Test
    void createReply_shouldRejectMissingParent() {
        when(videoMapper.selectById(1L)).thenReturn(visibleVideo());
        when(commentMapper.selectById(3L)).thenReturn(null);

        BusinessException exception = exceptionOf(() ->
                commentService.createComment(1L, 1L, new CreateCommentRequest("回复", 3L)));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.BAD_REQUEST);
        verify(commentMapper, never()).insert(any(VideoComment.class));
    }

    private void stubInsertedComment(long id) {
        AtomicReference<VideoComment> inserted = new AtomicReference<>();
        when(commentMapper.insert(any(VideoComment.class))).thenAnswer(invocation -> {
            VideoComment comment = invocation.getArgument(0);
            comment.setId(id);
            inserted.set(comment);
            return 1;
        });
        when(commentMapper.selectById(id)).thenAnswer(invocation -> {
            VideoComment saved = inserted.get();
            saved.setCreatedAt(LocalDateTime.of(2026, 11, 29, 10, 0));
            return saved;
        });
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
        video.setId(1L);
        video.setProcessingStatus(VideoProcessingStatus.COMPLETED.name());
        return video;
    }

    private Video visibleVideoOf(long ownerId) {
        Video video = visibleVideo();
        video.setUserId(ownerId);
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
