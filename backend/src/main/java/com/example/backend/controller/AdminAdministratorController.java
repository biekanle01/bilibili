package com.example.backend.controller;

import com.example.backend.common.ApiResponse;
import com.example.backend.service.AdminAdministratorService;
import com.example.backend.vo.AdminAccountVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 管理员账号只读接口，仅 SUPER_ADMIN 可访问（由 Spring Security 兜底）。
 */
@RestController
@RequestMapping("/api/admin/administrators")
@RequiredArgsConstructor
@Tag(name = "admin-administrator", description = "管理员账号只读查询")
public class AdminAdministratorController {

    private final AdminAdministratorService adminAdministratorService;

    @GetMapping
    @Operation(operationId = "listAdminAdministrators", summary = "查询管理员账号列表")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<List<AdminAccountVO>> listAdministrators() {
        return ApiResponse.ok(adminAdministratorService.listAdministrators());
    }
}
