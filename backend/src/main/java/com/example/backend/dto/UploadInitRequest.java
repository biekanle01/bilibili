package com.example.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * 申请视频上传凭证。
 */
public record UploadInitRequest(
        @NotBlank(message = "文件名不能为空")
        @Size(max = 255, message = "文件名长度不能超过 255")
        String filename,
        @NotBlank(message = "内容类型不能为空")
        @Size(max = 100, message = "内容类型长度不能超过 100")
        String contentType,
        @NotNull(message = "文件大小不能为空")
        @Positive(message = "文件大小必须为正数")
        Long fileSize) {
}
