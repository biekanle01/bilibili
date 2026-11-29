package com.example.backend.service;

import com.example.backend.vo.SessionVO;

import java.util.List;

/**
 * 多设备会话管理。所有操作仅限当前认证用户。
 */
public interface SessionService {

    List<SessionVO> list(long userId, String currentSessionId);

    boolean revoke(long userId, String sessionId);

    int revokeOthers(long userId, String currentSessionId);

    int revokeAll(long userId);

    void revokeCurrent(long userId, String currentSessionId);
}
