package com.example.backend.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.backend.common.BusinessException;
import com.example.backend.common.ErrorCode;
import com.example.backend.entity.Video;
import com.example.backend.mapper.VideoMapper;
import com.example.backend.service.VideoService;
import com.example.backend.vo.PageResult;
import com.example.backend.vo.VideoDetailVO;
import com.example.backend.vo.VideoListItemVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 视频业务实现。
 */
@Service
@RequiredArgsConstructor
public class VideoServiceImpl implements VideoService {

    private static final String VIDEO_NOT_FOUND = "视频不存在或已删除";

    private final VideoMapper videoMapper;

    @Override
    public PageResult<VideoListItemVO> pageVideos(int page, int size) {
        Page<Video> pageRequest = new Page<>(page, size);
        LambdaQueryWrapper<Video> query = Wrappers.<Video>lambdaQuery()
                .orderByDesc(Video::getCreatedAt)
                .orderByDesc(Video::getId);
        Page<Video> result = videoMapper.selectPage(pageRequest, query);
        List<VideoListItemVO> list = result.getRecords().stream()
                .map(this::toListItem)
                .toList();
        boolean hasMore = (long) page * size < result.getTotal();
        return new PageResult<>(list, result.getCurrent(), result.getSize(), result.getTotal(), hasMore);
    }

    @Override
    public VideoDetailVO getVideoDetail(long id) {
        Video video = videoMapper.selectById(id);
        if (video == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, VIDEO_NOT_FOUND);
        }
        return toDetail(video);
    }

    @Override
    @Transactional
    public long incrementPlayCount(long id) {
        int affected = videoMapper.incrementPlayCount(id);
        if (affected == 0) {
            throw new BusinessException(ErrorCode.NOT_FOUND, VIDEO_NOT_FOUND);
        }
        Video video = videoMapper.selectById(id);
        if (video == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, VIDEO_NOT_FOUND);
        }
        return video.getPlayCount();
    }

    private VideoListItemVO toListItem(Video video) {
        return new VideoListItemVO(
                String.valueOf(video.getId()),
                video.getTitle(),
                video.getCoverUrl(),
                video.getDurationSec(),
                video.getPlayCount(),
                video.getUpName(),
                video.getCreatedAt());
    }

    private VideoDetailVO toDetail(Video video) {
        return new VideoDetailVO(
                String.valueOf(video.getId()),
                video.getTitle(),
                video.getCoverUrl(),
                video.getVideoUrl(),
                video.getDurationSec(),
                video.getPlayCount(),
                video.getUpName(),
                video.getDescription(),
                video.getCreatedAt());
    }
}
