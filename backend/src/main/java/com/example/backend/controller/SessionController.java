package com.example.backend.controller;

import com.example.backend.common.ApiResponse;
import com.example.backend.security.AuthCookieService;
import com.example.backend.security.AuthenticatedSession;
import com.example.backend.service.SessionService;
import com.example.backend.vo.SessionVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 当前账号的登录设备会话管理。
 */
@RestController
@RequestMapping("/api/users/me/sessions")
@RequiredArgsConstructor
@Tag(name = "session", description = "多设备会话管理")
public class SessionController {

    private final SessionService sessionService;
    private final AuthCookieService authCookieService;

    @GetMapping
    @Operation(operationId = "listMySessions", summary = "查询当前账号全部有效会话")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<List<SessionVO>> list(Authentication authentication) {
        AuthenticatedSession session = current(authentication);
        return ApiResponse.ok(sessionService.list(session.userId(), session.sessionId()));
    }

    @DeleteMapping("/current")
    @Operation(operationId = "logoutCurrentSession", summary = "退出当前设备")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<Void> logoutCurrent(Authentication authentication, HttpServletResponse response) {
        AuthenticatedSession session = current(authentication);
        sessionService.revokeCurrent(session.userId(), session.sessionId());
        authCookieService.clear(response);
        return ApiResponse.ok(null);
    }

    @DeleteMapping("/all")
    @Operation(operationId = "logoutAllSessions", summary = "退出全部设备")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<Void> logoutAll(Authentication authentication, HttpServletResponse response) {
        AuthenticatedSession session = current(authentication);
        sessionService.revokeAll(session.userId());
        authCookieService.clear(response);
        return ApiResponse.ok(null);
    }

    @DeleteMapping("/others")
    @Operation(operationId = "logoutOtherSessions", summary = "退出其他所有设备")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<Integer> logoutOthers(Authentication authentication) {
        AuthenticatedSession session = current(authentication);
        return ApiResponse.ok(sessionService.revokeOthers(session.userId(), session.sessionId()));
    }

    @DeleteMapping("/{sessionId}")
    @Operation(operationId = "logoutSession", summary = "退出指定设备")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<Void> logoutSession(@PathVariable("sessionId") String sessionId,
                                           Authentication authentication,
                                           HttpServletResponse response) {
        AuthenticatedSession session = current(authentication);
        sessionService.revoke(session.userId(), sessionId);
        if (session.sessionId().equals(sessionId)) {
            authCookieService.clear(response);
        }
        return ApiResponse.ok(null);
    }

    private AuthenticatedSession current(Authentication authentication) {
        if (authentication != null && authentication.getDetails() instanceof AuthenticatedSession session) {
            return session;
        }
        long userId = Long.parseLong(authentication.getName());
        return new AuthenticatedSession(userId, null, null);
    }
}
