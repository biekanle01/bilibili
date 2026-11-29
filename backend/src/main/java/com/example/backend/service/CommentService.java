package com.example.backend.service;

import com.example.backend.dto.CreateCommentRequest;
import com.example.backend.dto.UpdateCommentRequest;
import com.example.backend.vo.CommentVO;
import com.example.backend.vo.PageResult;

/**
 * 视频评论业务。
 */
public interface CommentService {

    /**
     * 分页查询评论。
     *
     * @param viewerId 当前访问者 ID，匿名访问传 null；用于过滤访问者已屏蔽用户的评论
     */
    PageResult<CommentVO> pageComments(long videoId, int page, int size, Long viewerId);

    CommentVO createComment(long videoId, long userId, CreateCommentRequest request);

    CommentVO updateComment(long commentId, long userId, UpdateCommentRequest request);

    void deleteComment(long commentId, long userId);
}
