package com.example.backend.vo;

/**
 * 视频点赞状态：当前用户是否已点赞及视频点赞总数。
 */
public record LikeStatusVO(boolean liked, long likeCount) {
}
