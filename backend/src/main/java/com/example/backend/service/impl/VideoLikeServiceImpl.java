package com.example.backend.service.impl;

import com.example.backend.common.BusinessException;
import com.example.backend.common.ErrorCode;
import com.example.backend.common.NotificationTargetType;
import com.example.backend.common.NotificationType;
import com.example.backend.common.VideoProcessingStatus;
import com.example.backend.entity.Video;
import com.example.backend.entity.VideoLike;
import com.example.backend.event.NotificationCreateEvent;
import com.example.backend.event.NotificationPublisher;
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

    private final NotificationPublisher notificationPublisher;

    @Override
    public LikeStatusVO getStatus(long videoId, Long userId) {
        requireVideo(videoId);
        boolean liked = userId != null && likeMapper.countActive(videoId, userId) > 0;
        return new LikeStatusVO(liked, likeMapper.countByVideoId(videoId));
    }

    @Override
    @Transactional
    public LikeStatusVO like(long videoId, long userId) {
        Video video = requireVideo(videoId);
        boolean alreadyLiked = likeMapper.countActive(videoId, userId) > 0;
        likeMapper.upsertLike(videoId, userId);
        // 仅首次有效点赞触发通知，重复点赞不产生重复通知。
        if (!alreadyLiked
                && video.getUserId() != null
                && !video.getUserId().equals(userId)) {
            notificationPublisher.publishAfterCommit(new NotificationCreateEvent(
                    video.getUserId(), userId, NotificationType.VIDEO_LIKE,
                    NotificationTargetType.VIDEO, videoId, null, null));
        }
        return new LikeStatusVO(true, likeMapper.countByVideoId(videoId));
    }

    @Override
    @Transactional
    public LikeStatusVO unlike(long videoId, long userId) {
        requireVideo(videoId);
        likeMapper.softDeleteLike(videoId, userId);
        return new LikeStatusVO(false, likeMapper.countByVideoId(videoId));
    }

    private Video requireVideo(long videoId) {
        Video video = videoMapper.selectById(videoId);
        if (video == null
                || !VideoProcessingStatus.COMPLETED.name().equals(video.getProcessingStatus())) {
            throw new BusinessException(ErrorCode.NOT_FOUND, VIDEO_NOT_FOUND);
        }
        return video;
    }
}
