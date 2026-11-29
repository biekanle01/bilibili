package com.example.backend.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.backend.entity.VideoQuality;
import org.apache.ibatis.annotations.Mapper;

/**
 * 视频清晰度版本数据访问层。
 */
@Mapper
public interface VideoQualityMapper extends BaseMapper<VideoQuality> {
}
