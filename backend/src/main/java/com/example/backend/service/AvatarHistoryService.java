package com.example.backend.service;

import com.example.backend.vo.AvatarHistoryVO;

import java.util.List;

/**
 * 头像历史管理。
 */
public interface AvatarHistoryService {

    List<AvatarHistoryVO> list(long userId);

    AvatarHistoryVO restore(long userId, long historyId, int version);

    void delete(long userId, long historyId);

    /**
     * 管理员人工审核并决定是否启用为当前头像。
     */
    AvatarHistoryVO review(long userId, long historyId, String status, String note);

    /**
     * 清理超出配额的历史记录及其存储对象。
     */
    void enforceLimit(long userId);
}
