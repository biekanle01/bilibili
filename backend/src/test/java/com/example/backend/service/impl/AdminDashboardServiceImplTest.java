package com.example.backend.service.impl;

import com.example.backend.dto.AdminDashboardStatisticsRow;
import com.example.backend.dto.AdminRecentUserRow;
import com.example.backend.dto.AdminRecentVideoRow;
import com.example.backend.mapper.AdminDashboardMapper;
import com.example.backend.vo.AdminDashboardVO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminDashboardServiceImplTest {

    @Mock
    private AdminDashboardMapper adminDashboardMapper;

    @Test
    void overview_shouldUseShanghaiDayBoundaryAndMapPublicFields() {
        AdminDashboardStatisticsRow statistics = new AdminDashboardStatisticsRow();
        statistics.setTotalUsers(120);
        statistics.setTotalVideos(45);
        statistics.setTodayNewUsers(3);
        statistics.setTodayNewVideos(2);
        statistics.setTotalComments(680);
        statistics.setTotalDanmaku(910);
        when(adminDashboardMapper.selectStatistics(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any()))
                .thenReturn(statistics);
        when(adminDashboardMapper.selectRecentUsers(anyInt())).thenReturn(List.of(recentUser()));
        when(adminDashboardMapper.selectRecentVideos(anyInt())).thenReturn(List.of(recentVideo()));

        AdminDashboardVO result = new AdminDashboardServiceImpl(adminDashboardMapper).getOverview();

        assertThat(result.today()).isEqualTo(LocalDate.now(AdminDashboardServiceImpl.BUSINESS_ZONE).toString());
        assertThat(result.stats().totalUsers()).isEqualTo(120);
        assertThat(result.stats().totalVideos()).isEqualTo(45);
        assertThat(result.stats().todayNewUsers()).isEqualTo(3);
        assertThat(result.stats().todayNewVideos()).isEqualTo(2);
        assertThat(result.stats().totalComments()).isEqualTo(680);
        assertThat(result.stats().totalDanmaku()).isEqualTo(910);
        assertThat(result.recentUsers()).hasSize(1);
        assertThat(result.recentUsers().get(0).id()).isEqualTo("7");
        assertThat(result.recentUsers().get(0).username()).isEqualTo("alice");
        assertThat(result.recentVideos()).hasSize(1);
        assertThat(result.recentVideos().get(0).id()).isEqualTo("9");
        assertThat(result.recentVideos().get(0).processingStatus()).isEqualTo("COMPLETED");
        assertThat(result.recentVideos().get(0).uploaderNickname()).isEqualTo("爱丽丝");

        ArgumentCaptor<LocalDateTime> start = ArgumentCaptor.forClass(LocalDateTime.class);
        ArgumentCaptor<LocalDateTime> end = ArgumentCaptor.forClass(LocalDateTime.class);
        verify(adminDashboardMapper).selectStatistics(start.capture(), end.capture());
        assertThat(start.getValue().toLocalTime()).isEqualTo(java.time.LocalTime.MIDNIGHT);
        assertThat(Duration.between(start.getValue(), end.getValue())).isEqualTo(Duration.ofDays(1));
        verify(adminDashboardMapper).selectRecentUsers(AdminDashboardServiceImpl.RECENT_LIMIT);
        verify(adminDashboardMapper).selectRecentVideos(AdminDashboardServiceImpl.RECENT_LIMIT);
    }

    private AdminRecentUserRow recentUser() {
        AdminRecentUserRow row = new AdminRecentUserRow();
        row.setId(7L);
        row.setUsername("alice");
        row.setNickname("爱丽丝");
        row.setAvatarUrl(null);
        row.setCreatedAt(LocalDateTime.of(2026, 11, 29, 9, 30));
        return row;
    }

    private AdminRecentVideoRow recentVideo() {
        AdminRecentVideoRow row = new AdminRecentVideoRow();
        row.setId(9L);
        row.setTitle("测试视频");
        row.setCoverUrl("cover.jpg");
        row.setProcessingStatus("COMPLETED");
        row.setUploaderNickname("爱丽丝");
        row.setCreatedAt(LocalDateTime.of(2026, 11, 29, 10, 0));
        return row;
    }
}
