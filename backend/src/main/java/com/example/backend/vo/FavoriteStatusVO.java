package com.example.backend.vo;

/**
 * 视频收藏状态：当前用户是否已收藏及视频收藏总数。
 */
public record FavoriteStatusVO(boolean favorited, long favoriteCount) {
}
