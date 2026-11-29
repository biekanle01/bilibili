package com.example.backend.controller;

import com.example.backend.common.ApiResponse;
import com.example.backend.dto.UserListPageQuery;
import com.example.backend.service.UserBlockService;
import com.example.backend.vo.PageResult;
import com.example.backend.vo.UserSummaryVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 用户拉黑接口：拉黑、解除拉黑与我的黑名单，全部以 JWT 当前用户为发起者。
 */
@RestController
@RequestMapping("/api/users")
@Validated
@RequiredArgsConstructor
@Tag(name = "block", description = "用户拉黑")
public class UserBlockController {

    private final UserBlockService userBlockService;

    @PostMapping("/{userId}/block")
    @Operation(operationId = "blockUser", summary = "拉黑用户")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<Void> blockUser(
            @PathVariable @Positive(message = "userId 必须为正整数") long userId,
            Authentication authentication) {
        userBlockService.block(currentUserId(authentication), userId);
        return ApiResponse.ok(null);
    }

    @DeleteMapping("/{userId}/block")
    @Operation(operationId = "unblockUser", summary = "解除拉黑")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<Void> unblockUser(
            @PathVariable @Positive(message = "userId 必须为正整数") long userId,
            Authentication authentication) {
        userBlockService.unblock(currentUserId(authentication), userId);
        return ApiResponse.ok(null);
    }

    @GetMapping("/me/blocked")
    @Operation(operationId = "listMyBlockedUsers", summary = "分页查询我的黑名单")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<PageResult<UserSummaryVO>> listMyBlockedUsers(
            @Valid @ParameterObject @ModelAttribute UserListPageQuery query,
            Authentication authentication) {
        return ApiResponse.ok(userBlockService.pageBlocked(currentUserId(authentication),
                query.getPage(), query.getSize()));
    }

    private long currentUserId(Authentication authentication) {
        return Long.parseLong(authentication.getName());
    }
}
