package com.example.backend.controller;

import com.example.backend.common.ApiResponse;
import com.example.backend.dto.MoveFavoriteRequest;
import com.example.backend.dto.VideoPageQuery;
import com.example.backend.service.VideoFavoriteService;
import com.example.backend.vo.FavoriteStatusVO;
import com.example.backend.vo.PageResult;
import com.example.backend.vo.VideoListItemVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 视频收藏接口：状态查询匿名可读，收藏与取消收藏、我的收藏列表需登录。
 */
@RestController
@Validated
@RequiredArgsConstructor
@Tag(name = "favorite", description = "视频收藏")
public class FavoriteController {

    private final VideoFavoriteService favoriteService;

    @GetMapping("/api/videos/{videoId}/favorite")
    @Operation(operationId = "getVideoFavoriteStatus", summary = "查询视频收藏状态")
    public ApiResponse<FavoriteStatusVO> getFavoriteStatus(
            @PathVariable @Positive(message = "videoId 必须为正整数") long videoId,
            Authentication authentication) {
        return ApiResponse.ok(favoriteService.getStatus(videoId, currentUserId(authentication)));
    }

    @PostMapping("/api/videos/{videoId}/favorite")
    @Operation(operationId = "favoriteVideo", summary = "收藏视频，可指定收藏夹")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<FavoriteStatusVO> favoriteVideo(
            @PathVariable @Positive(message = "videoId 必须为正整数") long videoId,
            @RequestParam(value = "folderId", required = false)
            @Positive(message = "folderId 必须为正整数") Long folderId,
            Authentication authentication) {
        return ApiResponse.ok(favoriteService.favorite(videoId,
                currentUserId(authentication), folderId));
    }

    @PatchMapping("/api/videos/{videoId}/favorite")
    @Operation(operationId = "moveFavoriteVideo", summary = "移动收藏到其他收藏夹")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<FavoriteStatusVO> moveFavoriteVideo(
            @PathVariable @Positive(message = "videoId 必须为正整数") long videoId,
            @Valid @RequestBody MoveFavoriteRequest request,
            Authentication authentication) {
        return ApiResponse.ok(favoriteService.moveFavorite(videoId,
                currentUserId(authentication), request.folderId()));
    }

    @DeleteMapping("/api/videos/{videoId}/favorite")
    @Operation(operationId = "unfavoriteVideo", summary = "取消收藏")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<FavoriteStatusVO> unfavoriteVideo(
            @PathVariable @Positive(message = "videoId 必须为正整数") long videoId,
            Authentication authentication) {
        return ApiResponse.ok(favoriteService.unfavorite(videoId, currentUserId(authentication)));
    }

    @GetMapping("/api/users/me/favorites")
    @Operation(operationId = "listMyFavorites", summary = "分页查询我的收藏")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<PageResult<VideoListItemVO>> listMyFavorites(
            @Valid @ParameterObject @ModelAttribute VideoPageQuery query,
            Authentication authentication) {
        return ApiResponse.ok(favoriteService.pageFavorites(currentUserId(authentication),
                query.getPage(), query.getSize()));
    }

    /**
     * 未登录或匿名认证时返回 null，由业务层决定 favorited 为 false。
     */
    private Long currentUserId(Authentication authentication) {
        if (authentication == null || authentication instanceof AnonymousAuthenticationToken) {
            return null;
        }
        return Long.parseLong(authentication.getName());
    }
}
