package com.example.backend.controller;

import com.example.backend.common.ApiResponse;
import com.example.backend.dto.CreateDanmakuRequest;
import com.example.backend.dto.DanmakuQuery;
import com.example.backend.dto.ReportDanmakuRequest;
import com.example.backend.service.VideoDanmakuService;
import com.example.backend.vo.DanmakuSegmentVO;
import com.example.backend.vo.DanmakuVO;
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
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * 视频弹幕接口：时间窗口查询匿名可读，发送、删除、举报需登录。
 */
@RestController
@Validated
@RequiredArgsConstructor
@Tag(name = "danmaku", description = "视频弹幕")
public class DanmakuController {

    private final VideoDanmakuService danmakuService;

    @GetMapping("/api/videos/{videoId}/danmaku")
    @Operation(operationId = "listDanmaku", summary = "按时间窗口查询弹幕")
    public ApiResponse<DanmakuSegmentVO> listDanmaku(
            @PathVariable @Positive(message = "videoId 必须为正整数") long videoId,
            @Valid @ParameterObject @ModelAttribute DanmakuQuery query,
            Authentication authentication) {
        return ApiResponse.ok(danmakuService.pageDanmaku(videoId, query,
                currentUserIdOrNull(authentication)));
    }

    @PostMapping("/api/videos/{videoId}/danmaku")
    @Operation(operationId = "createDanmaku", summary = "发送弹幕")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<DanmakuVO> createDanmaku(
            @PathVariable @Positive(message = "videoId 必须为正整数") long videoId,
            @Valid @RequestBody CreateDanmakuRequest request,
            Authentication authentication) {
        long userId = Long.parseLong(authentication.getName());
        return ApiResponse.ok(danmakuService.createDanmaku(videoId, userId, request));
    }

    @DeleteMapping("/api/danmaku/{danmakuId}")
    @Operation(operationId = "deleteDanmaku", summary = "删除本人弹幕")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<Void> deleteDanmaku(
            @PathVariable @Positive(message = "danmakuId 必须为正整数") long danmakuId,
            Authentication authentication) {
        long userId = Long.parseLong(authentication.getName());
        danmakuService.deleteDanmaku(danmakuId, userId);
        return ApiResponse.ok(null);
    }

    @PostMapping("/api/danmaku/{danmakuId}/report")
    @Operation(operationId = "reportDanmaku", summary = "举报弹幕")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<Void> reportDanmaku(
            @PathVariable @Positive(message = "danmakuId 必须为正整数") long danmakuId,
            @Valid @RequestBody ReportDanmakuRequest request,
            Authentication authentication) {
        long userId = Long.parseLong(authentication.getName());
        danmakuService.reportDanmaku(danmakuId, userId, request);
        return ApiResponse.ok(null);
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
