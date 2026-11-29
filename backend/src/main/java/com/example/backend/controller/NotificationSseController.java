package com.example.backend.controller;

import com.example.backend.common.ApiResponse;
import com.example.backend.config.NotificationSseProperties;
import com.example.backend.realtime.NotificationSseService;
import com.example.backend.realtime.NotificationSseTicketService;
import com.example.backend.vo.SseTicketVO;
import io.swagger.v3.oas.annotations.Hidden;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * 站内通知 SSE 接口：JWT 换取一次性票据，EventSource 凭票据建立长连接。
 * 连接用户只来自票据绑定的 JWT 用户，URL 中不接收 userId。
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "notification", description = "站内通知")
public class NotificationSseController {

    private final NotificationSseTicketService ticketService;
    private final NotificationSseService sseService;
    private final NotificationSseProperties properties;

    @PostMapping("/api/notifications/stream-ticket")
    @Operation(operationId = "createNotificationStreamTicket", summary = "获取通知 SSE 连接票据")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<SseTicketVO> createStreamTicket(Authentication authentication) {
        long userId = Long.parseLong(authentication.getName());
        String ticket = ticketService.issue(userId);
        return ApiResponse.ok(new SseTicketVO(ticket, properties.getTicketTtlSeconds()));
    }

    @Hidden
    @GetMapping(value = "/api/notifications/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(@RequestParam("ticket") String ticket, HttpServletResponse response) {
        long userId = ticketService.consume(ticket);
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-cache");
        response.setHeader("X-Accel-Buffering", "no");
        return sseService.subscribe(userId);
    }
}
