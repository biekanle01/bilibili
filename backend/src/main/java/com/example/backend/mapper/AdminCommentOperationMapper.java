package com.example.backend.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.backend.dto.AdminCommentOperationRow;
import com.example.backend.entity.AdminCommentOperation;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 管理员评论操作记录数据访问。
 */
public interface AdminCommentOperationMapper extends BaseMapper<AdminCommentOperation> {

    /**
     * 查询指定评论的操作记录，按操作时间倒序。
     */
    List<AdminCommentOperationRow> selectByCommentId(@Param("commentId") long commentId);
}
