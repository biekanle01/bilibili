package com.example.backend.controller;

import com.example.backend.common.BusinessException;
import com.example.backend.common.ErrorCode;
import com.example.backend.common.GlobalExceptionHandler;
import com.example.backend.service.AdminDanmakuReportService;
import com.example.backend.vo.AdminDanmakuReportVO;
import com.example.backend.vo.PageResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AdminDanmakuReportControllerTest {

    private final AdminDanmakuReportService service = mock(AdminDanmakuReportService.class);

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new AdminDanmakuReportController(service))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void listReports_shouldReturnPage() throws Exception {
        when(service.pageReports(any())).thenReturn(
                new PageResult<>(List.of(report("PENDING")), 1, 20, 1, false));

        mockMvc.perform(get("/api/admin/danmaku-reports")
                        .principal(adminAuthentication())
                        .param("status", "PENDING")
                        .param("keyword", "违规"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.list[0].id").value("5"))
                .andExpect(jsonPath("$.data.list[0].status").value("PENDING"))
                .andExpect(jsonPath("$.data.list[0].danmakuContent").value("违规弹幕"));
    }

    @Test
    void listReports_shouldRejectInvalidStatus() throws Exception {
        mockMvc.perform(get("/api/admin/danmaku-reports")
                        .principal(adminAuthentication())
                        .param("status", "UNKNOWN"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40001));
    }

    @Test
    void getReport_shouldReturnNotFound() throws Exception {
        when(service.getReport(99L))
                .thenThrow(new BusinessException(ErrorCode.NOT_FOUND, "举报记录不存在"));

        mockMvc.perform(get("/api/admin/danmaku-reports/99")
                        .principal(adminAuthentication()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(40401));
    }

    @Test
    void review_shouldUseAuthenticatedReviewerId() throws Exception {
        when(service.review(eq(5L), eq(66L), any())).thenReturn(report("APPROVED"));

        mockMvc.perform(put("/api/admin/danmaku-reports/5/review")
                        .principal(adminAuthentication())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"result\":\"APPROVED\",\"note\":\"确认违规\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.status").value("APPROVED"));

        verify(service).review(eq(5L), eq(66L), any());
    }

    @Test
    void review_shouldRejectInvalidBody() throws Exception {
        mockMvc.perform(put("/api/admin/danmaku-reports/5/review")
                        .principal(adminAuthentication())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"result\":\"BAN\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40001));
    }

    @Test
    void review_shouldReturnConflictWhenAlreadyReviewed() throws Exception {
        when(service.review(eq(5L), eq(66L), any()))
                .thenThrow(new BusinessException(ErrorCode.REPORT_ALREADY_REVIEWED, "该举报已完成审核"));

        mockMvc.perform(put("/api/admin/danmaku-reports/5/review")
                        .principal(adminAuthentication())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"result\":\"REJECTED\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(40905));
    }

    private UsernamePasswordAuthenticationToken adminAuthentication() {
        return new UsernamePasswordAuthenticationToken("66", null, List.of());
    }

    private AdminDanmakuReportVO report(String status) {
        return new AdminDanmakuReportVO(
                "5", "10", "7", "举报人", null, "违规弹幕", "8", false,
                "1", "视频标题", "cover.jpg", "攻击性内容", null, status,
                LocalDateTime.of(2026, 11, 29, 10, 0), null, null, null, null);
    }
}
