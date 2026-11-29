package com.example.backend.vo;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

/**
 * 管理首页统一概览数据。
 */
public record AdminDashboardVO(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) AdminDashboardStatsVO stats,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<AdminRecentUserVO> recentUsers,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<AdminRecentVideoVO> recentVideos,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "统计日期（Asia/Shanghai），格式 yyyy-MM-dd") String today) {
}
