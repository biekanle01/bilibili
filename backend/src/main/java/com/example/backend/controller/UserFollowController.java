package com.example.backend.controller;

import com.example.backend.common.ApiResponse;
import com.example.backend.dto.UserListPageQuery;
import com.example.backend.service.UserFollowService;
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
 * 关注关系接口：关注/取消关注与我的关注、粉丝列表，全部需要登录。
 */
@RestController
@RequestMapping("/api/users")
@Validated
@RequiredArgsConstructor
@Tag(name = "follow", description = "用户关注")
public class UserFollowController {

    private final UserFollowService userFollowService;

    @PostMapping("/{userId}/follow")
    @Operation(operationId = "followUser", summary = "关注用户")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<Void> followUser(
            @PathVariable @Positive(message = "userId 必须为正整数") long userId,
            Authentication authentication) {
        userFollowService.follow(currentUserId(authentication), userId);
        return ApiResponse.ok(null);
    }

    @DeleteMapping("/{userId}/follow")
    @Operation(operationId = "unfollowUser", summary = "取消关注")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<Void> unfollowUser(
            @PathVariable @Positive(message = "userId 必须为正整数") long userId,
            Authentication authentication) {
        userFollowService.unfollow(currentUserId(authentication), userId);
        return ApiResponse.ok(null);
    }

    @GetMapping("/me/following")
    @Operation(operationId = "listMyFollowing", summary = "分页查询我的关注")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<PageResult<UserSummaryVO>> listMyFollowing(
            @Valid @ParameterObject @ModelAttribute UserListPageQuery query,
            Authentication authentication) {
        return ApiResponse.ok(userFollowService.pageFollowing(currentUserId(authentication),
                query.getPage(), query.getSize()));
    }

    @GetMapping("/me/followers")
    @Operation(operationId = "listMyFollowers", summary = "分页查询我的粉丝")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<PageResult<UserSummaryVO>> listMyFollowers(
            @Valid @ParameterObject @ModelAttribute UserListPageQuery query,
            Authentication authentication) {
        return ApiResponse.ok(userFollowService.pageFollowers(currentUserId(authentication),
                query.getPage(), query.getSize()));
    }

    private long currentUserId(Authentication authentication) {
        return Long.parseLong(authentication.getName());
    }
}
