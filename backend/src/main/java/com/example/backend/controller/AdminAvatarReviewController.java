package com.example.backend.controller;

import com.example.backend.common.ApiResponse;
import com.example.backend.dto.ReviewAvatarRequest;
import com.example.backend.service.AvatarHistoryService;
import com.example.backend.vo.AvatarHistoryVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 管理员人工头像审核入口。受 /api/admin/** 角色规则保护。
 */
@RestController
@RequestMapping("/api/admin/users/{userId}/avatar-history")
@RequiredArgsConstructor
@Tag(name = "admin-avatar", description = "头像人工审核")
public class AdminAvatarReviewController {

    private final AvatarHistoryService avatarHistoryService;

    @GetMapping
    @Operation(operationId = "adminListAvatarHistory", summary = "查询指定用户头像历史")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<List<AvatarHistoryVO>> list(@PathVariable("userId") long userId) {
        return ApiResponse.ok(avatarHistoryService.list(userId));
    }

    @PutMapping("/{historyId}/review")
    @Operation(operationId = "adminReviewAvatar", summary = "审核指定头像")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<AvatarHistoryVO> review(@PathVariable("userId") long userId,
                                               @PathVariable("historyId") long historyId,
                                               @Valid @RequestBody ReviewAvatarRequest request) {
        return ApiResponse.ok(avatarHistoryService.review(userId, historyId,
                request.status(), request.note()));
    }
}
