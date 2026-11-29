package com.example.backend.controller;

import com.example.backend.common.ApiResponse;
import com.example.backend.dto.ExtractCoverRequest;
import com.example.backend.service.VideoCoverService;
import com.example.backend.vo.CoverUploadVO;
import com.example.backend.vo.VideoManagementVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * 视频封面接口：投稿前上传草稿封面、替换封面、从视频截取封面。
 */
@RestController
@Validated
@RequiredArgsConstructor
@Tag(name = "video-cover", description = "视频封面")
public class VideoCoverController {

    private final VideoCoverService videoCoverService;

    @PostMapping(value = "/api/videos/cover", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(operationId = "uploadDraftVideoCover", summary = "投稿前上传自定义封面")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<CoverUploadVO> uploadDraftCover(
            @RequestParam(value = "file", required = false) MultipartFile file,
            Authentication authentication) {
        return ApiResponse.ok(videoCoverService.uploadDraftCover(currentUserId(authentication), file));
    }

    @PutMapping(value = "/api/videos/{videoId}/cover", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(operationId = "replaceVideoCover", summary = "替换我的投稿封面")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<VideoManagementVO> replaceCover(
            @PathVariable @Positive(message = "videoId 必须为正整数") long videoId,
            @RequestParam(value = "file", required = false) MultipartFile file,
            Authentication authentication) {
        return ApiResponse.ok(videoCoverService.replaceCover(
                currentUserId(authentication), videoId, file));
    }

    @PostMapping("/api/videos/{videoId}/cover/frame")
    @Operation(operationId = "extractVideoCoverFrame", summary = "从视频截取画面作为封面")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<VideoManagementVO> extractFrameCover(
            @PathVariable @Positive(message = "videoId 必须为正整数") long videoId,
            @Valid @RequestBody ExtractCoverRequest request,
            Authentication authentication) {
        return ApiResponse.ok(videoCoverService.extractFrameCover(
                currentUserId(authentication), videoId, request.timeSec()));
    }

    private long currentUserId(Authentication authentication) {
        return Long.parseLong(authentication.getName());
    }
}
