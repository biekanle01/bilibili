package com.example.backend.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * 编辑投稿基础信息请求。仅允许修改标题、简介与分类。
 */
public record UpdateVideoRequest(
        @NotBlank(message = "title: 视频标题不能为空")
        @Size(max = 120, message = "title: 视频标题不能超过 120 个字符")
        String title,
        @Size(max = 2000, message = "description: 视频简介不能超过 2000 个字符")
        String description,
        @NotNull(message = "categoryId: 视频分类不能为空")
        @Positive(message = "categoryId: 视频分类必须为正整数")
        @Min(value = 1, message = "categoryId: 视频分类必须为正整数")
        Long categoryId) {
}
