package com.example.backend.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.backend.dto.CommentMentionRow;
import com.example.backend.entity.VideoCommentMention;
import org.apache.ibatis.annotations.Param;

import java.util.Collection;
import java.util.List;

/**
 * <p>
 * 评论提及用户关系 Mapper 接口
 * </p>
 *
 * @author backend
 * @since 2026-11-29
 */
public interface VideoCommentMentionMapper extends BaseMapper<VideoCommentMention> {

    /**
     * 幂等写入提及关系；同一评论对同一用户重复提及只保留一条。
     */
    int insertIgnore(@Param("commentId") long commentId,
                     @Param("mentionedUserId") long mentionedUserId,
                     @Param("mentionedNickname") String mentionedNickname);

    /**
     * 删除评论的全部提及关系。
     */
    int deleteByCommentId(@Param("commentId") long commentId);

    /**
     * 批量查询评论的提及关系，用于评论列表避免 N+1。
     */
    List<CommentMentionRow> selectByCommentIds(@Param("commentIds") Collection<Long> commentIds);
}
