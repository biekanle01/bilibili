package com.example.backend.controller;

import com.example.backend.common.BusinessException;
import com.example.backend.common.ErrorCode;
import com.example.backend.common.GlobalExceptionHandler;
import com.example.backend.config.NotificationSseProperties;
import com.example.backend.realtime.NotificationSseService;
import com.example.backend.realtime.NotificationSseTicketService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;

import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class NotificationSseControllerTest {

    private final NotificationSseTicketService ticketService = mock(NotificationSseTicketService.class);
    private final NotificationSseService sseService = mock(NotificationSseService.class);
    private final NotificationSseProperties properties = new NotificationSseProperties();

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        properties.setTicketTtlSeconds(60);
        mockMvc = MockMvcBuilders.standaloneSetup(
                        new NotificationSseController(ticketService, sseService, properties))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void createTicket_shouldUseAuthenticatedUserId() throws Exception {
        when(ticketService.issue(7L)).thenReturn("ticket-1");

        mockMvc.perform(post("/api/notifications/stream-ticket").principal(authenticated("7")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.ticket").value("ticket-1"))
                .andExpect(jsonPath("$.data.expiresInSeconds").value(60));

        verify(ticketService).issue(7L);
    }

    @Test
    void stream_shouldOpenConnectionForTicketOwner() throws Exception {
        when(ticketService.consume("ticket-1")).thenReturn(7L);
        when(sseService.subscribe(7L)).thenReturn(new SseEmitter(60_000L));

        mockMvc.perform(get("/api/notifications/stream?ticket=ticket-1"))
                .andExpect(request().asyncStarted())
                .andExpect(status().isOk());

        verify(ticketService).consume("ticket-1");
        verify(sseService).subscribe(7L);
    }

    @Test
    void stream_shouldRejectInvalidTicket() throws Exception {
        doThrow(new BusinessException(ErrorCode.UNAUTHORIZED, "SSE 连接票据无效"))
                .when(ticketService).consume("bad");

        mockMvc.perform(get("/api/notifications/stream?ticket=bad"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(ErrorCode.UNAUTHORIZED.getCode()));
    }

    @Test
    void stream_shouldRejectMissingTicket() throws Exception {
        mockMvc.perform(get("/api/notifications/stream"))
                .andExpect(status().isBadRequest());
    }

    private UsernamePasswordAuthenticationToken authenticated(String userId) {
        return new UsernamePasswordAuthenticationToken(userId, null, List.of());
    }
}
