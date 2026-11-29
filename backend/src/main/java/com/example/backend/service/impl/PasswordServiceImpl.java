package com.example.backend.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.backend.common.BusinessException;
import com.example.backend.common.ErrorCode;
import com.example.backend.common.PasswordPolicy;
import com.example.backend.common.UserRole;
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
import com.example.backend.security.TokenHasher;
import com.example.backend.service.AuthSessionResult;
import com.example.backend.service.PasswordResetMessage;
import com.example.backend.service.PasswordResetNotifier;
import com.example.backend.service.PasswordService;
import com.example.backend.vo.AuthTokenVO;
import com.example.backend.vo.PasswordResetRequestVO;
import com.example.backend.vo.UserVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Locale;

/**
 * 密码修改与找回实现。
 *
 * <p>安全要点：当前密码校验、BCrypt 存储、统一密码策略、一次性摘要凭证、
 * 单次使用、过期与频率限制、成功后撤销全部会话、对账号是否存在保持统一响应。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PasswordServiceImpl implements PasswordService {

    private static final String USER_NOT_FOUND = "未登录或登录已过期";
    private static final String SAME_PASSWORD = "新密码不能与当前密码相同";

    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final PasswordResetTokenMapper resetTokenMapper;
    private final SessionTokenService sessionTokenService;
    private final JwtService jwtService;
    private final JwtProperties jwtProperties;
    private final PasswordResetProperties resetProperties;
    private final PasswordResetNotifier resetNotifier;
    private final InMemoryRateLimiter rateLimiter;

    @Override
    @Transactional
    public AuthSessionResult changePassword(long userId, ClientInfo client, ChangePasswordRequest request) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, USER_NOT_FOUND);
        }
        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new BusinessException(ErrorCode.PASSWORD_INCORRECT);
        }
        PasswordPolicy.requireValid(request.newPassword());
        if (passwordEncoder.matches(request.newPassword(), user.getPasswordHash())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, SAME_PASSWORD);
        }

        userMapper.updatePassword(userId, passwordEncoder.encode(request.newPassword()));
        // 修改密码后所有既有会话（含当前设备的旧 Refresh Token）全部失效
        sessionTokenService.revokeAll(userId);

        SessionTokenService.CreatedSession session = sessionTokenService.create(userId, client);
        JwtService.AccessToken accessToken = jwtService.generateAccessToken(userId, session.sessionId());
        AuthTokenVO tokens = AuthTokenVO.of(accessToken.token(), accessToken.expiresIn(),
                jwtProperties.getRefreshExpireSeconds(), toVO(user));
        return new AuthSessionResult(tokens, session.refreshToken(), session.expiresAt());
    }

    @Override
    @Transactional
    public PasswordResetRequestVO requestReset(PasswordResetRequest request, String ipAddress) {
        if (!rateLimiter.tryAcquire("reset:ip:" + ipAddress,
                resetProperties.getMaxRequestsPerIpPerWindow(), resetProperties.getRequestWindowSeconds())) {
            throw new BusinessException(ErrorCode.TOO_MANY_REQUESTS);
        }
        boolean deliveryAvailable = resetNotifier.isDeliveryAvailable();
        String normalized = request.username() == null ? "" : request.username().trim().toLowerCase(Locale.ROOT);
        User user = userMapper.selectOne(Wrappers.<User>lambdaQuery()
                .eq(User::getUsernameNormalized, normalized));
        if (user == null || (user.getIsDeleted() != null && user.getIsDeleted() != 0)) {
            // 不泄露账号是否存在
            return new PasswordResetRequestVO(deliveryAvailable);
        }

        LocalDateTime now = LocalDateTime.now();
        LocalDateTime cutoff = now.minusSeconds(resetProperties.getRequestWindowSeconds());
        Long recent = resetTokenMapper.selectCount(Wrappers.<PasswordResetToken>lambdaQuery()
                .eq(PasswordResetToken::getUserId, user.getId())
                .gt(PasswordResetToken::getCreatedAt, cutoff));
        if (recent != null && recent >= resetProperties.getMaxRequestsPerUserPerWindow()) {
            log.warn("密码重置请求过于频繁：userId={}", user.getId());
            return new PasswordResetRequestVO(deliveryAvailable);
        }

        // 旧凭证立即作废，避免多份有效凭证并存
        resetTokenMapper.update(null, Wrappers.<PasswordResetToken>lambdaUpdate()
                .eq(PasswordResetToken::getUserId, user.getId())
                .isNull(PasswordResetToken::getUsedAt)
                .set(PasswordResetToken::getUsedAt, now));

        String rawToken = TokenHasher.randomToken();
        PasswordResetToken token = new PasswordResetToken();
        token.setUserId(user.getId());
        token.setTokenHash(TokenHasher.sha256(rawToken));
        token.setExpiresAt(now.plusSeconds(resetProperties.getTokenTtlSeconds()));
        token.setIpAddress(ipAddress);
        resetTokenMapper.insert(token);

        resetNotifier.send(new PasswordResetMessage(user.getId(), user.getUsername(), rawToken,
                token.getExpiresAt()));
        return new PasswordResetRequestVO(deliveryAvailable);
    }

    @Override
    @Transactional
    public void confirmReset(PasswordResetConfirmRequest request, String ipAddress) {
        if (!rateLimiter.tryAcquire("reset:confirm:ip:" + ipAddress,
                resetProperties.getMaxConfirmAttemptsPerIp(), resetProperties.getConfirmWindowSeconds())) {
            throw new BusinessException(ErrorCode.TOO_MANY_REQUESTS);
        }
        PasswordPolicy.requireValid(request.newPassword());

        LocalDateTime now = LocalDateTime.now();
        PasswordResetToken token = resetTokenMapper.selectOne(Wrappers.<PasswordResetToken>lambdaQuery()
                .eq(PasswordResetToken::getTokenHash, TokenHasher.sha256(request.token()))
                .isNull(PasswordResetToken::getUsedAt)
                .gt(PasswordResetToken::getExpiresAt, now));
        if (token == null) {
            throw new BusinessException(ErrorCode.PASSWORD_RESET_TOKEN_INVALID);
        }

        // 条件更新保证凭证只能使用一次（并发下也只有一个请求成功）
        int marked = resetTokenMapper.update(null, Wrappers.<PasswordResetToken>lambdaUpdate()
                .eq(PasswordResetToken::getId, token.getId())
                .isNull(PasswordResetToken::getUsedAt)
                .gt(PasswordResetToken::getExpiresAt, now)
                .set(PasswordResetToken::getUsedAt, now));
        if (marked == 0) {
            throw new BusinessException(ErrorCode.PASSWORD_RESET_TOKEN_INVALID);
        }

        User user = userMapper.selectById(token.getUserId());
        if (user == null || (user.getIsDeleted() != null && user.getIsDeleted() != 0)) {
            throw new BusinessException(ErrorCode.PASSWORD_RESET_TOKEN_INVALID);
        }
        userMapper.updatePassword(user.getId(), passwordEncoder.encode(request.newPassword()));
        sessionTokenService.revokeAll(user.getId());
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
