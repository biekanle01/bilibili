package com.example.backend.controller;

import com.example.backend.common.ApiResponse;
import com.example.backend.dto.NotificationPageQuery;
import com.example.backend.service.NotificationService;
import com.example.backend.vo.NotificationVO;
import com.example.backend.vo.PageResult;
import com.example.backend.vo.UnreadCountVO;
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
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 站内通知接口：全部需要登录，用户范围只取 JWT 当前用户。
 */
@RestController
@RequestMapping("/api/notifications")
@Validated
@RequiredArgsConstructor
@Tag(name = "notification", description = "站内通知")
public class NotificationController {

    private final NotificationService notificationService;

    @GetMapping
    @Operation(operationId = "listNotifications", summary = "分页查询当前用户通知")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<PageResult<NotificationVO>> listNotifications(
            @Valid @ParameterObject @ModelAttribute NotificationPageQuery query,
            Authentication authentication) {
        return ApiResponse.ok(notificationService.pageNotifications(
                currentUserId(authentication), query.getPage(), query.getSize()));
    }

    @GetMapping("/unread-count")
    @Operation(operationId = "getUnreadNotificationCount", summary = "获取当前用户未读通知数量")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<UnreadCountVO> getUnreadCount(Authentication authentication) {
        return ApiResponse.ok(new UnreadCountVO(
                notificationService.countUnread(currentUserId(authentication))));
    }

    @PutMapping("/{notificationId}/read")
    @Operation(operationId = "markNotificationRead", summary = "标记单条通知为已读")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<Void> markRead(
            @PathVariable @Positive(message = "notificationId 必须为正整数") long notificationId,
            Authentication authentication) {
        notificationService.markRead(notificationId, currentUserId(authentication));
        return ApiResponse.ok(null);
    }

    @PutMapping("/read-all")
    @Operation(operationId = "markAllNotificationsRead", summary = "标记当前用户全部通知为已读")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<Void> markAllRead(Authentication authentication) {
        notificationService.markAllRead(currentUserId(authentication));
        return ApiResponse.ok(null);
    }

    private long currentUserId(Authentication authentication) {
        return Long.parseLong(authentication.getName());
    }
}
