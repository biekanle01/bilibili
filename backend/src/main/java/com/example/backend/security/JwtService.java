package com.example.backend.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

/**
 * Access Token 签发与校验。HS256，身份主体为 userId，并携带 jti、sid 与类型标识。
 * Refresh Token 为不透明随机串，由 {@link SessionTokenService} 管理，不在此签发。
 */
@Component
public class JwtService {

    public static final String CLAIM_TYPE = "typ";
    public static final String TYPE_ACCESS = "access";
    public static final String CLAIM_SESSION_ID = "sid";

    private final JwtProperties properties;
    private final SecretKey key;

    public JwtService(JwtProperties properties) {
        this.properties = properties;
        this.key = Keys.hmacShaKeyFor(properties.getSecret().getBytes(StandardCharsets.UTF_8));
    }

    /**
     * 签发 Access Token。
     */
    public AccessToken generateAccessToken(long userId, String sessionId) {
        Instant now = Instant.now();
        Instant expiresAt = now.plusSeconds(properties.getExpireSeconds());
        String jti = UUID.randomUUID().toString();
        String token = Jwts.builder()
                .subject(Long.toString(userId))
                .issuer(properties.getIssuer())
                .id(jti)
                .claim(CLAIM_SESSION_ID, sessionId)
                .claim(CLAIM_TYPE, TYPE_ACCESS)
                .issuedAt(Date.from(now))
                .expiration(Date.from(expiresAt))
                .signWith(key, Jwts.SIG.HS256)
                .compact();
        return new AccessToken(token, jti, sessionId, userId, properties.getExpireSeconds());
    }

    /**
     * 校验签名、签发方、有效期、Token 类型与必要声明；任何异常均视为未认证。
     * Refresh Token 或不带类型标识的旧版单 Token 都会被拒绝。
     */
    public ParsedAccessToken parseAccessToken(String token) {
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(key)
                    .requireIssuer(properties.getIssuer())
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
            String type = claims.get(CLAIM_TYPE, String.class);
            if (!TYPE_ACCESS.equals(type)) {
                throw new JwtException("Token 类型非法");
            }
            String sessionId = claims.get(CLAIM_SESSION_ID, String.class);
            if (sessionId == null || sessionId.isBlank()) {
                throw new JwtException("Token 缺少会话标识");
            }
            String jti = claims.getId();
            if (jti == null || jti.isBlank()) {
                throw new JwtException("Token 缺少唯一标识");
            }
            long userId = Long.parseLong(claims.getSubject());
            Instant expiresAt = claims.getExpiration() == null
                    ? Instant.EPOCH
                    : claims.getExpiration().toInstant();
            return new ParsedAccessToken(userId, sessionId, jti, expiresAt);
        } catch (NumberFormatException exception) {
            throw new JwtException("JWT 主体格式非法", exception);
        }
    }

    /**
     * 兼容旧调用：签发带随机会话标识的 Access Token。仅用于测试或过渡期，
     * 实际登录必须通过 {@link SessionTokenService} 建立真实会话。
     */
    public String generateToken(long userId) {
        return generateAccessToken(userId, UUID.randomUUID().toString()).token();
    }

    /**
     * 兼容旧调用：解析 Access Token 并返回 userId。
     */
    public long parseUserId(String token) {
        return parseAccessToken(token).userId();
    }

    public record AccessToken(String token, String jti, String sessionId, long userId, long expiresIn) {
    }

    public record ParsedAccessToken(long userId, String sessionId, String jti, Instant expiresAt) {
    }
}
