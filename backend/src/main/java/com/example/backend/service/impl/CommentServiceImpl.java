package com.example.backend.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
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
import com.example.backend.service.CommentService;
import com.example.backend.vo.CommentVO;
import com.example.backend.vo.PageResult;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 视频评论实现：分页查询、发表、作者删除。
 */
@Service
@RequiredArgsConstructor
public class CommentServiceImpl implements CommentService {

    private static final int MAX_CONTENT_LENGTH = 500;
    private static final String VIDEO_NOT_FOUND = "视频不存在或已删除";
    private static final String COMMENT_NOT_FOUND = "评论不存在或已删除";
    private static final String NO_PERMISSION = "无权删除该评论";
    private static final String DELETED_AUTHOR = "已注销用户";

    private final VideoCommentMapper commentMapper;
    private final VideoMapper videoMapper;
    private final UserMapper userMapper;

    @Override
    public PageResult<CommentVO> pageComments(long videoId, int page, int size) {
        requireVideo(videoId);
        Page<VideoComment> pageRequest = new Page<>(page, size);
        Page<VideoComment> result = commentMapper.selectPage(pageRequest,
                Wrappers.<VideoComment>lambdaQuery()
                        .eq(VideoComment::getVideoId, videoId)
                        .orderByDesc(VideoComment::getCreatedAt)
                        .orderByDesc(VideoComment::getId));

        Map<Long, String> nicknames = loadNicknames(result.getRecords());
        List<CommentVO> list = result.getRecords().stream()
                .map(comment -> toVO(comment,
                        nicknames.getOrDefault(comment.getUserId(), DELETED_AUTHOR)))
                .toList();
        boolean hasMore = (long) page * size < result.getTotal();
        return new PageResult<>(list, result.getCurrent(), result.getSize(), result.getTotal(), hasMore);
    }

    @Override
    @Transactional
    public CommentVO createComment(long videoId, long userId, CreateCommentRequest request) {
        requireVideo(videoId);
        String content = request.content() == null ? "" : request.content().trim();
        if (content.isEmpty() || content.length() > MAX_CONTENT_LENGTH) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "content: 评论内容需为 1–500 个字符");
        }

        VideoComment comment = new VideoComment();
        comment.setVideoId(videoId);
        comment.setUserId(userId);
        comment.setContent(content);
        commentMapper.insert(comment);

        VideoComment saved = commentMapper.selectById(comment.getId());
        User author = userMapper.selectById(userId);
        String nickname = author == null ? DELETED_AUTHOR : author.getNickname();
        return toVO(saved == null ? comment : saved, nickname);
    }

    @Override
    @Transactional
    public void deleteComment(long commentId, long userId) {
        VideoComment comment = commentMapper.selectById(commentId);
        if (comment == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, COMMENT_NOT_FOUND);
        }
        if (!Objects.equals(comment.getUserId(), userId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN, NO_PERMISSION);
        }
        commentMapper.deleteById(commentId);
    }

    private void requireVideo(long videoId) {
        Video video = videoMapper.selectById(videoId);
        if (video == null
                || !VideoProcessingStatus.COMPLETED.name().equals(video.getProcessingStatus())) {
            throw new BusinessException(ErrorCode.NOT_FOUND, VIDEO_NOT_FOUND);
        }
    }

    private Map<Long, String> loadNicknames(List<VideoComment> comments) {
        Set<Long> userIds = comments.stream()
                .map(VideoComment::getUserId)
                .collect(Collectors.toSet());
        if (userIds.isEmpty()) {
            return Map.of();
        }
        return userMapper.selectBatchIds(userIds).stream()
                .collect(Collectors.toMap(User::getId, User::getNickname));
    }

    private CommentVO toVO(VideoComment comment, String nickname) {
        return new CommentVO(
                String.valueOf(comment.getId()),
                String.valueOf(comment.getVideoId()),
                String.valueOf(comment.getUserId()),
                nickname,
                comment.getContent(),
                comment.getCreatedAt());
    }
}
