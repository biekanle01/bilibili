package com.example.backend.controller;

import com.example.backend.common.ApiResponse;
import com.example.backend.dto.UpdateVideoRequest;
import com.example.backend.dto.VideoManagementPageQuery;
import com.example.backend.service.VideoManagementService;
import com.example.backend.vo.PageResult;
import com.example.backend.vo.VideoManagementVO;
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
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * 个人投稿管理接口：列表、编辑与删除，全部需要登录并校验所有权。
 */
@RestController
@Validated
@RequiredArgsConstructor
@Tag(name = "submission", description = "个人投稿管理")
public class SubmissionController {

    private final VideoManagementService videoManagementService;

    @GetMapping("/api/users/me/submissions")
    @Operation(operationId = "listMySubmissions", summary = "分页查询我的投稿")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<PageResult<VideoManagementVO>> listMySubmissions(
            @Valid @ParameterObject @ModelAttribute VideoManagementPageQuery query,
            Authentication authentication) {
        return ApiResponse.ok(videoManagementService.pageMyVideos(currentUserId(authentication), query));
    }

    @PutMapping("/api/videos/{videoId}")
    @Operation(operationId = "updateMyVideo", summary = "编辑我的投稿信息")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<VideoManagementVO> updateMyVideo(
            @PathVariable @Positive(message = "videoId 必须为正整数") long videoId,
            @Valid @RequestBody UpdateVideoRequest request,
            Authentication authentication) {
        return ApiResponse.ok(videoManagementService.updateVideo(
                currentUserId(authentication), videoId, request));
    }

    @DeleteMapping("/api/videos/{videoId}")
    @Operation(operationId = "deleteMyVideo", summary = "删除我的投稿")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<Void> deleteMyVideo(
            @PathVariable @Positive(message = "videoId 必须为正整数") long videoId,
            Authentication authentication) {
        videoManagementService.deleteVideo(currentUserId(authentication), videoId);
        return ApiResponse.ok(null);
    }

    private long currentUserId(Authentication authentication) {
        return Long.parseLong(authentication.getName());
    }
}
