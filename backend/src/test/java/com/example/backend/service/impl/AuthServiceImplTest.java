package com.example.backend.service.impl;

import com.example.backend.common.BusinessException;
import com.example.backend.common.ErrorCode;
import com.example.backend.common.SensitiveWordChecker;
import com.example.backend.dto.LoginRequest;
import com.example.backend.dto.RegisterRequest;
import com.example.backend.entity.User;
import com.example.backend.mapper.UserMapper;
import com.example.backend.security.ClientInfo;
import com.example.backend.security.JwtProperties;
import com.example.backend.security.JwtService;
import com.example.backend.security.SessionTokenService;
import com.example.backend.security.TokenBlacklistService;
import com.example.backend.service.AuthSessionResult;
import com.example.backend.service.UserFavoriteFolderService;
import com.example.backend.vo.AuthTokenVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.time.LocalDateTime;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AuthServiceImplTest {

    private static final String SECRET = "0123456789abcdef0123456789abcdef";

    private UserMapper userMapper;
    private BCryptPasswordEncoder passwordEncoder;
    private JwtService jwtService;
    private JwtProperties jwtProperties;
    private SessionTokenService sessionTokenService;
    private TokenBlacklistService tokenBlacklistService;
    private UserFavoriteFolderService favoriteFolderService;
    private AuthServiceImpl authService;

    @BeforeEach
    void setUp() {
        userMapper = mock(UserMapper.class);
        passwordEncoder = new BCryptPasswordEncoder(4);
        jwtProperties = new JwtProperties();
        jwtProperties.setSecret(SECRET);
        jwtProperties.setIssuer("bilibili-backend");
        jwtProperties.setExpireSeconds(86400);
        jwtService = new JwtService(jwtProperties);
        sessionTokenService = mock(SessionTokenService.class);
        when(sessionTokenService.create(anyLong(), any(ClientInfo.class)))
                .thenAnswer(invocation -> new SessionTokenService.CreatedSession(
                        "session-" + invocation.getArgument(0), "refresh-token",
                        java.time.LocalDateTime.now().plusDays(7)));
        tokenBlacklistService = mock(TokenBlacklistService.class);
        favoriteFolderService = mock(UserFavoriteFolderService.class);
        authService = new AuthServiceImpl(userMapper, passwordEncoder, jwtService, jwtProperties,
                sessionTokenService, tokenBlacklistService, new SensitiveWordChecker(), favoriteFolderService);
    }

    @Test
    void register_shouldNormalizeUsernameAndHashPassword() {
        AtomicReference<User> inserted = new AtomicReference<>();
        when(userMapper.selectCount(any())).thenReturn(0L);
        when(userMapper.insert(any(User.class))).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            user.setId(7L);
            inserted.set(user);
            return 1;
        });
        when(userMapper.selectById(7L)).thenAnswer(invocation -> {
            User user = inserted.get();
            user.setCreatedAt(LocalDateTime.of(2026, 11, 28, 22, 0));
            return user;
        });

        AuthSessionResult result = authService.register(new RegisterRequest("Alice_01", "abc12345", null));

        User saved = inserted.get();
        assertThat(saved.getUsername()).isEqualTo("Alice_01");
        assertThat(saved.getUsernameNormalized()).isEqualTo("alice_01");
        assertThat(saved.getPasswordHash()).startsWith("$2").isNotEqualTo("abc12345");
        assertThat(passwordEncoder.matches("abc12345", saved.getPasswordHash())).isTrue();
        assertThat(saved.getNickname()).isEqualTo("Alice_01");
        assertThat(saved.getNicknameNormalized()).isEqualTo("alice_01");
        assertThat(jwtService.parseUserId(result.token())).isEqualTo(7L);
        assertThat(result.expiresIn()).isEqualTo(86400);
        assertThat(result.user().id()).isEqualTo("7");
        assertThat(saved.getRole()).isEqualTo("USER");
        assertThat(saved.getStatus()).isEqualTo("ACTIVE");
        assertThat(result.user().role()).isEqualTo("USER");
        verify(favoriteFolderService).ensureDefaultFolder(7L);
    }

    @Test
    void login_shouldRejectBannedUser() {
        User banned = sampleUser(3L, "alice_01", passwordEncoder.encode("abc12345"));
        banned.setStatus("BANNED");
        when(userMapper.selectOne(any())).thenReturn(banned);

        BusinessException exception = exceptionOf(() ->
                authService.login(new LoginRequest("alice_01", "abc12345")));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.FORBIDDEN);
        assertThat(exception.getMessage()).contains("封禁");
    }

    @Test
    void register_shouldKeepProvidedNickname() {
        AtomicReference<User> inserted = new AtomicReference<>();
        when(userMapper.selectCount(any())).thenReturn(0L);
        when(userMapper.insert(any(User.class))).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            user.setId(8L);
            inserted.set(user);
            return 1;
        });
        when(userMapper.selectById(8L)).thenAnswer(invocation -> {
            User user = inserted.get();
            user.setCreatedAt(LocalDateTime.of(2026, 11, 28, 22, 0));
            return user;
        });

        AuthSessionResult result = authService.register(new RegisterRequest("alice_01", "abc12345", " 爱丽丝 "));

        assertThat(result.user().nickname()).isEqualTo("爱丽丝");
    }

    @Test
    void register_shouldRejectExistingUsername() {
        when(userMapper.selectCount(any())).thenReturn(1L);

        BusinessException exception = exceptionOf(() ->
                authService.register(new RegisterRequest("Alice_01", "abc12345", null)));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.CONFLICT);
        assertThat(exception.getMessage()).isEqualTo("用户名已存在");
        verify(userMapper, never()).insert(any(User.class));
    }

    @Test
    void register_shouldConvertDuplicateKeyToConflict() {
        when(userMapper.selectCount(any())).thenReturn(0L);
        when(userMapper.insert(any(User.class))).thenThrow(new DuplicateKeyException("uk_user_username_normalized"));

        BusinessException exception = exceptionOf(() ->
                authService.register(new RegisterRequest("alice_01", "abc12345", null)));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.CONFLICT);
        assertThat(exception.getMessage()).isEqualTo("用户名已存在");
    }

    @ParameterizedTest
    @ValueSource(strings = {"1abc", "ab", "abc-def", "abc def", "a23456789012345678901"})
    void register_shouldRejectInvalidUsername(String username) {
        BusinessException exception = exceptionOf(() ->
                authService.register(new RegisterRequest(username, "abc12345", null)));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.BAD_REQUEST);
    }

    @Test
    void register_shouldTruncateDefaultNicknameTo16CodePoints() {
        AtomicReference<User> inserted = new AtomicReference<>();
        when(userMapper.selectCount(any())).thenReturn(0L);
        when(userMapper.insert(any(User.class))).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            user.setId(11L);
            inserted.set(user);
            return 1;
        });
        when(userMapper.selectById(11L)).thenAnswer(invocation -> inserted.get());

        AuthSessionResult result = authService.register(
                new RegisterRequest("abcdefghijklmnopqr", "abc12345", null));

        assertThat(inserted.get().getNickname()).isEqualTo("abcdefghijklmnop");
        assertThat(result.user().nickname()).isEqualTo("abcdefghijklmnop");
    }

    @Test
    void register_shouldTrimProvidedNicknameAndStoreNormalizedValue() {
        AtomicReference<User> inserted = new AtomicReference<>();
        when(userMapper.selectCount(any())).thenReturn(0L);
        when(userMapper.insert(any(User.class))).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            user.setId(12L);
            inserted.set(user);
            return 1;
        });
        when(userMapper.selectById(12L)).thenAnswer(invocation -> inserted.get());

        authService.register(new RegisterRequest("alice_01", "abc12345", "  ＡＢＣ  "));

        assertThat(inserted.get().getNickname()).isEqualTo("ＡＢＣ");
        assertThat(inserted.get().getNicknameNormalized()).isEqualTo("abc");
    }

    @ParameterizedTest
    @ValueSource(strings = {"a", "abcdefghijklmnopq"})
    void register_shouldRejectNicknameOutside2To16CodePoints(String nickname) {
        BusinessException exception = exceptionOf(() ->
                authService.register(new RegisterRequest("alice_01", "abc12345", nickname)));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.BAD_REQUEST);
        verify(userMapper, never()).insert(any(User.class));
    }

    @Test
    void register_shouldRejectSensitiveNickname() {
        BusinessException exception = exceptionOf(() ->
                authService.register(new RegisterRequest("alice_01", "abc12345", "BadWord")));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.NICKNAME_SENSITIVE);
        verify(userMapper, never()).insert(any(User.class));
    }

    @Test
    void register_shouldRejectTakenNickname() {
        when(userMapper.selectCount(any())).thenReturn(0L, 1L);

        BusinessException exception = exceptionOf(() ->
                authService.register(new RegisterRequest("alice_01", "abc12345", "爱丽丝")));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.NICKNAME_TAKEN);
        verify(userMapper, never()).insert(any(User.class));
    }

    @Test
    void register_shouldConvertNicknameDuplicateKeyToConflict() {
        when(userMapper.selectCount(any())).thenReturn(0L);
        when(userMapper.insert(any(User.class)))
                .thenThrow(new DuplicateKeyException("uk_user_nickname_normalized"));

        BusinessException exception = exceptionOf(() ->
                authService.register(new RegisterRequest("alice_01", "abc12345", "爱丽丝")));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.NICKNAME_TAKEN);
    }

    @ParameterizedTest
    @ValueSource(strings = {"a1b2c3", "abcdefgh", "12345678", "abc 12345", "密码密码密码密码密码1"})
    void register_shouldRejectInvalidPassword(String password) {
        BusinessException exception = exceptionOf(() ->
                authService.register(new RegisterRequest("alice_01", password, null)));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.BAD_REQUEST);
    }

    @Test
    void login_shouldReturnTokenForCorrectCredentials() {
        when(userMapper.selectOne(any())).thenReturn(
                sampleUser(3L, "alice_01", passwordEncoder.encode("abc12345")));

        AuthSessionResult result = authService.login(new LoginRequest("Alice_01", "abc12345"));

        assertThat(jwtService.parseUserId(result.token())).isEqualTo(3L);
        assertThat(result.user().username()).isEqualTo("alice_01");
    }

    @Test
    void login_shouldReturnSameErrorForUnknownUserAndWrongPassword() {
        when(userMapper.selectOne(any())).thenReturn(null);
        BusinessException unknown = exceptionOf(() ->
                authService.login(new LoginRequest("nobody", "abc12345")));

        when(userMapper.selectOne(any())).thenReturn(
                sampleUser(3L, "alice_01", passwordEncoder.encode("abc12345")));
        BusinessException wrongPassword = exceptionOf(() ->
                authService.login(new LoginRequest("alice_01", "wrong12345")));

        assertThat(unknown.getErrorCode()).isEqualTo(ErrorCode.UNAUTHORIZED);
        assertThat(wrongPassword.getErrorCode()).isEqualTo(ErrorCode.UNAUTHORIZED);
        assertThat(unknown.getMessage()).isEqualTo(wrongPassword.getMessage()).isEqualTo("用户名或密码错误");
    }

    @Test
    void login_shouldRejectOversizedPasswordBeforeQuerying() {
        String oversized = "a1".repeat(1000);

        BusinessException exception = exceptionOf(() ->
                authService.login(new LoginRequest("alice_01", oversized)));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.UNAUTHORIZED);
        assertThat(exception.getMessage()).isEqualTo("用户名或密码错误");
        verify(userMapper, never()).selectOne(any());
    }

    @Test
    void login_shouldRejectDeletedUser() {
        User deleted = sampleUser(3L, "alice_01", passwordEncoder.encode("abc12345"));
        deleted.setIsDeleted(1);
        when(userMapper.selectOne(any())).thenReturn(deleted);

        BusinessException exception = exceptionOf(() ->
                authService.login(new LoginRequest("alice_01", "abc12345")));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.UNAUTHORIZED);
        assertThat(exception.getMessage()).isEqualTo("用户名或密码错误");
    }

    @Test
    void currentUser_shouldRejectMissingUser() {
        when(userMapper.selectById(99L)).thenReturn(null);

        BusinessException exception = exceptionOf(() -> authService.currentUser(99L));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.UNAUTHORIZED);
    }

    @Test
    void currentUser_shouldReturnPublicFieldsOnly() {
        when(userMapper.selectById(3L)).thenReturn(sampleUser(3L, "alice_01", "hash"));

        assertThat(authService.currentUser(3L).id()).isEqualTo("3");
    }

    private User sampleUser(long id, String username, String passwordHash) {
        User user = new User();
        user.setId(id);
        user.setUsername(username);
        user.setUsernameNormalized(username);
        user.setPasswordHash(passwordHash);
        user.setNickname(username);
        user.setIsDeleted(0);
        user.setCreatedAt(LocalDateTime.of(2026, 11, 28, 22, 0));
        return user;
    }

    private BusinessException exceptionOf(Runnable action) {
        try {
            action.run();
        } catch (BusinessException exception) {
            return exception;
        }
        throw new AssertionError("预期抛出 BusinessException");
    }
}
