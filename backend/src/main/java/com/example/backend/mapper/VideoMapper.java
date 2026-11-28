package com.example.backend.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.backend.entity.Video;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 视频数据访问层。
 */
@Mapper
public interface VideoMapper extends BaseMapper<Video> {

    /**
     * 原子自增播放量。
     *
     * @param id 视频主键
     * @return 受影响行数，0 表示记录不存在或已逻辑删除
     */
    int incrementPlayCount(@Param("id") Long id);
}
