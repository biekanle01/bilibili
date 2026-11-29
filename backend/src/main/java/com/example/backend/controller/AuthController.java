package com.example.backend.controller;

import com.example.backend.common.ApiResponse;
import com.example.backend.common.BusinessException;
import com.example.backend.common.ErrorCode;
import com.example.backend.dto.LoginRequest;
import com.example.backend.dto.RegisterRequest;
import com.example.backend.security.AuthCookieService;
import com.example.backend.security.ClientInfoResolver;
import com.example.backend.service.AuthService;
import com.example.backend.service.AuthSessionResult;
import com.example.backend.vo.AuthTokenVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 注册、登录、刷新与登出接口。
 * Access Token 通过响应体下发；Refresh Token 通过 HttpOnly Cookie 下发，前端脚本不可读取。
 */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@Tag(name = "auth", description = "账号注册、登录与令牌刷新")
public class AuthController {

    private static final String BEARER_PREFIX = "Bearer ";

    private final AuthService authService;
    private final AuthCookieService authCookieService;

    @PostMapping("/register")
    @Operation(operationId = "register", summary = "注册并自动登录")
    public ApiResponse<AuthTokenVO> register(@Valid @RequestBody RegisterRequest request,
                                             HttpServletRequest httpRequest,
                                             HttpServletResponse httpResponse) {
        AuthSessionResult result = authService.register(request,
                ClientInfoResolver.resolve(httpRequest));
        authCookieService.write(httpResponse, result.refreshToken(), result.refreshExpiresAt());
        return ApiResponse.ok(result.tokens());
    }

    @PostMapping("/login")
    @Operation(operationId = "login", summary = "登录")
    public ApiResponse<AuthTokenVO> login(@Valid @RequestBody LoginRequest request,
                                          HttpServletRequest httpRequest,
                                          HttpServletResponse httpResponse) {
        AuthSessionResult result = authService.login(request,
                ClientInfoResolver.resolve(httpRequest));
        authCookieService.write(httpResponse, result.refreshToken(), result.refreshExpiresAt());
        return ApiResponse.ok(result.tokens());
    }

    @PostMapping("/refresh")
    @Operation(operationId = "refreshToken", summary = "使用 Refresh Token 刷新 Access Token")
    public ApiResponse<AuthTokenVO> refresh(HttpServletRequest httpRequest,
                                            HttpServletResponse httpResponse) {
        String refreshToken = authCookieService.read(httpRequest);
        if (refreshToken == null) {
            authCookieService.clear(httpResponse);
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "登录状态已失效，请重新登录");
        }
        AuthSessionResult result = authService.refresh(refreshToken);
        authCookieService.write(httpResponse, result.refreshToken(), result.refreshExpiresAt());
        return ApiResponse.ok(result.tokens());
    }

    @PostMapping("/logout")
    @Operation(operationId = "logout", summary = "退出当前设备并撤销会话")
    public ApiResponse<Void> logout(HttpServletRequest httpRequest,
                                    HttpServletResponse httpResponse) {
        String accessToken = bearerToken(httpRequest);
        String refreshToken = authCookieService.read(httpRequest);
        authService.logout(accessToken, refreshToken);
        authCookieService.clear(httpResponse);
        return ApiResponse.ok(null);
    }

    private String bearerToken(HttpServletRequest request) {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header == null || !header.regionMatches(true, 0, BEARER_PREFIX, 0, BEARER_PREFIX.length())) {
            return null;
        }
        String token = header.substring(BEARER_PREFIX.length()).trim();
        return token.isEmpty() ? null : token;
    }
}
