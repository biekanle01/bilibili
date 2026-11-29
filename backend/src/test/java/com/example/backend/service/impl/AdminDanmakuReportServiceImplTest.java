package com.example.backend.service.impl;

import com.example.backend.common.BusinessException;
import com.example.backend.common.ErrorCode;
import com.example.backend.dto.AdminDanmakuReportRow;
import com.example.backend.dto.DanmakuReportQuery;
import com.example.backend.dto.ReviewDanmakuReportRequest;
import com.example.backend.mapper.VideoDanmakuMapper;
import com.example.backend.mapper.VideoDanmakuReportMapper;
import com.example.backend.vo.AdminDanmakuReportVO;
import com.example.backend.vo.PageResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AdminDanmakuReportServiceImplTest {

    private VideoDanmakuReportMapper reportMapper;
    private VideoDanmakuMapper danmakuMapper;
    private AdminDanmakuReportServiceImpl service;

    @BeforeEach
    void setUp() {
        reportMapper = mock(VideoDanmakuReportMapper.class);
        danmakuMapper = mock(VideoDanmakuMapper.class);
        service = new AdminDanmakuReportServiceImpl(reportMapper, danmakuMapper);
    }

    @Test
    void pageReports_shouldUseServerSidePaginationAndFilters() {
        DanmakuReportQuery query = new DanmakuReportQuery();
        query.setPage(2);
        query.setSize(10);
        query.setStatus("PENDING");
        query.setReason("攻击性内容");
        query.setKeyword("100%");
        when(reportMapper.countReports("PENDING", "攻击性内容", "100/%")).thenReturn(25L);
        when(reportMapper.selectReportPage("PENDING", "攻击性内容", "100/%", 10L, 10))
                .thenReturn(List.of(row(1L, "PENDING")));

        PageResult<AdminDanmakuReportVO> result = service.pageReports(query);

        assertThat(result.total()).isEqualTo(25);
        assertThat(result.page()).isEqualTo(2);
        assertThat(result.hasMore()).isTrue();
        assertThat(result.list()).hasSize(1);
        assertThat(result.list().get(0).id()).isEqualTo("1");
        assertThat(result.list().get(0).reporterNickname()).isEqualTo("举报人");
        assertThat(result.list().get(0).videoTitle()).isEqualTo("视频标题");
    }

    @Test
    void pageReports_shouldSkipQueryWhenEmpty() {
        when(reportMapper.countReports(isNull(), isNull(), isNull())).thenReturn(0L);

        PageResult<AdminDanmakuReportVO> result = service.pageReports(new DanmakuReportQuery());

        assertThat(result.list()).isEmpty();
        assertThat(result.total()).isZero();
        verify(reportMapper, never())
                .selectReportPage(any(), any(), any(), anyLong(), anyInt());
    }

    @Test
    void getReport_shouldReturnNotFoundWhenMissing() {
        when(reportMapper.selectReportDetail(99L)).thenReturn(null);

        assertError(() -> service.getReport(99L), ErrorCode.NOT_FOUND);
    }

    @Test
    void review_approvedShouldDeleteDanmakuAndRecordReviewer() {
        when(reportMapper.selectReportDetail(5L))
                .thenReturn(row(5L, "PENDING"), row(5L, "APPROVED"));
        when(reportMapper.reviewReport(eq(5L), eq("APPROVED"), eq(66L), eq("确认违规"), any()))
                .thenReturn(1);

        AdminDanmakuReportVO result = service.review(
                5L, 66L, new ReviewDanmakuReportRequest("APPROVED", "确认违规"));

        assertThat(result.status()).isEqualTo("APPROVED");
        verify(danmakuMapper).deleteById(10L);

        ArgumentCaptor<LocalDateTime> timeCaptor = ArgumentCaptor.forClass(LocalDateTime.class);
        verify(reportMapper).reviewReport(eq(5L), eq("APPROVED"), eq(66L), eq("确认违规"),
                timeCaptor.capture());
        assertThat(timeCaptor.getValue()).isNotNull();
    }

    @Test
    void review_rejectedShouldKeepDanmaku() {
        when(reportMapper.selectReportDetail(5L))
                .thenReturn(row(5L, "PENDING"), row(5L, "REJECTED"));
        when(reportMapper.reviewReport(eq(5L), eq("REJECTED"), eq(66L), isNull(), any()))
                .thenReturn(1);

        AdminDanmakuReportVO result = service.review(
                5L, 66L, new ReviewDanmakuReportRequest("REJECTED", "  "));

        assertThat(result.status()).isEqualTo("REJECTED");
        verify(danmakuMapper, never()).deleteById(anyLong());
    }

    @Test
    void review_shouldRejectAlreadyReviewed() {
        when(reportMapper.selectReportDetail(5L)).thenReturn(row(5L, "APPROVED"));

        assertError(() -> service.review(
                5L, 66L, new ReviewDanmakuReportRequest("APPROVED", null)),
                ErrorCode.REPORT_ALREADY_REVIEWED);
        verify(reportMapper, never()).reviewReport(anyLong(), anyString(), anyLong(), any(), any());
        verify(danmakuMapper, never()).deleteById(anyLong());
    }

    @Test
    void review_shouldRejectConcurrentReviewWhenConditionalUpdateFails() {
        when(reportMapper.selectReportDetail(5L)).thenReturn(row(5L, "PENDING"));
        when(reportMapper.reviewReport(eq(5L), eq("APPROVED"), eq(66L), isNull(), any()))
                .thenReturn(0);

        assertError(() -> service.review(
                5L, 66L, new ReviewDanmakuReportRequest("APPROVED", null)),
                ErrorCode.REPORT_ALREADY_REVIEWED);
        verify(danmakuMapper, never()).deleteById(anyLong());
    }

    @Test
    void review_shouldRejectInvalidResultAndLongNote() {
        assertError(() -> service.review(
                5L, 66L, new ReviewDanmakuReportRequest("PENDING", null)),
                ErrorCode.BAD_REQUEST);
        assertError(() -> service.review(
                5L, 66L, new ReviewDanmakuReportRequest("APPROVED", "a".repeat(501))),
                ErrorCode.BAD_REQUEST);
        verify(reportMapper, never()).selectReportDetail(anyLong());
    }

    private AdminDanmakuReportRow row(long id, String status) {
        AdminDanmakuReportRow row = new AdminDanmakuReportRow();
        row.setId(id);
        row.setDanmakuId(10L);
        row.setReporterUserId(7L);
        row.setReporterNickname("举报人");
        row.setReporterAvatarUrl(null);
        row.setDanmakuContent("违规弹幕");
        row.setDanmakuUserId(8L);
        row.setDanmakuDeleted(0);
        row.setVideoId(1L);
        row.setVideoTitle("视频标题");
        row.setVideoCoverUrl("cover.jpg");
        row.setReason("攻击性内容");
        row.setDescription("补充说明");
        row.setStatus(status);
        row.setCreatedAt(LocalDateTime.of(2026, 11, 29, 10, 0));
        return row;
    }

    private void assertError(Runnable runnable, ErrorCode expected) {
        assertThatThrownBy(runnable::run)
                .isInstanceOf(BusinessException.class)
                .satisfies(exception -> assertThat(((BusinessException) exception).getErrorCode())
                        .isEqualTo(expected));
    }
}
