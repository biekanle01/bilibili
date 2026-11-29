package com.example.backend.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.backend.common.BusinessException;
import com.example.backend.common.ErrorCode;
import com.example.backend.entity.User;
import com.example.backend.entity.Video;
import com.example.backend.mapper.UserMapper;
import com.example.backend.mapper.VideoMapper;
import com.example.backend.service.UserBlockService;
import com.example.backend.service.UserFollowService;
import com.example.backend.service.UserMuteService;
import com.example.backend.service.UserSpaceService;
import com.example.backend.vo.PageResult;
import com.example.backend.vo.SpaceProfileVO;
import com.example.backend.vo.VideoListItemVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * UP 主个人主页：公开资料、关注统计与投稿分页。
 */
@Service
@RequiredArgsConstructor
public class UserSpaceServiceImpl implements UserSpaceService {

    private static final String USER_NOT_FOUND = "用户不存在或已注销";

    private final UserMapper userMapper;
    private final VideoMapper videoMapper;
    private final UserFollowService userFollowService;
    private final UserBlockService userBlockService;
    private final UserMuteService userMuteService;

    @Override
    public SpaceProfileVO getSpaceProfile(long userId, Long viewerId) {
        User user = requireUser(userId);
        boolean self = viewerId != null && viewerId == userId;
        boolean followed = viewerId != null
                && !self
                && userFollowService.isFollowing(viewerId, userId);
        boolean blocked = viewerId != null
                && !self
                && userBlockService.hasBlocked(viewerId, userId);
        boolean muted = viewerId != null
                && !self
                && userMuteService.isMuted(viewerId, userId);
        return new SpaceProfileVO(
                String.valueOf(user.getId()),
                user.getNickname(),
                user.getAvatarUrl(),
                user.getBio(),
                user.getCreatedAt(),
                videoMapper.countPublishedByUserId(userId),
                userFollowService.countFollowing(userId),
                userFollowService.countFollowers(userId),
                followed,
                self,
                blocked,
                muted);
    }

    @Override
    public PageResult<VideoListItemVO> pageUserVideos(long userId, int page, int size, Long viewerId) {
        requireUser(userId);
        // 访问者已屏蔽该用户时，投稿列表在分页前整体过滤，避免出现空页或数量不一致。
        if (viewerId != null && userMuteService.isMuted(viewerId, userId)) {
            return new PageResult<>(List.of(), page, size, 0, false);
        }
        Page<Video> result = videoMapper.selectPublishedByUserId(new Page<>(page, size), userId);
        List<VideoListItemVO> list = result.getRecords().stream()
                .map(this::toListItem)
                .toList();
        boolean hasMore = (long) page * size < result.getTotal();
        return new PageResult<>(list, result.getCurrent(), result.getSize(), result.getTotal(), hasMore);
    }

    private User requireUser(long userId) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, USER_NOT_FOUND);
        }
        return user;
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
}
