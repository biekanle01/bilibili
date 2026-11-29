package com.example.backend.vo;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 管理首页核心统计指标。
 */
public record AdminDashboardStatsVO(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "全站用户总数") long totalUsers,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "全站视频总数") long totalVideos,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "今日新增用户数") long todayNewUsers,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "今日新增视频数") long todayNewVideos,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "全站评论总数") long totalComments,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "全站弹幕总数") long totalDanmaku) {
}
