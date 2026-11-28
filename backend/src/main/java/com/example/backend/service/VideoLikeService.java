package com.example.backend.service;

import com.example.backend.entity.VideoLike;
import com.baomidou.mybatisplus.spring.service.IService;
import com.example.backend.vo.LikeStatusVO;

/**
 * <p>
 * 视频点赞表 服务类
 * </p>
 *
 * @author backend
 * @since 2026-11-29
 */
public interface VideoLikeService extends IService<VideoLike> {

    /**
     * 查询视频点赞状态，匿名用户 liked 恒为 false。
     *
     * @param userId 当前登录用户 ID，未登录传 null
     */
    LikeStatusVO getStatus(long videoId, Long userId);

    /**
     * 点赞，重复调用幂等。
     */
    LikeStatusVO like(long videoId, long userId);

    /**
     * 取消点赞，重复调用幂等。
     */
    LikeStatusVO unlike(long videoId, long userId);
}
