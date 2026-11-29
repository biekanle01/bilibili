package com.example.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * 确认上传并发布视频。
 */
public record UploadCompleteRequest(
        @NotBlank(message = "uploadId 不能为空")
        @Size(max = 64, message = "uploadId 长度不能超过 64")
        String uploadId,
        @NotBlank(message = "视频标题不能为空")
        @Size(max = 120, message = "视频标题不能超过 120 个字符")
        String title,
        @Size(max = 2000, message = "视频简介不能超过 2000 个字符")
        String description,
        @NotNull(message = "请选择视频分类")
        @Positive(message = "categoryId 必须为正整数")
        Long categoryId,
        @Size(max = 500, message = "封面地址长度不能超过 500")
        String coverUrl) {
}
