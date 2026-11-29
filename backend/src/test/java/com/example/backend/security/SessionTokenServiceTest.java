package com.example.backend.security;

import com.example.backend.common.BusinessException;
import com.example.backend.common.ErrorCode;
import com.example.backend.common.SessionStatus;
import com.example.backend.entity.UserSession;
import com.example.backend.mapper.UserSessionMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SessionTokenServiceTest {

    private UserSessionMapper sessionMapper;
    private SessionValidator sessionValidator;
    private SessionTokenService service;

    @BeforeEach
    void setUp() {
        sessionMapper = mock(UserSessionMapper.class);
        sessionValidator = mock(SessionValidator.class);
        JwtProperties properties = new JwtProperties();
        properties.setSecret("0123456789abcdef0123456789abcdef");
        properties.setIssuer("bilibili-backend");
        properties.setRefreshExpireSeconds(86400);
        service = new SessionTokenService(sessionMapper, properties, sessionValidator);
    }

    @Test
    void create_shouldStoreOnlyRefreshTokenHash() {
        ArgumentCaptor<UserSession> captor = ArgumentCaptor.forClass(UserSession.class);

        SessionTokenService.CreatedSession created = service.create(9L, ClientInfo.unknown());

        verify(sessionMapper).insert(captor.capture());
        UserSession stored = captor.getValue();
        assertThat(stored.getUserId()).isEqualTo(9L);
        assertThat(stored.getSessionId()).isEqualTo(created.sessionId());
        assertThat(stored.getStatus()).isEqualTo(SessionStatus.ACTIVE.name());
        assertThat(stored.getRefreshTokenHash())
                .hasSize(64)
                .isEqualTo(TokenHasher.sha256(created.refreshToken()))
                .isNotEqualTo(created.refreshToken());
    }

    @Test
    void rotate_shouldIssueNewRefreshTokenAndKeepPreviousHash() {
        UserSession session = session("s-1", 2L, TokenHasher.sha256("old-token"), LocalDateTime.now().plusDays(1));
        when(sessionMapper.selectOne(any())).thenReturn(session);

        SessionTokenService.RotatedSession rotated = service.rotate("old-token");

        assertThat(rotated.sessionId()).isEqualTo("s-1");
        assertThat(rotated.refreshToken()).isNotEqualTo("old-token");
        assertThat(session.getPreviousRefreshTokenHash()).isEqualTo(TokenHasher.sha256("old-token"));
        assertThat(session.getRefreshTokenHash()).isEqualTo(TokenHasher.sha256(rotated.refreshToken()));
        verify(sessionMapper).updateById(session);
    }

    @Test
    void rotate_replayedTokenShouldRevokeSession() {
        UserSession replayed = session("s-2", 2L, TokenHasher.sha256("new-token"), LocalDateTime.now().plusDays(1));
        when(sessionMapper.selectOne(any())).thenReturn(null, replayed);

        assertThatThrownBy(() -> service.rotate("old-token"))
                .isInstanceOf(BusinessException.class)
                .satisfies(error -> assertThat(((BusinessException) error).getErrorCode())
                        .isEqualTo(ErrorCode.UNAUTHORIZED));

        assertThat(replayed.getStatus()).isEqualTo(SessionStatus.REVOKED.name());
        verify(sessionMapper).updateById(replayed);
    }

    @Test
    void rotate_expiredSessionShouldBeRejected() {
        UserSession expired = session("s-3", 2L, TokenHasher.sha256("token"), LocalDateTime.now().minusMinutes(1));
        when(sessionMapper.selectOne(any())).thenReturn(expired);

        assertThatThrownBy(() -> service.rotate("token"))
                .isInstanceOf(BusinessException.class);

        assertThat(expired.getStatus()).isEqualTo(SessionStatus.REVOKED.name());
        verify(sessionMapper).updateById(expired);
    }

    private UserSession session(String sessionId, long userId, String hash, LocalDateTime expiresAt) {
        UserSession session = new UserSession();
        session.setId(1L);
        session.setSessionId(sessionId);
        session.setUserId(userId);
        session.setRefreshTokenHash(hash);
        session.setStatus(SessionStatus.ACTIVE.name());
        session.setLoginAt(LocalDateTime.now().minusHours(1));
        session.setLastActiveAt(LocalDateTime.now());
        session.setExpiresAt(expiresAt);
        return session;
    }
}
