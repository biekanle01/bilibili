package com.example.backend.controller;

import com.example.backend.common.GlobalExceptionHandler;
import com.example.backend.service.AdminDashboardService;
import com.example.backend.vo.AdminDashboardStatsVO;
import com.example.backend.vo.AdminDashboardVO;
import com.example.backend.vo.AdminRecentUserVO;
import com.example.backend.vo.AdminRecentVideoVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AdminDashboardControllerTest {

    private final AdminDashboardService service = mock(AdminDashboardService.class);

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new AdminDashboardController(service))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void getOverview_shouldReturnStatisticsAndRecentDynamics() throws Exception {
        when(service.getOverview()).thenReturn(new AdminDashboardVO(
                new AdminDashboardStatsVO(120, 45, 3, 2, 680, 910),
                List.of(new AdminRecentUserVO("7", "alice", "爱丽丝", null,
                        LocalDateTime.of(2026, 11, 29, 9, 30))),
                List.of(new AdminRecentVideoVO("9", "测试视频", "cover.jpg", "COMPLETED", "爱丽丝",
                        LocalDateTime.of(2026, 11, 29, 10, 0))),
                "2026-11-29"));

        mockMvc.perform(get("/api/admin/dashboard"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.today").value("2026-11-29"))
                .andExpect(jsonPath("$.data.stats.totalUsers").value(120))
                .andExpect(jsonPath("$.data.stats.todayNewVideos").value(2))
                .andExpect(jsonPath("$.data.recentUsers[0].id").value("7"))
                .andExpect(jsonPath("$.data.recentUsers[0].passwordHash").doesNotExist())
                .andExpect(jsonPath("$.data.recentVideos[0].id").value("9"))
                .andExpect(jsonPath("$.data.recentVideos[0].processingStatus").value("COMPLETED"));
    }
}
