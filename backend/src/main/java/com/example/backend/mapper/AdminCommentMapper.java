package com.example.backend.mapper;

import com.example.backend.dto.AdminCommentRow;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 管理员评论只读与删除查询，联表带出作者与视频，避免 N+1。
 */
@Mapper
public interface AdminCommentMapper {

    /**
     * 管理员评论列表总数，筛选条件与列表一致。
     */
    long countComments(@Param("commentId") Long commentId,
                       @Param("userId") Long userId,
                       @Param("videoId") Long videoId,
                       @Param("keyword") String keyword,
                       @Param("status") String status);

    /**
     * 管理员评论列表，服务端分页；包含逻辑删除记录，以便按状态筛选。
     */
    List<AdminCommentRow> selectCommentPage(@Param("commentId") Long commentId,
                                            @Param("userId") Long userId,
                                            @Param("videoId") Long videoId,
                                            @Param("keyword") String keyword,
                                            @Param("status") String status,
                                            @Param("sortAsc") boolean sortAsc,
                                            @Param("offset") long offset,
                                            @Param("limit") int limit);

    /**
     * 评论详情，包含逻辑删除记录。
     */
    AdminCommentRow selectCommentDetail(@Param("id") long id);

    /**
     * 直接回复列表（按时间正序），仅取最近若干条作为上下文。
     */
    List<AdminCommentRow> selectReplies(@Param("parentId") long parentId,
                                        @Param("limit") int limit);

    /**
     * 条件逻辑删除：仅未删除的评论能被删除，用于防止并发重复删除并避免重复记录。
     *
     * @return 受影响行数，0 表示已删除或不存在
     */
    int logicalDelete(@Param("id") long id);
}
