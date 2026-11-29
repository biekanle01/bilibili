package com.example.backend.controller;

import com.example.backend.common.ApiResponse;
import com.example.backend.dto.PasswordResetConfirmRequest;
import com.example.backend.dto.PasswordResetRequest;
import com.example.backend.security.ClientInfo;
import com.example.backend.security.ClientInfoResolver;
import com.example.backend.service.PasswordService;
import com.example.backend.vo.PasswordResetRequestVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 密码找回：公开接口，统一响应避免账号枚举。
 */
@RestController
@RequestMapping("/api/auth/password-reset")
@RequiredArgsConstructor
@Tag(name = "password-reset", description = "密码找回")
public class PasswordResetController {

    private final PasswordService passwordService;

    @PostMapping("/request")
    @Operation(operationId = "requestPasswordReset", summary = "发起密码找回")
    public ApiResponse<PasswordResetRequestVO> request(@Valid @RequestBody PasswordResetRequest body,
                                                       HttpServletRequest request) {
        return ApiResponse.ok(passwordService.requestReset(body, ipOf(request)));
    }

    @PostMapping("/confirm")
    @Operation(operationId = "confirmPasswordReset", summary = "使用一次性凭证重置密码")
    public ApiResponse<Void> confirm(@Valid @RequestBody PasswordResetConfirmRequest body,
                                     HttpServletRequest request) {
        passwordService.confirmReset(body, ipOf(request));
        return ApiResponse.ok(null);
    }

    private String ipOf(HttpServletRequest request) {
        ClientInfo info = ClientInfoResolver.resolve(request);
        return info.ipAddress() == null ? "unknown" : info.ipAddress();
    }
}
