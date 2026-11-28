package com.example.backend.controller;

import com.example.backend.common.BusinessException;
import com.example.backend.common.ErrorCode;
import com.example.backend.common.GlobalExceptionHandler;
import com.example.backend.service.VideoWatchHistoryService;
import com.example.backend.vo.PageResult;
import com.example.backend.vo.WatchHistoryItemVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class WatchHistoryControllerTest {

    private final VideoWatchHistoryService historyService = mock(VideoWatchHistoryService.class);

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new WatchHistoryController(historyService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void updateWatchHistory_shouldUseAuthenticatedUserId() throws Exception {
        mockMvc.perform(post("/api/videos/1/history")
                        .principal(authenticated("7"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"progressSeconds\":42,\"durationSeconds\":120}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        verify(historyService).saveProgress(1L, 7L, 42, 120);
    }

    @Test
    void updateWatchHistory_shouldRejectInvalidBody() throws Exception {
        mockMvc.perform(post("/api/videos/1/history")
                        .principal(authenticated("7"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"progressSeconds\":-1,\"durationSeconds\":120}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ErrorCode.BAD_REQUEST.getCode()));

        verify(historyService, never()).saveProgress(anyLong(), anyLong(), anyInt(), anyInt());
    }

    @Test
    void updateWatchHistory_shouldReturn404WhenVideoMissing() throws Exception {
        doThrow(new BusinessException(ErrorCode.NOT_FOUND, "视频不存在或已删除"))
                .when(historyService).saveProgress(9L, 7L, 10, 100);

        mockMvc.perform(post("/api/videos/9/history")
                        .principal(authenticated("7"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"progressSeconds\":10,\"durationSeconds\":100}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(ErrorCode.NOT_FOUND.getCode()));
    }

    @Test
    void listMyWatchHistory_shouldReturnPagedItems() throws Exception {
        when(historyService.pageHistory(7L, 1, 10))
                .thenReturn(new PageResult<>(List.of(item()), 1, 10, 1, false));

        mockMvc.perform(get("/api/users/me/history").principal(authenticated("7")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.list[0].videoId").value("1"))
                .andExpect(jsonPath("$.data.list[0].progressSeconds").value(30))
                .andExpect(jsonPath("$.data.total").value(1));

        verify(historyService).pageHistory(7L, 1, 10);
    }

    @Test
    void listMyWatchHistory_shouldRejectOutOfRangeSize() throws Exception {
        mockMvc.perform(get("/api/users/me/history?size=0").principal(authenticated("7")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ErrorCode.BAD_REQUEST.getCode()));
    }

    @Test
    void getMyWatchHistory_shouldReturnRecord() throws Exception {
        when(historyService.getHistory(1L, 7L)).thenReturn(item());

        mockMvc.perform(get("/api/users/me/history/1").principal(authenticated("7")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.progressSeconds").value(30));

        verify(historyService).getHistory(1L, 7L);
    }

    @Test
    void deleteMyWatchHistory_shouldUseAuthenticatedUserId() throws Exception {
        mockMvc.perform(delete("/api/users/me/history/1").principal(authenticated("7")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        verify(historyService).deleteHistory(1L, 7L);
    }

    @Test
    void clearMyWatchHistory_shouldUseAuthenticatedUserId() throws Exception {
        mockMvc.perform(delete("/api/users/me/history").principal(authenticated("7")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        verify(historyService).clearHistory(7L);
    }

    private WatchHistoryItemVO item() {
        return new WatchHistoryItemVO("1001", "1", "测试视频", "https://example.com/cover/1.jpg",
                "UP 主", 120, 30, LocalDateTime.of(2026, 11, 29, 10, 0));
    }

    private UsernamePasswordAuthenticationToken authenticated(String userId) {
        return new UsernamePasswordAuthenticationToken(userId, null, List.of());
    }
}
