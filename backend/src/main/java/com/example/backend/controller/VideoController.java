package com.example.backend.controller;

import com.example.backend.common.ApiResponse;
import com.example.backend.dto.VideoPageQuery;
import com.example.backend.service.VideoService;
import com.example.backend.vo.PageResult;
import com.example.backend.vo.PlayCountVO;
import com.example.backend.vo.VideoDetailVO;
import com.example.backend.vo.VideoListItemVO;
import com.example.backend.vo.VideoProcessingStatusVO;
import com.example.backend.vo.VideoQualityVO;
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
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 视频浏览与播放接口。
 */
@RestController
@RequestMapping("/api/videos")
@Validated
@RequiredArgsConstructor
@Tag(name = "video", description = "视频浏览与播放")
public class VideoController {

    private final VideoService videoService;

    @GetMapping
    @Operation(operationId = "listVideos", summary = "分页查询视频列表")
    public ApiResponse<PageResult<VideoListItemVO>> listVideos(
            @Valid @ParameterObject @ModelAttribute VideoPageQuery query,
            Authentication authentication) {
        return ApiResponse.ok(videoService.pageVideos(query, currentUserIdOrNull(authentication)));
    }

    @GetMapping("/{id}")
    @Operation(operationId = "getVideo", summary = "查询视频详情")
    public ApiResponse<VideoDetailVO> getVideo(
            @PathVariable @Positive(message = "id 必须为正整数") long id) {
        return ApiResponse.ok(videoService.getVideoDetail(id));
    }

    @PostMapping("/{id}/play")
    @Operation(operationId = "incrementVideoPlayCount", summary = "播放量自增")
    public ApiResponse<PlayCountVO> incrementPlayCount(
            @PathVariable @Positive(message = "id 必须为正整数") long id) {
        return ApiResponse.ok(new PlayCountVO(videoService.incrementPlayCount(id)));
    }

    @GetMapping("/{id}/processing-status")
    @Operation(operationId = "getVideoProcessingStatus", summary = "查询视频处理状态")
    public ApiResponse<VideoProcessingStatusVO> getProcessingStatus(
            @PathVariable @Positive(message = "id 必须为正整数") long id) {
        return ApiResponse.ok(videoService.getProcessingStatus(id));
    }

    @GetMapping("/{id}/qualities")
    @Operation(operationId = "listVideoQualities", summary = "查询视频可用清晰度")
    public ApiResponse<List<VideoQualityVO>> listVideoQualities(
            @PathVariable @Positive(message = "id 必须为正整数") long id) {
        return ApiResponse.ok(videoService.listVideoQualities(id));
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
