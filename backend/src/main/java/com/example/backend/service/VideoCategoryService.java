package com.example.backend.service;

import com.baomidou.mybatisplus.spring.service.IService;
import com.example.backend.entity.VideoCategory;
import com.example.backend.vo.VideoCategoryVO;

import java.util.List;

/**
 * <p>
 * 视频分类 服务类
 * </p>
 *
 * @author backend
 * @since 2026-11-29
 */
public interface VideoCategoryService extends IService<VideoCategory> {

    /**
     * 查询所有未删除分类，按 sort_order、id 升序。
     */
    List<VideoCategoryVO> listCategories();
}
