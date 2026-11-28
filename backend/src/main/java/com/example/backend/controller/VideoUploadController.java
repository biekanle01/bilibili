package com.example.backend.controller;

import com.example.backend.common.ApiResponse;
import com.example.backend.dto.UploadCompleteRequest;
import com.example.backend.dto.UploadInitRequest;
import com.example.backend.service.VideoUploadTaskService;
import com.example.backend.vo.UploadCompleteVO;
import com.example.backend.vo.UploadInitVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 视频上传接口：申请预签名凭证、确认发布、取消上传任务。
 */
@RestController
@RequestMapping("/api/videos/upload")
@Validated
@RequiredArgsConstructor
@Tag(name = "upload", description = "视频上传")
public class VideoUploadController {

    private final VideoUploadTaskService uploadTaskService;

    @PostMapping("/init")
    @Operation(operationId = "initVideoUpload", summary = "申请视频上传凭证")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<UploadInitVO> initUpload(
            @Valid @RequestBody UploadInitRequest request,
            Authentication authentication) {
        return ApiResponse.ok(uploadTaskService.initUpload(currentUserId(authentication), request));
    }

    @PostMapping("/complete")
    @Operation(operationId = "completeVideoUpload", summary = "确认上传并发布视频")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<UploadCompleteVO> completeUpload(
            @Valid @RequestBody UploadCompleteRequest request,
            Authentication authentication) {
        return ApiResponse.ok(uploadTaskService.completeUpload(currentUserId(authentication), request));
    }

    @DeleteMapping("/{uploadId}")
    @Operation(operationId = "cancelVideoUpload", summary = "取消视频上传任务")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<Void> cancelUpload(
            @PathVariable @NotBlank @Size(max = 64, message = "uploadId 长度不能超过 64") String uploadId,
            Authentication authentication) {
        uploadTaskService.cancelUpload(currentUserId(authentication), uploadId);
        return ApiResponse.ok(null);
    }

    private long currentUserId(Authentication authentication) {
        return Long.parseLong(authentication.getName());
    }
}
