package com.example.backend.controller;

import com.example.backend.common.ApiResponse;
import com.example.backend.dto.ChangePasswordRequest;
import com.example.backend.security.AuthCookieService;
import com.example.backend.security.ClientInfoResolver;
import com.example.backend.service.AuthSessionResult;
import com.example.backend.service.PasswordService;
import com.example.backend.vo.AuthTokenVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 已登录用户修改密码。
 */
@RestController
@RequestMapping("/api/users/me")
@RequiredArgsConstructor
@Tag(name = "password", description = "密码管理")
public class PasswordController {

    private final PasswordService passwordService;
    private final AuthCookieService authCookieService;

    @PostMapping("/password")
    @Operation(operationId = "changePassword", summary = "修改当前用户密码")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<AuthTokenVO> changePassword(@Valid @RequestBody ChangePasswordRequest request,
                                                   Authentication authentication,
                                                   HttpServletRequest httpRequest,
                                                   HttpServletResponse httpResponse) {
        long userId = Long.parseLong(authentication.getName());
        AuthSessionResult result = passwordService.changePassword(userId,
                ClientInfoResolver.resolve(httpRequest), request);
        authCookieService.write(httpResponse, result.refreshToken(), result.refreshExpiresAt());
        return ApiResponse.ok(result.tokens());
    }
}
