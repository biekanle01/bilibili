package com.example.backend.service;

import com.example.backend.dto.CreateCommentRequest;
import com.example.backend.vo.CommentVO;
import com.example.backend.vo.PageResult;

/**
 * 视频评论业务。
 */
public interface CommentService {

    PageResult<CommentVO> pageComments(long videoId, int page, int size);

    CommentVO createComment(long videoId, long userId, CreateCommentRequest request);

    void deleteComment(long commentId, long userId);
}
