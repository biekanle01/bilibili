package com.example.backend.service.impl;

import com.example.backend.common.BusinessException;
import com.example.backend.common.ErrorCode;
import com.example.backend.entity.UserSession;
import com.example.backend.security.SessionTokenService;
import com.example.backend.service.SessionService;
import com.example.backend.vo.SessionVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 会话管理实现：查询与撤销均以服务端 userId 为边界，客户端无法操作他人会话。
 */
@Service
@RequiredArgsConstructor
public class SessionServiceImpl implements SessionService {

    private final SessionTokenService sessionTokenService;

    @Override
    public List<SessionVO> list(long userId, String currentSessionId) {
        return sessionTokenService.listActive(userId).stream()
                .map(session -> toVO(session, currentSessionId))
                .toList();
    }

    @Override
    public boolean revoke(long userId, String sessionId) {
        if (sessionId == null || sessionId.isBlank()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "sessionId 不能为空");
        }
        if (!sessionTokenService.revoke(userId, sessionId)) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "会话不存在或不属于当前账号");
        }
        return true;
    }

    @Override
    public int revokeOthers(long userId, String currentSessionId) {
        return sessionTokenService.revokeOthers(userId, currentSessionId);
    }

    @Override
    public int revokeAll(long userId) {
        return sessionTokenService.revokeAll(userId);
    }

    @Override
    public void revokeCurrent(long userId, String currentSessionId) {
        if (currentSessionId != null) {
            sessionTokenService.revoke(userId, currentSessionId);
        }
    }

    private SessionVO toVO(UserSession session, String currentSessionId) {
        return new SessionVO(
                session.getSessionId(),
                session.getDeviceName(),
                session.getOs(),
                session.getBrowser(),
                session.getIpAddress(),
                session.getLoginAt(),
                session.getLastActiveAt(),
                session.getSessionId().equals(currentSessionId),
                session.getStatus());
    }
}
