package com.example.backend.security;

import com.example.backend.common.UserRole;
import com.example.backend.common.UserStatus;
import com.example.backend.entity.User;
import com.example.backend.mapper.UserMapper;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * 解析 Bearer Access Token 并建立认证上下文。
 * 依次校验：签名/签发方/有效期/Token 类型 → jti 黑名单 → 会话有效 → 用户状态与角色。
 * 解析失败时匿名放行，由受保护接口的授权规则决定是否返回 401。
 */
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtService jwtService;
    private final UserMapper userMapper;
    private final SessionValidator sessionValidator;
    private final TokenBlacklistService tokenBlacklistService;

    public JwtAuthenticationFilter(JwtService jwtService,
                                   UserMapper userMapper,
                                   SessionValidator sessionValidator,
                                   TokenBlacklistService tokenBlacklistService) {
        this.jwtService = jwtService;
        this.userMapper = userMapper;
        this.sessionValidator = sessionValidator;
        this.tokenBlacklistService = tokenBlacklistService;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header != null && header.regionMatches(true, 0, BEARER_PREFIX, 0, BEARER_PREFIX.length())
                && SecurityContextHolder.getContext().getAuthentication() == null) {
            String token = header.substring(BEARER_PREFIX.length()).trim();
            if (!token.isEmpty()) {
                authenticate(token);
            }
        }
        filterChain.doFilter(request, response);
    }

    private void authenticate(String token) {
        try {
            JwtService.ParsedAccessToken parsed = jwtService.parseAccessToken(token);
            if (tokenBlacklistService.isRevoked(parsed.jti())) {
                SecurityContextHolder.clearContext();
                return;
            }
            if (!sessionValidator.isActive(parsed.sessionId())) {
                SecurityContextHolder.clearContext();
                return;
            }
            User user = userMapper.selectById(parsed.userId());
            if (user == null) {
                SecurityContextHolder.clearContext();
                return;
            }
            // 账号状态每次请求都从数据库读取：封禁后旧 Token 立即失效，不能绕过状态检查
            if (UserStatus.BANNED.name().equals(user.getStatus())) {
                SecurityContextHolder.clearContext();
                return;
            }
            List<SimpleGrantedAuthority> authorities = new ArrayList<>();
            authorities.add(new SimpleGrantedAuthority("ROLE_USER"));
            // 角色每次请求都从数据库读取，角色被降级后旧 Token 立即失效
            if (UserRole.SUPER_ADMIN.name().equals(user.getRole())) {
                authorities.add(new SimpleGrantedAuthority("ROLE_ADMIN"));
                authorities.add(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN"));
            } else if (UserRole.ADMIN.name().equals(user.getRole())) {
                authorities.add(new SimpleGrantedAuthority("ROLE_ADMIN"));
            }
            UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                    Long.toString(parsed.userId()), null, authorities);
            authentication.setDetails(new AuthenticatedSession(parsed.userId(), parsed.sessionId(), parsed.jti()));
            SecurityContextHolder.getContext().setAuthentication(authentication);
        } catch (JwtException | IllegalArgumentException exception) {
            SecurityContextHolder.clearContext();
        }
    }
}
