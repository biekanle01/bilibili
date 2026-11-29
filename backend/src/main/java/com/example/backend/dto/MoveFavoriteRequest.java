package com.example.backend.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/**
 * 移动收藏到目标收藏夹。
 */
public record MoveFavoriteRequest(
        @NotNull(message = "folderId 不能为空")
        @Positive(message = "folderId 必须为正整数")
        @Schema(description = "目标收藏夹 ID")
        Long folderId) {
}
