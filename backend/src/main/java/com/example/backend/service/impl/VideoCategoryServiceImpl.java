package com.example.backend.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.example.backend.entity.VideoCategory;
import com.example.backend.mapper.VideoCategoryMapper;
import com.example.backend.service.VideoCategoryService;
import com.example.backend.vo.VideoCategoryVO;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * <p>
 * 视频分类表 服务实现类
 * </p>
 *
 * @author backend
 * @since 2026-11-29
 */
@Service
public class VideoCategoryServiceImpl extends ServiceImpl<VideoCategoryMapper, VideoCategory> implements VideoCategoryService {

    @Override
    public List<VideoCategoryVO> listCategories() {
        return list(Wrappers.<VideoCategory>lambdaQuery()
                .orderByAsc(VideoCategory::getSortOrder)
                .orderByAsc(VideoCategory::getId))
                .stream()
                .map(category -> new VideoCategoryVO(
                        String.valueOf(category.getId()),
                        category.getName(),
                        category.getSortOrder()))
                .toList();
    }
}
