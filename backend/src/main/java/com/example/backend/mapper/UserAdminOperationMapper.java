package com.example.backend.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.backend.dto.AdminUserOperationRow;
import com.example.backend.entity.UserAdminOperation;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 用户管理操作记录数据访问。
 */
@Mapper
public interface UserAdminOperationMapper extends BaseMapper<UserAdminOperation> {

    /**
     * 指定用户的用户管理操作记录总数。
     */
    long countByTarget(@Param("targetUserId") long targetUserId);

    /**
     * 指定用户的操作记录分页，按操作时间倒序。
     */
    List<AdminUserOperationRow> selectPageByTarget(@Param("targetUserId") long targetUserId,
                                                   @Param("offset") long offset,
                                                   @Param("limit") int limit);
}
