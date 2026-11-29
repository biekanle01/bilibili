package com.example.backend.service.impl;

import com.example.backend.common.BusinessException;
import com.example.backend.common.ErrorCode;
import com.example.backend.dto.ChangePasswordRequest;
import com.example.backend.dto.PasswordResetConfirmRequest;
import com.example.backend.dto.PasswordResetRequest;
import com.example.backend.entity.PasswordResetToken;
import com.example.backend.entity.User;
import com.example.backend.mapper.PasswordResetTokenMapper;
import com.example.backend.mapper.UserMapper;
import com.example.backend.security.ClientInfo;
import com.example.backend.security.InMemoryRateLimiter;
import com.example.backend.security.JwtProperties;
import com.example.backend.security.JwtService;
import com.example.backend.security.PasswordResetProperties;
import com.example.backend.security.SessionTokenService;
import com.example.backend.service.AuthSessionResult;
import com.example.backend.service.PasswordResetNotifier;
import com.example.backend.vo.PasswordResetRequestVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PasswordServiceImplTest {

    private UserMapper userMapper;
    private PasswordResetTokenMapper resetTokenMapper;
    private SessionTokenService sessionTokenService;
    private InMemoryRateLimiter rateLimiter;
    private PasswordResetNotifier notifier;
    private BCryptPasswordEncoder passwordEncoder;
    private PasswordServiceImpl service;

    @BeforeEach
    void setUp() {
        userMapper = mock(UserMapper.class);
        resetTokenMapper = mock(PasswordResetTokenMapper.class);
        sessionTokenService = mock(SessionTokenService.class);
        rateLimiter = mock(InMemoryRateLimiter.class);
        notifier = mock(PasswordResetNotifier.class);
        passwordEncoder = new BCryptPasswordEncoder(4);

        JwtProperties jwtProperties = new JwtProperties();
        jwtProperties.setSecret("0123456789abcdef0123456789abcdef");
        jwtProperties.setIssuer("bilibili-backend");
        service = new PasswordServiceImpl(userMapper, passwordEncoder, resetTokenMapper,
                sessionTokenService, new JwtService(jwtProperties), jwtProperties,
                new PasswordResetProperties(), notifier, rateLimiter);
    }

    @Test
    void changePassword_wrongCurrentPasswordShouldBeRejected() {
        when(userMapper.selectById(1L)).thenReturn(user(1L, passwordEncoder.encode("abc12345")));

        assertThatThrownBy(() -> service.changePassword(1L, ClientInfo.unknown(),
                new ChangePasswordRequest("wrong12345", "newpass123")))
                .isInstanceOf(BusinessException.class)
                .satisfies(error -> assertThat(((BusinessException) error).getErrorCode())
                        .isEqualTo(ErrorCode.PASSWORD_INCORRECT));

        verify(userMapper, never()).updatePassword(anyLong(), anyString());
    }

    @Test
    void changePassword_successShouldRevokeAllSessionsAndRebuildCurrent() {
        when(userMapper.selectById(1L)).thenReturn(user(1L, passwordEncoder.encode("abc12345")));
        when(sessionTokenService.create(anyLong(), any(ClientInfo.class)))
                .thenReturn(new SessionTokenService.CreatedSession("s-new", "refresh-new",
                        LocalDateTime.now().plusDays(7)));

        AuthSessionResult result = service.changePassword(1L, ClientInfo.unknown(),
                new ChangePasswordRequest("abc12345", "newpass123"));

        verify(userMapper).updatePassword(anyLong(), anyString());
        verify(sessionTokenService).revokeAll(1L);
        verify(sessionTokenService).create(anyLong(), any(ClientInfo.class));
        assertThat(result.token()).isNotBlank();
        assertThat(result.refreshToken()).isEqualTo("refresh-new");
    }

    @Test
    void changePassword_samePasswordShouldBeRejected() {
        when(userMapper.selectById(1L)).thenReturn(user(1L, passwordEncoder.encode("abc12345")));

        assertThatThrownBy(() -> service.changePassword(1L, ClientInfo.unknown(),
                new ChangePasswordRequest("abc12345", "abc12345")))
                .isInstanceOf(BusinessException.class)
                .satisfies(error -> assertThat(((BusinessException) error).getErrorCode())
                        .isEqualTo(ErrorCode.BAD_REQUEST));
        verify(userMapper, never()).updatePassword(anyLong(), anyString());
    }

    @Test
    void confirmReset_invalidOrExpiredTokenShouldBeRejected() {
        when(rateLimiter.tryAcquire(anyString(), anyInt(), anyLong())).thenReturn(true);
        when(resetTokenMapper.selectOne(any())).thenReturn(null);

        assertThatThrownBy(() -> service.confirmReset(
                new PasswordResetConfirmRequest("bad-token", "newpass123"), "127.0.0.1"))
                .isInstanceOf(BusinessException.class)
                .satisfies(error -> assertThat(((BusinessException) error).getErrorCode())
                        .isEqualTo(ErrorCode.PASSWORD_RESET_TOKEN_INVALID));

        verify(userMapper, never()).updatePassword(anyLong(), anyString());
    }

    @Test
    void requestReset_shouldNotRevealUnknownAccount() {
        when(rateLimiter.tryAcquire(anyString(), anyInt(), anyLong())).thenReturn(true);
        when(userMapper.selectOne(any())).thenReturn(null);
        when(notifier.isDeliveryAvailable()).thenReturn(false);

        PasswordResetRequestVO result = service.requestReset(
                new PasswordResetRequest("nobody"), "127.0.0.1");

        assertThat(result.deliveryAvailable()).isFalse();
        verify(resetTokenMapper, never()).insert(any(PasswordResetToken.class));
    }

    private User user(long id, String hash) {
        User user = new User();
        user.setId(id);
        user.setUsername("alice_01");
        user.setNickname("爱丽丝");
        user.setPasswordHash(hash);
        user.setRole("USER");
        user.setIsDeleted(0);
        return user;
    }
}
