package com.example.backend.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.backend.common.BusinessException;
import com.example.backend.common.ErrorCode;
import com.example.backend.entity.User;
import com.example.backend.entity.Video;
import com.example.backend.mapper.UserMapper;
import com.example.backend.mapper.VideoMapper;
import com.example.backend.service.UserFollowService;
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

    @Override
    public SpaceProfileVO getSpaceProfile(long userId, Long viewerId) {
        User user = requireUser(userId);
        boolean self = viewerId != null && viewerId == userId;
        boolean followed = viewerId != null
                && !self
                && userFollowService.isFollowing(viewerId, userId);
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
                self);
    }

    @Override
    public PageResult<VideoListItemVO> pageUserVideos(long userId, int page, int size) {
        requireUser(userId);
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
