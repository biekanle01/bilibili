package com.example.backend.controller;

import com.example.backend.common.ApiResponse;
import com.example.backend.dto.UserListPageQuery;
import com.example.backend.service.UserMuteService;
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
 * 用户内容屏蔽接口：屏蔽、取消屏蔽与我的屏蔽列表，全部以 JWT 当前用户为发起者。
 */
@RestController
@RequestMapping("/api/users")
@Validated
@RequiredArgsConstructor
@Tag(name = "mute", description = "用户屏蔽")
public class UserMuteController {

    private final UserMuteService userMuteService;

    @PostMapping("/{userId}/mute")
    @Operation(operationId = "muteUser", summary = "屏蔽用户")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<Void> muteUser(
            @PathVariable @Positive(message = "userId 必须为正整数") long userId,
            Authentication authentication) {
        userMuteService.mute(currentUserId(authentication), userId);
        return ApiResponse.ok(null);
    }

    @DeleteMapping("/{userId}/mute")
    @Operation(operationId = "unmuteUser", summary = "取消屏蔽")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<Void> unmuteUser(
            @PathVariable @Positive(message = "userId 必须为正整数") long userId,
            Authentication authentication) {
        userMuteService.unmute(currentUserId(authentication), userId);
        return ApiResponse.ok(null);
    }

    @GetMapping("/me/muted")
    @Operation(operationId = "listMyMutedUsers", summary = "分页查询我的屏蔽列表")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<PageResult<UserSummaryVO>> listMyMutedUsers(
            @Valid @ParameterObject @ModelAttribute UserListPageQuery query,
            Authentication authentication) {
        return ApiResponse.ok(userMuteService.pageMuted(currentUserId(authentication),
                query.getPage(), query.getSize()));
    }

    private long currentUserId(Authentication authentication) {
        return Long.parseLong(authentication.getName());
    }
}
