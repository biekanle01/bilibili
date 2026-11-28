package com.example.backend.controller;

import com.example.backend.common.ApiResponse;
import com.example.backend.dto.UpdateWatchHistoryRequest;
import com.example.backend.dto.WatchHistoryPageQuery;
import com.example.backend.service.VideoWatchHistoryService;
import com.example.backend.vo.PageResult;
import com.example.backend.vo.WatchHistoryItemVO;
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
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * 观看历史接口：记录播放进度、分页查询、删除单条与清空，全部需要登录。
 */
@RestController
@Validated
@RequiredArgsConstructor
@Tag(name = "history", description = "观看历史")
public class WatchHistoryController {

    private final VideoWatchHistoryService historyService;

    @PostMapping("/api/videos/{videoId}/history")
    @Operation(operationId = "updateWatchHistory", summary = "更新观看进度")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<Void> updateWatchHistory(
            @PathVariable @Positive(message = "videoId 必须为正整数") long videoId,
            @Valid @RequestBody UpdateWatchHistoryRequest request,
            Authentication authentication) {
        historyService.saveProgress(videoId, currentUserId(authentication),
                request.progressSeconds(), request.durationSeconds());
        return ApiResponse.ok(null);
    }

    @GetMapping("/api/users/me/history")
    @Operation(operationId = "listMyWatchHistory", summary = "分页查询我的观看历史")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<PageResult<WatchHistoryItemVO>> listMyWatchHistory(
            @Valid @ParameterObject @ModelAttribute WatchHistoryPageQuery query,
            Authentication authentication) {
        return ApiResponse.ok(historyService.pageHistory(currentUserId(authentication),
                query.getPage(), query.getSize()));
    }

    @GetMapping("/api/users/me/history/{videoId}")
    @Operation(operationId = "getMyWatchHistory", summary = "查询我对指定视频的观看历史")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<WatchHistoryItemVO> getMyWatchHistory(
            @PathVariable @Positive(message = "videoId 必须为正整数") long videoId,
            Authentication authentication) {
        return ApiResponse.ok(historyService.getHistory(videoId, currentUserId(authentication)));
    }

    @DeleteMapping("/api/users/me/history/{videoId}")
    @Operation(operationId = "deleteMyWatchHistory", summary = "删除单条观看历史")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<Void> deleteMyWatchHistory(
            @PathVariable @Positive(message = "videoId 必须为正整数") long videoId,
            Authentication authentication) {
        historyService.deleteHistory(videoId, currentUserId(authentication));
        return ApiResponse.ok(null);
    }

    @DeleteMapping("/api/users/me/history")
    @Operation(operationId = "clearMyWatchHistory", summary = "清空我的观看历史")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<Void> clearMyWatchHistory(Authentication authentication) {
        historyService.clearHistory(currentUserId(authentication));
        return ApiResponse.ok(null);
    }

    private long currentUserId(Authentication authentication) {
        return Long.parseLong(authentication.getName());
    }
}
