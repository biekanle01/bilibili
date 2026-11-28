package com.example.backend.controller;

import com.example.backend.common.ApiResponse;
import com.example.backend.service.AuthService;
import com.example.backend.vo.UserVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 当前登录用户接口。
 */
@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
@Tag(name = "user", description = "当前用户信息")
public class UserController {

    private final AuthService authService;

    @GetMapping("/me")
    @Operation(operationId = "getCurrentUser", summary = "获取当前登录用户")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<UserVO> me(Authentication authentication) {
        long userId = Long.parseLong(authentication.getName());
        return ApiResponse.ok(authService.currentUser(userId));
    }
}
