package com.example.backend.controller;

import com.example.backend.common.ApiResponse;
import com.example.backend.dto.UserListPageQuery;
import com.example.backend.service.UserSpaceService;
import com.example.backend.vo.PageResult;
import com.example.backend.vo.SpaceProfileVO;
import com.example.backend.vo.VideoListItemVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * UP 主个人主页与公开投稿接口，允许匿名访问。
 */
@RestController
@RequestMapping("/api/users")
@Validated
@RequiredArgsConstructor
@Tag(name = "space", description = "UP 主个人主页")
public class UserSpaceController {

    private final UserSpaceService userSpaceService;

    @GetMapping("/{userId}/space")
    @Operation(operationId = "getUserSpace", summary = "查询 UP 主个人主页")
    public ApiResponse<SpaceProfileVO> getUserSpace(
            @PathVariable @Positive(message = "userId 必须为正整数") long userId,
            Authentication authentication) {
        return ApiResponse.ok(userSpaceService.getSpaceProfile(userId, currentUserIdOrNull(authentication)));
    }

    @GetMapping("/{userId}/videos")
    @Operation(operationId = "listUserVideos", summary = "分页查询 UP 主投稿")
    public ApiResponse<PageResult<VideoListItemVO>> listUserVideos(
            @PathVariable @Positive(message = "userId 必须为正整数") long userId,
            @Valid @ParameterObject @ModelAttribute UserListPageQuery query,
            Authentication authentication) {
        return ApiResponse.ok(userSpaceService.pageUserVideos(userId, query.getPage(), query.getSize(),
                currentUserIdOrNull(authentication)));
    }

    private Long currentUserIdOrNull(Authentication authentication) {
        if (authentication == null || authentication instanceof AnonymousAuthenticationToken) {
            return null;
        }
        try {
            return Long.parseLong(authentication.getName());
        } catch (NumberFormatException exception) {
            return null;
        }
    }
}
