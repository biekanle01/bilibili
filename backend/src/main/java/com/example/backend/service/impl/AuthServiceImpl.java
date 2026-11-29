package com.example.backend.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.backend.common.BusinessException;
import com.example.backend.common.ErrorCode;
import com.example.backend.common.ProfileValidation;
import com.example.backend.common.SensitiveWordChecker;
import com.example.backend.common.UserRole;
import com.example.backend.common.UserStatus;
import com.example.backend.dto.LoginRequest;
import com.example.backend.dto.RegisterRequest;
import com.example.backend.entity.User;
import com.example.backend.mapper.UserMapper;
import com.example.backend.security.ClientInfo;
import com.example.backend.security.JwtProperties;
import com.example.backend.security.JwtService;
import com.example.backend.security.SessionTokenService;
import com.example.backend.security.TokenBlacklistService;
import com.example.backend.service.AuthService;
import com.example.backend.service.AuthSessionResult;
import com.example.backend.service.UserFavoriteFolderService;
import com.example.backend.vo.AuthTokenVO;
import com.example.backend.vo.UserVO;
import io.jsonwebtoken.JwtException;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * 账号认证实现：用户名规范化 + BCrypt + 双 Token（短 Access / 长 Refresh 会话）。
 */
@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private static final Pattern USERNAME_PATTERN = Pattern.compile("^[A-Za-z][A-Za-z0-9_]{3,19}$");
    private static final Pattern PASSWORD_PATTERN = Pattern.compile("^(?=.*[A-Za-z])(?=.*\\d)[\\x21-\\x7E]{8,32}$");
    private static final String LOGIN_FAILED = "用户名或密码错误";
    private static final String UNAUTHORIZED_MESSAGE = "未登录或登录已过期";
    private static final String SESSION_EXPIRED = "登录状态已失效，请重新登录";
    private static final String ACCOUNT_BANNED = "账号已被封禁，如有疑问请联系管理员";
    private static final String USERNAME_EXISTS = "用户名已存在";
    private static final String NICKNAME_EXISTS = "nickname: 昵称已被占用";
    private static final String NICKNAME_SENSITIVE = "nickname: 昵称包含敏感词";

    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final JwtProperties jwtProperties;
    private final SessionTokenService sessionTokenService;
    private final TokenBlacklistService tokenBlacklistService;
    private final SensitiveWordChecker sensitiveWordChecker;
    private final UserFavoriteFolderService favoriteFolderService;

    /**
     * 兼容无设备信息调用（例如内部任务）；真实请求应传入 ClientInfo。
     */
    public AuthSessionResult register(RegisterRequest request) {
        return register(request, ClientInfo.unknown());
    }

    public AuthSessionResult login(LoginRequest request) {
        return login(request, ClientInfo.unknown());
    }

    @Override
    @Transactional
    public AuthSessionResult register(RegisterRequest request, ClientInfo client) {        String username = validateUsername(request.username());
        validatePassword(request.password());
        String normalized = normalize(username);

        Long existing = userMapper.selectCount(Wrappers.<User>lambdaQuery()
                .eq(User::getUsernameNormalized, normalized));
        if (existing != null && existing > 0) {
            throw new BusinessException(ErrorCode.CONFLICT, USERNAME_EXISTS);
        }

        User user = new User();
        user.setUsername(username);
        user.setUsernameNormalized(normalized);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        String nickname = resolveNickname(request.nickname(), username);
        String nicknameNormalized = ProfileValidation.requireValidNormalized(nickname);
        if (sensitiveWordChecker.contains(nicknameNormalized)) {
            throw new BusinessException(ErrorCode.NICKNAME_SENSITIVE, NICKNAME_SENSITIVE);
        }
        Long nicknameExisting = userMapper.selectCount(Wrappers.<User>lambdaQuery()
                .eq(User::getNicknameNormalized, nicknameNormalized));
        if (nicknameExisting != null && nicknameExisting > 0) {
            throw new BusinessException(ErrorCode.NICKNAME_TAKEN, NICKNAME_EXISTS);
        }
        user.setNickname(nickname);
        user.setNicknameNormalized(nicknameNormalized);
        user.setRole(UserRole.USER.name());
        user.setStatus(UserStatus.ACTIVE.name());
        user.setIsDeleted(0);
        user.setVersion(0);
        try {
            userMapper.insert(user);
        } catch (DuplicateKeyException exception) {
            if (isNicknameDuplicate(exception)) {
                throw new BusinessException(ErrorCode.NICKNAME_TAKEN, NICKNAME_EXISTS);
            }
            throw new BusinessException(ErrorCode.CONFLICT, USERNAME_EXISTS);
        }

        favoriteFolderService.ensureDefaultFolder(user.getId());

        User saved = userMapper.selectById(user.getId());
        return buildAuth(saved == null ? user : saved, client);
    }

    @Override
    public AuthSessionResult login(LoginRequest request, ClientInfo client) {
        if (request.password() == null || !PASSWORD_PATTERN.matcher(request.password()).matches()) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, LOGIN_FAILED);
        }
        String normalized = request.username().trim().toLowerCase(Locale.ROOT);
        User user = userMapper.selectOne(Wrappers.<User>lambdaQuery()
                .eq(User::getUsernameNormalized, normalized));
        if (user == null || (user.getIsDeleted() != null && user.getIsDeleted() != 0)) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, LOGIN_FAILED);
        }
        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, LOGIN_FAILED);
        }
        if (UserStatus.BANNED.name().equals(user.getStatus())) {
            throw new BusinessException(ErrorCode.FORBIDDEN, ACCOUNT_BANNED);
        }
        return buildAuth(user, client);
    }

    @Override
    @Transactional
    public AuthSessionResult refresh(String refreshToken) {
        SessionTokenService.RotatedSession rotated = sessionTokenService.rotate(refreshToken);
        User user = userMapper.selectById(rotated.userId());
        if (user == null || (user.getIsDeleted() != null && user.getIsDeleted() != 0)
                || UserStatus.BANNED.name().equals(user.getStatus())) {
            sessionTokenService.revoke(rotated.userId(), rotated.sessionId());
            throw new BusinessException(ErrorCode.UNAUTHORIZED, SESSION_EXPIRED);
        }
        JwtService.AccessToken accessToken = jwtService.generateAccessToken(user.getId(), rotated.sessionId());
        AuthTokenVO tokens = AuthTokenVO.of(accessToken.token(), accessToken.expiresIn(),
                jwtProperties.getRefreshExpireSeconds(), toVO(user));
        return new AuthSessionResult(tokens, rotated.refreshToken(), rotated.expiresAt());
    }

    @Override
    @Transactional
    public void logout(String accessToken, String refreshToken) {
        if (accessToken != null && !accessToken.isBlank()) {
            try {
                JwtService.ParsedAccessToken parsed = jwtService.parseAccessToken(accessToken);
                LocalDateTime expiresAt = LocalDateTime.ofInstant(parsed.expiresAt(), ZoneId.systemDefault());
                tokenBlacklistService.revoke(parsed.jti(), parsed.userId(), parsed.sessionId(), expiresAt);
                sessionTokenService.revoke(parsed.userId(), parsed.sessionId());
            } catch (JwtException | IllegalArgumentException ignored) {
                // Access Token 已过期：继续按 Refresh Token 撤销会话
            }
        }
        sessionTokenService.revokeByRefreshToken(refreshToken);
    }

    @Override
    public UserVO currentUser(long userId) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, UNAUTHORIZED_MESSAGE);
        }
        return toVO(user);
    }

    private String validateUsername(String rawUsername) {
        String username = rawUsername == null ? "" : rawUsername.trim();
        if (!USERNAME_PATTERN.matcher(username).matches()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "username: 用户名格式不正确");
        }
        return username;
    }

    private void validatePassword(String password) {
        if (password == null || !PASSWORD_PATTERN.matcher(password).matches()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "password: 密码需 8–32 位，且同时包含字母和数字");
        }
    }

    private String resolveNickname(String rawNickname, String username) {
        if (rawNickname == null || rawNickname.isBlank()) {
            return ProfileValidation.truncate(username, ProfileValidation.MAX_CODE_POINTS);
        }
        return ProfileValidation.requireValidNickname(rawNickname);
    }

    private boolean isNicknameDuplicate(DuplicateKeyException exception) {
        String message = exception.getMessage();
        return message != null && message.contains("uk_user_nickname_normalized");
    }

    private String normalize(String username) {
        return username.toLowerCase(Locale.ROOT);
    }

    private AuthSessionResult buildAuth(User user, ClientInfo client) {
        SessionTokenService.CreatedSession session = sessionTokenService.create(user.getId(), client);
        JwtService.AccessToken accessToken = jwtService.generateAccessToken(user.getId(), session.sessionId());
        AuthTokenVO tokens = AuthTokenVO.of(accessToken.token(), accessToken.expiresIn(),
                jwtProperties.getRefreshExpireSeconds(), toVO(user));
        return new AuthSessionResult(tokens, session.refreshToken(), session.expiresAt());
    }

    private UserVO toVO(User user) {
        return new UserVO(
                String.valueOf(user.getId()),
                user.getUsername(),
                user.getNickname(),
                user.getAvatarUrl(),
                user.getRole() == null ? UserRole.USER.name() : user.getRole(),
                user.getCreatedAt());
    }
}
