package com.example.backend.service;

import com.example.backend.vo.PageResult;
import com.example.backend.vo.SpaceProfileVO;
import com.example.backend.vo.VideoListItemVO;

/**
 * UP 主个人主页公开信息与投稿列表。
 */
public interface UserSpaceService {

    /**
     * 查询公开主页资料、统计与访问者关注状态。
     *
     * @param viewerId 当前访问者 ID，匿名访问传 null
     */
    SpaceProfileVO getSpaceProfile(long userId, Long viewerId);

    /**
     * 分页查询用户已发布的公开视频，按发布时间倒序。
     *
     * @param viewerId 当前访问者 ID，匿名访问传 null；访问者已屏蔽该用户时返回空列表
     */
    PageResult<VideoListItemVO> pageUserVideos(long userId, int page, int size, Long viewerId);
}
