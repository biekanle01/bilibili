package com.example.backend.controller;

import com.example.backend.common.ApiResponse;
import com.example.backend.service.AdminDashboardService;
import com.example.backend.vo.AdminDashboardVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 管理首页概览接口，ADMIN 与 SUPER_ADMIN 均可访问。
 */
@RestController
@RequestMapping("/api/admin/dashboard")
@RequiredArgsConstructor
@Tag(name = "admin-dashboard", description = "管理员首页概览")
public class AdminDashboardController {

    private final AdminDashboardService adminDashboardService;

    @GetMapping
    @Operation(operationId = "getAdminDashboard", summary = "获取管理首页统计与最近动态")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<AdminDashboardVO> getOverview() {
        return ApiResponse.ok(adminDashboardService.getOverview());
    }
}
