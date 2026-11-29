package com.example.backend.service;

import com.baomidou.mybatisplus.spring.service.IService;
import com.example.backend.entity.UserBlock;
import com.example.backend.vo.PageResult;
import com.example.backend.vo.UserSummaryVO;

/**
 * 用户拉黑关系服务：拉黑限制双方互动，与内容屏蔽相互独立。
 */
public interface UserBlockService extends IService<UserBlock> {

    /**
     * 拉黑目标用户，重复调用幂等；同时解除双方已有的关注关系。
     */
    void block(long currentUserId, long targetUserId);

    /**
     * 解除拉黑，重复调用幂等；不恢复此前的关注关系。
     */
    void unblock(long currentUserId, long targetUserId);

    /**
     * 当前用户是否主动拉黑了目标用户。
     */
    boolean hasBlocked(long blockerId, long blockedId);

    /**
     * 两个用户之间是否存在任意方向的拉黑关系。
     */
    boolean hasBlockRelation(long userId, long otherUserId);

    /**
     * 分页查询我的黑名单。
     */
    PageResult<UserSummaryVO> pageBlocked(long userId, int page, int size);
}
