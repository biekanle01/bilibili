package com.example.backend.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

/**
 * 新建或重命名收藏夹请求；长度与重复校验在 Service 层按码点执行。
 */
public record FavoriteFolderRequest(
        @NotBlank(message = "name: 收藏夹名称不能为空")
        @Schema(description = "收藏夹名称，1–20 个字符", maxLength = 20)
        String name) {
}
