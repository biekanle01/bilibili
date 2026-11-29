package com.example.backend.controller;

import com.example.backend.common.ApiResponse;
import com.example.backend.dto.AdminVideoQuery;
import com.example.backend.dto.RestoreVideoRequest;
import com.example.backend.dto.TakedownVideoRequest;
import com.example.backend.service.AdminVideoService;
import com.example.backend.vo.AdminVideoDetailVO;
import com.example.backend.vo.AdminVideoListVO;
import com.example.backend.vo.AdminVideoOperationVO;
import com.example.backend.vo.PageResult;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 管理员后台视频管理接口，仅管理员角色可访问（由 Spring Security 兜底）。
 * 操作管理员身份一律取自认证上下文，不接受请求参数指定。
 */
@RestController
@RequestMapping("/api/admin/videos")
@Validated
@RequiredArgsConstructor
@Tag(name = "admin-video", description = "管理员视频管理")
public class AdminVideoController {

    private final AdminVideoService adminVideoService;

    @GetMapping
    @Operation(operationId = "listAdminVideos", summary = "分页查询视频")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<PageResult<AdminVideoListVO>> listVideos(
            @Valid @ParameterObject @ModelAttribute AdminVideoQuery query) {
        return ApiResponse.ok(adminVideoService.pageVideos(query));
    }

    @GetMapping("/{id}")
    @Operation(operationId = "getAdminVideo", summary = "查询视频详情")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<AdminVideoDetailVO> getVideo(
            @PathVariable @Positive(message = "id 必须为正整数") long id) {
        return ApiResponse.ok(adminVideoService.getVideoDetail(id));
    }

    @PostMapping("/{id}/takedown")
    @Operation(operationId = "takedownAdminVideo", summary = "下架视频")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<AdminVideoDetailVO> takedownVideo(
            @PathVariable @Positive(message = "id 必须为正整数") long id,
            @Valid @RequestBody TakedownVideoRequest request,
            Authentication authentication) {
        long adminUserId = Long.parseLong(authentication.getName());
        return ApiResponse.ok(adminVideoService.takedownVideo(id, adminUserId, request));
    }

    @PostMapping("/{id}/restore")
    @Operation(operationId = "restoreAdminVideo", summary = "恢复视频")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<AdminVideoDetailVO> restoreVideo(
            @PathVariable @Positive(message = "id 必须为正整数") long id,
            @Valid @RequestBody(required = false) RestoreVideoRequest request,
            Authentication authentication) {
        long adminUserId = Long.parseLong(authentication.getName());
        return ApiResponse.ok(adminVideoService.restoreVideo(id, adminUserId, request));
    }

    @GetMapping("/{id}/operations")
    @Operation(operationId = "listAdminVideoOperations", summary = "查询视频管理操作记录")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<PageResult<AdminVideoOperationVO>> listOperations(
            @PathVariable @Positive(message = "id 必须为正整数") long id,
            @RequestParam(value = "page", defaultValue = "1")
            @Min(value = 1, message = "page 最小为 1") int page,
            @RequestParam(value = "size", defaultValue = "20")
            @Min(value = 1, message = "size 最小为 1")
            @Max(value = 50, message = "size 最大为 50") int size) {
        return ApiResponse.ok(adminVideoService.pageOperations(id, page, size));
    }
}
