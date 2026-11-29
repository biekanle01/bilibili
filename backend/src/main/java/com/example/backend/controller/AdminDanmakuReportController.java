package com.example.backend.controller;

import com.example.backend.common.ApiResponse;
import com.example.backend.dto.DanmakuReportQuery;
import com.example.backend.dto.ReviewDanmakuReportRequest;
import com.example.backend.service.AdminDanmakuReportService;
import com.example.backend.vo.AdminDanmakuReportVO;
import com.example.backend.vo.PageResult;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 管理员弹幕举报审核接口，仅 ADMIN 角色可访问（由 Spring Security 兜底）。
 */
@RestController
@RequestMapping("/api/admin/danmaku-reports")
@Validated
@RequiredArgsConstructor
@Tag(name = "admin-danmaku-report", description = "管理员弹幕举报审核")
public class AdminDanmakuReportController {

    private final AdminDanmakuReportService adminDanmakuReportService;

    @GetMapping
    @Operation(operationId = "listAdminDanmakuReports", summary = "分页查询弹幕举报")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<PageResult<AdminDanmakuReportVO>> listReports(
            @Valid @ParameterObject @ModelAttribute DanmakuReportQuery query) {
        return ApiResponse.ok(adminDanmakuReportService.pageReports(query));
    }

    @GetMapping("/{id}")
    @Operation(operationId = "getAdminDanmakuReport", summary = "查询弹幕举报详情")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<AdminDanmakuReportVO> getReport(
            @PathVariable @Positive(message = "id 必须为正整数") long id) {
        return ApiResponse.ok(adminDanmakuReportService.getReport(id));
    }

    @PutMapping("/{id}/review")
    @Operation(operationId = "reviewAdminDanmakuReport", summary = "审核弹幕举报")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<AdminDanmakuReportVO> reviewReport(
            @PathVariable @Positive(message = "id 必须为正整数") long id,
            @Valid @RequestBody ReviewDanmakuReportRequest request,
            Authentication authentication) {
        long reviewerUserId = Long.parseLong(authentication.getName());
        return ApiResponse.ok(adminDanmakuReportService.review(id, reviewerUserId, request));
    }
}
