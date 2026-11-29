package com.example.backend.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 举报审核联表查询行，一次性带出举报、弹幕、视频与用户信息，避免 N+1。
 */
@Data
public class AdminDanmakuReportRow {

    private Long id;

    private Long danmakuId;

    private Long reporterUserId;

    private String reporterNickname;

    private String reporterAvatarUrl;

    private String danmakuContent;

    private Long danmakuUserId;

    private Integer danmakuDeleted;

    private Long videoId;

    private String videoTitle;

    private String videoCoverUrl;

    private String reason;

    private String description;

    private String status;

    private LocalDateTime createdAt;

    private Long reviewerUserId;

    private String reviewerNickname;

    private LocalDateTime reviewedAt;

    private String reviewNote;
}
