package com.example.backend.service;

import com.example.backend.entity.VideoFavorite;
import com.baomidou.mybatisplus.spring.service.IService;
import com.example.backend.vo.FavoriteStatusVO;
import com.example.backend.vo.PageResult;
import com.example.backend.vo.VideoListItemVO;

/**
 * <p>
 * 视频收藏表 服务类
 * </p>
 *
 * @author backend
 * @since 2026-11-29
 */
public interface VideoFavoriteService extends IService<VideoFavorite> {

    /**
     * 查询视频收藏状态，匿名用户 favorited 恒为 false。
     *
     * @param userId 当前登录用户 ID，未登录传 null
     */
    FavoriteStatusVO getStatus(long videoId, Long userId);

    /**
     * 收藏，重复调用幂等。
     */
    FavoriteStatusVO favorite(long videoId, long userId);

    /**
     * 取消收藏，重复调用幂等。
     */
    FavoriteStatusVO unfavorite(long videoId, long userId);

    /**
     * 分页查询当前用户收藏的有效视频，按收藏时间倒序。
     */
    PageResult<VideoListItemVO> pageFavorites(long userId, int page, int size);
}
