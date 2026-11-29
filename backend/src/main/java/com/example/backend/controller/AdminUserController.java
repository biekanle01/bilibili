package com.example.backend.controller;

import com.example.backend.common.ApiResponse;
import com.example.backend.dto.AdminUserQuery;
import com.example.backend.dto.BanUserRequest;
import com.example.backend.dto.UnbanUserRequest;
import com.example.backend.service.AdminUserService;
import com.example.backend.vo.AdminUserDetailVO;
import com.example.backend.vo.AdminUserListVO;
import com.example.backend.vo.AdminUserOperationVO;
import com.example.backend.vo.PageResult;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 管理员后台用户管理接口，仅 ADMIN 角色可访问（由 Spring Security 兜底）。
 * 操作管理员身份一律取自认证上下文，不接受请求参数指定。
 */
@RestController
@RequestMapping("/api/admin/users")
@Validated
@RequiredArgsConstructor
@Tag(name = "admin-user", description = "管理员用户管理")
public class AdminUserController {

    private final AdminUserService adminUserService;

    @GetMapping
    @Operation(operationId = "listAdminUsers", summary = "分页查询用户")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<PageResult<AdminUserListVO>> listUsers(
            @Valid @ParameterObject @ModelAttribute AdminUserQuery query) {
        return ApiResponse.ok(adminUserService.pageUsers(query));
    }

    @GetMapping("/{id}")
    @Operation(operationId = "getAdminUser", summary = "查询用户详情")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<AdminUserDetailVO> getUser(
            @PathVariable @Positive(message = "id 必须为正整数") long id) {
        return ApiResponse.ok(adminUserService.getUserDetail(id));
    }

    @PostMapping("/{id}/ban")
    @Operation(operationId = "banAdminUser", summary = "封禁用户")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<AdminUserDetailVO> banUser(
            @PathVariable @Positive(message = "id 必须为正整数") long id,
            @Valid @RequestBody BanUserRequest request,
            Authentication authentication) {
        long adminUserId = Long.parseLong(authentication.getName());
        return ApiResponse.ok(adminUserService.banUser(id, adminUserId, request));
    }

    @PostMapping("/{id}/unban")
    @Operation(operationId = "unbanAdminUser", summary = "解封用户")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<AdminUserDetailVO> unbanUser(
            @PathVariable @Positive(message = "id 必须为正整数") long id,
            @Valid @RequestBody(required = false) UnbanUserRequest request,
            Authentication authentication) {
        long adminUserId = Long.parseLong(authentication.getName());
        return ApiResponse.ok(adminUserService.unbanUser(id, adminUserId, request));
    }

    @GetMapping("/{id}/operations")
    @Operation(operationId = "listAdminUserOperations", summary = "查询用户管理操作记录")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<PageResult<AdminUserOperationVO>> listOperations(
            @PathVariable @Positive(message = "id 必须为正整数") long id,
            @RequestParam(value = "page", defaultValue = "1")
            @Min(value = 1, message = "page 最小为 1") int page,
            @RequestParam(value = "size", defaultValue = "20")
            @Min(value = 1, message = "size 最小为 1")
            @Max(value = 50, message = "size 最大为 50") int size) {
        return ApiResponse.ok(adminUserService.pageOperations(id, page, size));
    }
}
