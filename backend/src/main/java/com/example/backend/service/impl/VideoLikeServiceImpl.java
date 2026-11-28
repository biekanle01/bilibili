package com.example.backend.service.impl;

import com.example.backend.common.BusinessException;
import com.example.backend.common.ErrorCode;
import com.example.backend.common.VideoProcessingStatus;
import com.example.backend.entity.Video;
import com.example.backend.entity.VideoLike;
import com.example.backend.mapper.VideoLikeMapper;
import com.example.backend.mapper.VideoMapper;
import com.example.backend.service.VideoLikeService;
import com.example.backend.vo.LikeStatusVO;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * <p>
 * 视频点赞表 服务实现类
 * </p>
 *
 * @author backend
 * @since 2026-11-29
 */
@Service
@RequiredArgsConstructor
public class VideoLikeServiceImpl extends ServiceImpl<VideoLikeMapper, VideoLike> implements VideoLikeService {

    private static final String VIDEO_NOT_FOUND = "视频不存在或已删除";

    private final VideoLikeMapper likeMapper;

    private final VideoMapper videoMapper;

    @Override
    public LikeStatusVO getStatus(long videoId, Long userId) {
        requireVideo(videoId);
        boolean liked = userId != null && likeMapper.countActive(videoId, userId) > 0;
        return new LikeStatusVO(liked, likeMapper.countByVideoId(videoId));
    }

    @Override
    @Transactional
    public LikeStatusVO like(long videoId, long userId) {
        requireVideo(videoId);
        likeMapper.upsertLike(videoId, userId);
        return new LikeStatusVO(true, likeMapper.countByVideoId(videoId));
    }

    @Override
    @Transactional
    public LikeStatusVO unlike(long videoId, long userId) {
        requireVideo(videoId);
        likeMapper.softDeleteLike(videoId, userId);
        return new LikeStatusVO(false, likeMapper.countByVideoId(videoId));
    }

    private void requireVideo(long videoId) {
        Video video = videoMapper.selectById(videoId);
        if (video == null
                || !VideoProcessingStatus.COMPLETED.name().equals(video.getProcessingStatus())) {
            throw new BusinessException(ErrorCode.NOT_FOUND, VIDEO_NOT_FOUND);
        }
    }
}
