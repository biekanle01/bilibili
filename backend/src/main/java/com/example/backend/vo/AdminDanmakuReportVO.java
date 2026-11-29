package com.example.backend.vo;

import java.time.LocalDateTime;

/**
 * 管理员举报审核视图，列表与详情复用。
 */
public record AdminDanmakuReportVO(
        String id,
        String danmakuId,
        String reporterUserId,
        String reporterNickname,
        String reporterAvatarUrl,
        String danmakuContent,
        String danmakuAuthorId,
        boolean danmakuDeleted,
        String videoId,
        String videoTitle,
        String videoCoverUrl,
        String reason,
        String description,
        String status,
        LocalDateTime createdAt,
        String reviewerUserId,
        String reviewerNickname,
        LocalDateTime reviewedAt,
        String reviewNote) {
}
