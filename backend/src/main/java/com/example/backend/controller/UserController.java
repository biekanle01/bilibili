package com.example.backend.controller;

import com.example.backend.common.ApiResponse;
import com.example.backend.service.AuthService;
import com.example.backend.service.UserSearchService;
import com.example.backend.vo.MentionUserVO;
import com.example.backend.vo.UserVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 当前登录用户与用户搜索接口。
 */
@RestController
@RequestMapping("/api/users")
@Validated
@RequiredArgsConstructor
@Tag(name = "user", description = "当前用户信息")
public class UserController {

    private final AuthService authService;
    private final UserSearchService userSearchService;

    @GetMapping("/me")
    @Operation(operationId = "getCurrentUser", summary = "获取当前登录用户")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<UserVO> me(Authentication authentication) {
        long userId = Long.parseLong(authentication.getName());
        return ApiResponse.ok(authService.currentUser(userId));
    }

    @GetMapping("/search")
    @Operation(operationId = "searchMentionUsers", summary = "按昵称搜索可提及用户")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<List<MentionUserVO>> searchUsers(
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam(value = "limit", defaultValue = "10")
            @Min(value = 1, message = "limit 最小为 1")
            @Max(value = 20, message = "limit 最大为 20") int limit) {
        return ApiResponse.ok(userSearchService.searchByNickname(keyword, limit));
    }
}
