package com.example.backend.security;

import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTest {

    private static final String SECRET = "0123456789abcdef0123456789abcdef";
    private static final String ISSUER = "bilibili-backend";

    private final JwtService jwtService = new JwtService(properties(SECRET, ISSUER, 3600));

    @Test
    void generateToken_shouldCarryUserIdAsSubject() {
        String token = jwtService.generateToken(42L);

        assertThat(jwtService.parseUserId(token)).isEqualTo(42L);
    }

    @Test
    void parseUserId_shouldRejectExpiredToken() {
        String expired = Jwts.builder()
                .subject("42")
                .issuer(ISSUER)
                .issuedAt(Date.from(Instant.now().minusSeconds(120)))
                .expiration(Date.from(Instant.now().minusSeconds(60)))
                .signWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8)), Jwts.SIG.HS256)
                .compact();

        assertThatThrownBy(() -> jwtService.parseUserId(expired)).isInstanceOf(JwtException.class);
    }

    @Test
    void parseUserId_shouldRejectTamperedSignature() {
        String token = jwtService.generateToken(1L) + "x";

        assertThatThrownBy(() -> jwtService.parseUserId(token)).isInstanceOf(JwtException.class);
    }

    @Test
    void parseUserId_shouldRejectTokenSignedByOtherSecret() {
        JwtService other = new JwtService(properties("abcdef0123456789abcdef0123456789", ISSUER, 3600));

        assertThatThrownBy(() -> jwtService.parseUserId(other.generateToken(1L)))
                .isInstanceOf(JwtException.class);
    }

    @Test
    void parseUserId_shouldRejectUnexpectedIssuer() {
        JwtService other = new JwtService(properties(SECRET, "other-issuer", 3600));

        assertThatThrownBy(() -> jwtService.parseUserId(other.generateToken(1L)))
                .isInstanceOf(JwtException.class);
    }

    @Test
    void parseUserId_shouldRejectNonNumericSubject() {
        String token = Jwts.builder()
                .subject("abc")
                .issuer(ISSUER)
                .issuedAt(Date.from(Instant.now()))
                .expiration(Date.from(Instant.now().plusSeconds(60)))
                .signWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8)), Jwts.SIG.HS256)
                .compact();

        assertThatThrownBy(() -> jwtService.parseUserId(token)).isInstanceOf(JwtException.class);
    }

    private JwtProperties properties(String secret, String issuer, long expireSeconds) {
        JwtProperties properties = new JwtProperties();
        properties.setSecret(secret);
        properties.setIssuer(issuer);
        properties.setExpireSeconds(expireSeconds);
        return properties;
    }
}
