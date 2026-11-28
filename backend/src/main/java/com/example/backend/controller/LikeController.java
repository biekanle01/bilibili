package com.example.backend.controller;

import com.example.backend.common.ApiResponse;
import com.example.backend.service.VideoLikeService;
import com.example.backend.vo.LikeStatusVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 视频点赞接口：状态查询匿名可读，点赞与取消点赞需登录。
 */
@RestController
@Validated
@RequiredArgsConstructor
@Tag(name = "like", description = "视频点赞")
public class LikeController {

    private final VideoLikeService videoLikeService;

    @GetMapping("/api/videos/{videoId}/like")
    @Operation(operationId = "getVideoLikeStatus", summary = "查询视频点赞状态")
    public ApiResponse<LikeStatusVO> getLikeStatus(
            @PathVariable @Positive(message = "videoId 必须为正整数") long videoId,
            Authentication authentication) {
        return ApiResponse.ok(videoLikeService.getStatus(videoId, currentUserId(authentication)));
    }

    @PostMapping("/api/videos/{videoId}/like")
    @Operation(operationId = "likeVideo", summary = "点赞视频")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<LikeStatusVO> likeVideo(
            @PathVariable @Positive(message = "videoId 必须为正整数") long videoId,
            Authentication authentication) {
        return ApiResponse.ok(videoLikeService.like(videoId, currentUserId(authentication)));
    }

    @DeleteMapping("/api/videos/{videoId}/like")
    @Operation(operationId = "unlikeVideo", summary = "取消点赞")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<LikeStatusVO> unlikeVideo(
            @PathVariable @Positive(message = "videoId 必须为正整数") long videoId,
            Authentication authentication) {
        return ApiResponse.ok(videoLikeService.unlike(videoId, currentUserId(authentication)));
    }

    /**
     * 未登录或匿名认证时返回 null，由业务层决定 liked 为 false。
     */
    private Long currentUserId(Authentication authentication) {
        if (authentication == null || authentication instanceof AnonymousAuthenticationToken) {
            return null;
        }
        return Long.parseLong(authentication.getName());
    }
}
