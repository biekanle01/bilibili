package com.example.backend.controller;

import com.example.backend.common.BusinessException;
import com.example.backend.common.ErrorCode;
import com.example.backend.common.GlobalExceptionHandler;
import com.example.backend.common.NotificationTargetType;
import com.example.backend.common.NotificationType;
import com.example.backend.service.NotificationService;
import com.example.backend.vo.NotificationVO;
import com.example.backend.vo.PageResult;
import com.example.backend.vo.UnreadCountVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class NotificationControllerTest {

    private final NotificationService notificationService = mock(NotificationService.class);

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new NotificationController(notificationService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void listNotifications_shouldUseAuthenticatedUserId() throws Exception {
        when(notificationService.pageNotifications(7L, 2, 10))
                .thenReturn(new PageResult<>(List.of(notificationVO()), 2, 10, 11, false));

        mockMvc.perform(get("/api/notifications?page=2&size=10").principal(authenticated("7")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.list[0].id").value("9"))
                .andExpect(jsonPath("$.data.list[0].senderNickname").value("爱丽丝"))
                .andExpect(jsonPath("$.data.list[0].read").value(false))
                .andExpect(jsonPath("$.data.page").value(2));

        verify(notificationService).pageNotifications(7L, 2, 10);
    }

    @Test
    void listNotifications_shouldRejectOutOfRangeSize() throws Exception {
        mockMvc.perform(get("/api/notifications?size=100").principal(authenticated("7")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ErrorCode.BAD_REQUEST.getCode()));
    }

    @Test
    void getUnreadCount_shouldReturnCountForAuthenticatedUser() throws Exception {
        when(notificationService.countUnread(7L)).thenReturn(3L);

        mockMvc.perform(get("/api/notifications/unread-count").principal(authenticated("7")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.unreadCount").value(3));

        verify(notificationService).countUnread(7L);
    }

    @Test
    void markRead_shouldUseAuthenticatedUserId() throws Exception {
        mockMvc.perform(put("/api/notifications/5/read").principal(authenticated("7")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        verify(notificationService).markRead(5L, 7L);
    }

    @Test
    void markRead_shouldReturnForbiddenForOtherRecipient() throws Exception {
        doThrow(new BusinessException(ErrorCode.FORBIDDEN, "无权操作该通知"))
                .when(notificationService).markRead(5L, 7L);

        mockMvc.perform(put("/api/notifications/5/read").principal(authenticated("7")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(ErrorCode.FORBIDDEN.getCode()));
    }

    @Test
    void markAllRead_shouldUseAuthenticatedUserId() throws Exception {
        mockMvc.perform(put("/api/notifications/read-all").principal(authenticated("7")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        verify(notificationService).markAllRead(7L);
    }

    private NotificationVO notificationVO() {
        return new NotificationVO("9", NotificationType.VIDEO_LIKE.name(),
                NotificationTargetType.VIDEO.name(), "10", "10", "1", "爱丽丝",
                "https://example.com/avatar.jpg", null, false,
                LocalDateTime.of(2026, 11, 29, 10, 0));
    }

    private UsernamePasswordAuthenticationToken authenticated(String userId) {
        return new UsernamePasswordAuthenticationToken(userId, null, List.of());
    }
}
