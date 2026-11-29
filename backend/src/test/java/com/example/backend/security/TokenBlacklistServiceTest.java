package com.example.backend.security;

import com.example.backend.entity.TokenBlacklistEntry;
import com.example.backend.mapper.TokenBlacklistMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TokenBlacklistServiceTest {

    private TokenBlacklistMapper mapper;
    private TokenBlacklistService service;

    @BeforeEach
    void setUp() {
        mapper = mock(TokenBlacklistMapper.class);
        service = new TokenBlacklistService(mapper);
    }

    @Test
    void revoke_shouldPersistAndImmediatelyRejectToken() {
        service.revoke("jti-1", 5L, "session-1", LocalDateTime.now().plusMinutes(10));

        assertThat(service.isRevoked("jti-1")).isTrue();
        verify(mapper).insert(any(TokenBlacklistEntry.class));
    }

    @Test
    void revoke_shouldIgnoreAlreadyExpiredToken() {
        service.revoke("jti-expired", 5L, "session-1", LocalDateTime.now().minusSeconds(1));

        assertThat(service.isRevoked("jti-expired")).isFalse();
        verify(mapper, org.mockito.Mockito.never()).insert(any(TokenBlacklistEntry.class));
    }

    @Test
    void isRevoked_shouldFallbackToDatabaseAndCacheResult() {
        TokenBlacklistEntry entry = new TokenBlacklistEntry();
        entry.setJti("jti-db");
        entry.setExpiresAt(LocalDateTime.now().plusMinutes(5));
        when(mapper.selectOne(any())).thenReturn(entry);

        assertThat(service.isRevoked("jti-db")).isTrue();
        assertThat(service.isRevoked("jti-db")).isTrue();
        // 第二次命中缓存，不再查询数据库
        verify(mapper, org.mockito.Mockito.times(1)).selectOne(any());
    }
}
