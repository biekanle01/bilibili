package com.example.backend.service.impl;

import com.example.backend.dto.AdminDashboardStatisticsRow;
import com.example.backend.dto.AdminRecentUserRow;
import com.example.backend.dto.AdminRecentVideoRow;
import com.example.backend.mapper.AdminDashboardMapper;
import com.example.backend.service.AdminDashboardService;
import com.example.backend.vo.AdminDashboardStatsVO;
import com.example.backend.vo.AdminDashboardVO;
import com.example.backend.vo.AdminRecentUserVO;
import com.example.backend.vo.AdminRecentVideoVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

/**
 * 管理首页概览实现：统计使用单次聚合查询，避免重复往返数据库。
 */
@Service
@RequiredArgsConstructor
public class AdminDashboardServiceImpl implements AdminDashboardService {

    /** 最近动态展示条数。 */
    static final int RECENT_LIMIT = 5;

    /** 项目业务时区，统计日期边界按该时区计算。 */
    static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");

    private final AdminDashboardMapper adminDashboardMapper;

    @Override
    public AdminDashboardVO getOverview() {
        LocalDate today = LocalDate.now(BUSINESS_ZONE);
        LocalDateTime todayStart = today.atStartOfDay();
        LocalDateTime tomorrowStart = todayStart.plusDays(1);

        AdminDashboardStatisticsRow statistics =
                adminDashboardMapper.selectStatistics(todayStart, tomorrowStart);

        return new AdminDashboardVO(
                toStats(statistics),
                adminDashboardMapper.selectRecentUsers(RECENT_LIMIT).stream()
                        .map(this::toRecentUserVO)
                        .toList(),
                adminDashboardMapper.selectRecentVideos(RECENT_LIMIT).stream()
                        .map(this::toRecentVideoVO)
                        .toList(),
                today.toString());
    }

    private AdminDashboardStatsVO toStats(AdminDashboardStatisticsRow row) {
        return new AdminDashboardStatsVO(
                row.getTotalUsers(),
                row.getTotalVideos(),
                row.getTodayNewUsers(),
                row.getTodayNewVideos(),
                row.getTotalComments(),
                row.getTotalDanmaku());
    }

    private AdminRecentUserVO toRecentUserVO(AdminRecentUserRow row) {
        return new AdminRecentUserVO(
                String.valueOf(row.getId()),
                row.getUsername(),
                row.getNickname(),
                row.getAvatarUrl(),
                row.getCreatedAt());
    }

    private AdminRecentVideoVO toRecentVideoVO(AdminRecentVideoRow row) {
        return new AdminRecentVideoVO(
                String.valueOf(row.getId()),
                row.getTitle(),
                row.getCoverUrl(),
                row.getProcessingStatus(),
                row.getUploaderNickname(),
                row.getCreatedAt());
    }
}
