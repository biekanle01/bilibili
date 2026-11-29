package com.example.backend.service;

import com.baomidou.mybatisplus.spring.service.IService;
import com.example.backend.entity.UserMute;
import com.example.backend.vo.PageResult;
import com.example.backend.vo.UserSummaryVO;

import java.util.Set;

/**
 * 用户内容屏蔽服务：只影响当前用户自己的内容浏览体验。
 */
public interface UserMuteService extends IService<UserMute> {

    /**
     * 屏蔽目标用户，重复调用幂等。
     */
    void mute(long currentUserId, long targetUserId);

    /**
     * 取消屏蔽，重复调用幂等。
     */
    void unmute(long currentUserId, long targetUserId);

    /**
     * 当前用户是否屏蔽了目标用户。
     */
    boolean isMuted(long muterId, long mutedId);

    /**
     * 当前用户屏蔽的全部用户 ID，用于内容列表前置过滤。
     */
    Set<Long> mutedUserIds(long muterId);

    /**
     * 分页查询我的屏蔽列表。
     */
    PageResult<UserSummaryVO> pageMuted(long userId, int page, int size);
}
