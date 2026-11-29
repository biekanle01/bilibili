package com.example.backend.security;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.backend.common.BusinessException;
import com.example.backend.common.ErrorCode;
import com.example.backend.common.SessionStatus;
import com.example.backend.entity.UserSession;
import com.example.backend.mapper.UserSessionMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * 会话与 Refresh Token 生命周期：
 * <ul>
 *   <li>Refresh Token 为不透明随机串，仅保存 SHA-256 摘要。</li>
 *   <li>每次刷新轮换 Refresh Token，旧值进入 previous_refresh_token_hash。</li>
 *   <li>检测旧 Refresh Token 再次出现时撤销整个会话。</li>
 * </ul>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SessionTokenService {

    private final UserSessionMapper sessionMapper;
    private final JwtProperties jwtProperties;
    private final SessionValidator sessionValidator;

    @Transactional
    public CreatedSession create(long userId, ClientInfo client) {
        LocalDateTime now = LocalDateTime.now();
        UserSession session = new UserSession();
        session.setSessionId(UUID.randomUUID().toString());
        session.setUserId(userId);
        String refreshToken = TokenHasher.randomToken();
        session.setRefreshTokenHash(TokenHasher.sha256(refreshToken));
        session.setDeviceName(trim(client.deviceName(), 100));
        session.setOs(trim(client.os(), 100));
        session.setBrowser(trim(client.browser(), 100));
        session.setIpAddress(trim(client.ipAddress(), 64));
        session.setUserAgent(trim(client.userAgent(), 512));
        session.setLoginAt(now);
        session.setLastActiveAt(now);
        session.setExpiresAt(now.plusSeconds(jwtProperties.getRefreshExpireSeconds()));
        session.setStatus(SessionStatus.ACTIVE.name());
        sessionMapper.insert(session);
        return new CreatedSession(session.getSessionId(), refreshToken, session.getExpiresAt());
    }

    /**
     * 使用 Refresh Token 轮换出新的 Refresh Token。
     */
    @Transactional
    public RotatedSession rotate(String refreshToken) {
        String hash = TokenHasher.sha256(refreshToken == null ? "" : refreshToken);
        UserSession session = sessionMapper.selectOne(Wrappers.<UserSession>lambdaQuery()
                .eq(UserSession::getRefreshTokenHash, hash));
        if (session == null) {
            detectReplay(hash);
            throw unauthorized();
        }
        if (!SessionStatus.ACTIVE.name().equals(session.getStatus())
                || session.getExpiresAt() == null
                || !session.getExpiresAt().isAfter(LocalDateTime.now())) {
            revokeQuietly(session);
            throw unauthorized();
        }
        LocalDateTime now = LocalDateTime.now();
        String newRefreshToken = TokenHasher.randomToken();
        session.setPreviousRefreshTokenHash(session.getRefreshTokenHash());
        session.setRefreshTokenHash(TokenHasher.sha256(newRefreshToken));
        session.setLastActiveAt(now);
        sessionMapper.updateById(session);
        sessionValidator.invalidate(session.getSessionId());
        return new RotatedSession(session.getUserId(), session.getSessionId(), newRefreshToken,
                session.getExpiresAt());
    }

    /**
     * 旧 Refresh Token 再次出现：视为可能的重放，撤销整个会话。
     */
    private void detectReplay(String hash) {
        UserSession replayed = sessionMapper.selectOne(Wrappers.<UserSession>lambdaQuery()
                .eq(UserSession::getPreviousRefreshTokenHash, hash)
                .eq(UserSession::getStatus, SessionStatus.ACTIVE.name()));
        if (replayed != null) {
            log.warn("检测到 Refresh Token 重放，撤销会话：sessionId={}, userId={}",
                    replayed.getSessionId(), replayed.getUserId());
            revokeQuietly(replayed);
        }
    }

    public List<UserSession> listActive(long userId) {
        return sessionMapper.selectList(Wrappers.<UserSession>lambdaQuery()
                .eq(UserSession::getUserId, userId)
                .eq(UserSession::getStatus, SessionStatus.ACTIVE.name())
                .gt(UserSession::getExpiresAt, LocalDateTime.now())
                .orderByDesc(UserSession::getLoginAt));
    }

    public UserSession find(long userId, String sessionId) {
        return sessionMapper.selectOne(Wrappers.<UserSession>lambdaQuery()
                .eq(UserSession::getUserId, userId)
                .eq(UserSession::getSessionId, sessionId));
    }

    @Transactional
    public boolean revoke(long userId, String sessionId) {
        UserSession session = find(userId, sessionId);
        if (session == null) {
            return false;
        }
        revokeQuietly(session);
        return true;
    }

    @Transactional
    public int revokeOthers(long userId, String keepSessionId) {
        List<UserSession> sessions = sessionMapper.selectList(Wrappers.<UserSession>lambdaQuery()
                .eq(UserSession::getUserId, userId)
                .eq(UserSession::getStatus, SessionStatus.ACTIVE.name())
                .ne(keepSessionId != null, UserSession::getSessionId, keepSessionId));
        sessions.forEach(this::revokeQuietly);
        return sessions.size();
    }

    @Transactional
    public int revokeAll(long userId) {
        List<UserSession> sessions = sessionMapper.selectList(Wrappers.<UserSession>lambdaQuery()
                .eq(UserSession::getUserId, userId)
                .eq(UserSession::getStatus, SessionStatus.ACTIVE.name()));
        sessions.forEach(this::revokeQuietly);
        return sessions.size();
    }

    /**
     * 按 Refresh Token 撤销所属会话（用于 Access Token 已过期时的登出）。
     */
    @Transactional
    public boolean revokeByRefreshToken(String refreshToken) {
        if (refreshToken == null || refreshToken.isBlank()) {
            return false;
        }
        UserSession session = sessionMapper.selectOne(Wrappers.<UserSession>lambdaQuery()
                .eq(UserSession::getRefreshTokenHash, TokenHasher.sha256(refreshToken)));
        if (session == null) {
            return false;
        }
        revokeQuietly(session);
        return true;
    }

    private void revokeQuietly(UserSession session) {
        LocalDateTime now = LocalDateTime.now();
        session.setStatus(SessionStatus.REVOKED.name());
        session.setRevokedAt(now);
        // 覆盖摘要，避免旧 Refresh Token 继续匹配
        session.setRefreshTokenHash(TokenHasher.sha256(TokenHasher.randomToken()));
        sessionMapper.updateById(session);
        sessionValidator.markRevoked(session.getSessionId());
    }

    /**
     * 每天清理过期 / 已撤销且超过保留期的会话，避免无限增长并减少 IP 留存。
     */
    @Scheduled(fixedDelayString = "${app.auth.session-cleanup-interval-ms:86400000}",
            initialDelayString = "${app.auth.session-cleanup-initial-delay-ms:300000}")
    public void cleanupExpired() {
        LocalDateTime now = LocalDateTime.now();
        int deleted = sessionMapper.delete(Wrappers.<UserSession>lambdaQuery()
                .and(wrapper -> wrapper
                        .lt(UserSession::getExpiresAt, now.minusDays(30))
                        .or()
                        .isNotNull(UserSession::getRevokedAt)
                        .lt(UserSession::getRevokedAt, now.minusDays(30))));
        if (deleted > 0) {
            log.info("已清理过期会话：{} 条", deleted);
        }
    }

    private BusinessException unauthorized() {
        return new BusinessException(ErrorCode.UNAUTHORIZED, "登录状态已失效，请重新登录");
    }

    private String trim(String value, int max) {
        if (value == null) {
            return null;
        }
        return value.length() <= max ? value : value.substring(0, max);
    }

    public record CreatedSession(String sessionId, String refreshToken, LocalDateTime expiresAt) {
    }

    public record RotatedSession(long userId, String sessionId, String refreshToken, LocalDateTime expiresAt) {
    }
}
