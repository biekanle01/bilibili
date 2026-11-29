package com.example.backend.controller;

import com.example.backend.common.ApiResponse;
import com.example.backend.dto.AdminCommentQuery;
import com.example.backend.dto.AdminDeleteCommentRequest;
import com.example.backend.service.AdminCommentService;
import com.example.backend.vo.AdminCommentDetailVO;
import com.example.backend.vo.AdminCommentListVO;
import com.example.backend.vo.AdminCommentOperationVO;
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
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 管理员评论管理接口，仅 ADMIN / SUPER_ADMIN 可访问（由 Spring Security 兜底）。
 */
@RestController
@RequestMapping("/api/admin/comments")
@Validated
@RequiredArgsConstructor
@Tag(name = "admin-comment", description = "管理员评论管理")
public class AdminCommentController {

    private final AdminCommentService adminCommentService;

    @GetMapping
    @Operation(operationId = "listAdminComments", summary = "分页查询评论")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<PageResult<AdminCommentListVO>> listComments(
            @Valid @ParameterObject @ModelAttribute AdminCommentQuery query) {
        return ApiResponse.ok(adminCommentService.pageComments(query));
    }

    @GetMapping("/{id}")
    @Operation(operationId = "getAdminComment", summary = "查询评论详情及上下文")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<AdminCommentDetailVO> getComment(
            @PathVariable @Positive(message = "id 必须为正整数") long id) {
        return ApiResponse.ok(adminCommentService.getComment(id));
    }

    @DeleteMapping("/{id}")
    @Operation(operationId = "deleteAdminComment", summary = "管理员删除评论")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<Void> deleteComment(
            @PathVariable @Positive(message = "id 必须为正整数") long id,
            @Valid @RequestBody AdminDeleteCommentRequest request,
            Authentication authentication) {
        long operatorUserId = Long.parseLong(authentication.getName());
        adminCommentService.deleteComment(id, operatorUserId, request);
        return ApiResponse.ok(null);
    }

    @GetMapping("/{id}/operations")
    @Operation(operationId = "listAdminCommentOperations", summary = "查询评论操作记录")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<List<AdminCommentOperationVO>> listOperations(
            @PathVariable @Positive(message = "id 必须为正整数") long id) {
        return ApiResponse.ok(adminCommentService.listOperations(id));
    }
}
