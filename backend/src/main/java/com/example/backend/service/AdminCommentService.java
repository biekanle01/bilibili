package com.example.backend.service;

import com.example.backend.dto.AdminCommentQuery;
import com.example.backend.dto.AdminDeleteCommentRequest;
import com.example.backend.vo.AdminCommentDetailVO;
import com.example.backend.vo.AdminCommentListVO;
import com.example.backend.vo.AdminCommentOperationVO;
import com.example.backend.vo.PageResult;

import java.util.List;

/**
 * 管理员评论管理服务。
 */
public interface AdminCommentService {

    /**
     * 分页查询评论，支持精确 ID、关键词、用户与视频筛选。
     */
    PageResult<AdminCommentListVO> pageComments(AdminCommentQuery query);

    /**
     * 查询评论详情及上下文（父评论、相关回复），不存在时返回 404。
     */
    AdminCommentDetailVO getComment(long id);

    /**
     * 管理员删除评论：记录操作原因并由服务端写入操作管理员。
     *
     * @param operatorUserId 当前登录管理员 ID，来自 JWT，不接受前端传入
     */
    void deleteComment(long commentId, long operatorUserId, AdminDeleteCommentRequest request);

    /**
     * 查询指定评论的管理员操作记录。
     */
    List<AdminCommentOperationVO> listOperations(long commentId);
}
