package com.example.backend.vo;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 视频收藏状态：当前用户是否已收藏、视频收藏总数与所在收藏夹。
 */
public record FavoriteStatusVO(
        boolean favorited,
        long favoriteCount,
        @Schema(nullable = true, description = "当前用户收藏该视频所在的收藏夹 ID；未收藏为 null")
        String folderId) {
}
