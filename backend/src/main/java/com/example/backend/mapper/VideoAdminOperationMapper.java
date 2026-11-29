package com.example.backend.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.backend.dto.AdminVideoOperationRow;
import com.example.backend.entity.VideoAdminOperation;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 视频管理操作记录数据访问。
 */
@Mapper
public interface VideoAdminOperationMapper extends BaseMapper<VideoAdminOperation> {

    /**
     * 指定视频的操作记录总数。
     */
    long countByVideo(@Param("videoId") long videoId);

    /**
     * 指定视频的操作记录分页，按操作时间倒序。
     */
    List<AdminVideoOperationRow> selectPageByVideo(@Param("videoId") long videoId,
                                                   @Param("offset") long offset,
                                                   @Param("limit") int limit);
}
