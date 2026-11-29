package com.example.backend.dto;

import lombok.Data;

/**
 * 管理首页统计聚合行：一次查询返回全站总量与今日新增量。
 */
@Data
public class AdminDashboardStatisticsRow {

    private long totalUsers;

    private long totalVideos;

    private long todayNewUsers;

    private long todayNewVideos;

    private long totalComments;

    private long totalDanmaku;
}
