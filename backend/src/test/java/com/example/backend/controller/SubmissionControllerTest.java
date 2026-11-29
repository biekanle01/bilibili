package com.example.backend.controller;

import com.example.backend.common.BusinessException;
import com.example.backend.common.ErrorCode;
import com.example.backend.common.GlobalExceptionHandler;
import com.example.backend.service.VideoManagementService;
import com.example.backend.vo.PageResult;
import com.example.backend.vo.VideoManagementVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class SubmissionControllerTest {

    private final VideoManagementService managementService = mock(VideoManagementService.class);

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new SubmissionController(managementService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void listMySubmissions_shouldUseAuthenticatedUserId() throws Exception {
        when(managementService.pageMyVideos(eq(7L), any()))
                .thenReturn(new PageResult<>(List.of(vo()), 1, 10, 1, false));

        mockMvc.perform(get("/api/users/me/submissions").principal(authenticated("7")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.list[0].id").value("1"))
                .andExpect(jsonPath("$.data.list[0].likeCount").value(3))
                .andExpect(jsonPath("$.data.total").value(1));
    }

    @Test
    void listMySubmissions_shouldRejectOutOfRangeSize() throws Exception {
        mockMvc.perform(get("/api/users/me/submissions?size=100").principal(authenticated("7")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ErrorCode.BAD_REQUEST.getCode()));
    }

    @Test
    void updateMyVideo_shouldUseAuthenticatedUserId() throws Exception {
        when(managementService.updateVideo(eq(7L), eq(1L), any())).thenReturn(vo());

        mockMvc.perform(put("/api/videos/1")
                        .principal(authenticated("7"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"新标题\",\"description\":\"简介\",\"categoryId\":3}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.title").value("测试视频"));

        verify(managementService).updateVideo(eq(7L), eq(1L), any());
    }

    @Test
    void updateMyVideo_shouldRejectInvalidBody() throws Exception {
        mockMvc.perform(put("/api/videos/1")
                        .principal(authenticated("7"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"\",\"categoryId\":3}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ErrorCode.BAD_REQUEST.getCode()));
    }

    @Test
    void updateMyVideo_shouldReturn403ForOtherUsersVideo() throws Exception {
        when(managementService.updateVideo(eq(7L), eq(1L), any()))
                .thenThrow(new BusinessException(ErrorCode.FORBIDDEN, "无权操作该视频"));

        mockMvc.perform(put("/api/videos/1")
                        .principal(authenticated("7"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"标题\",\"description\":\"简介\",\"categoryId\":3}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(ErrorCode.FORBIDDEN.getCode()));
    }

    @Test
    void deleteMyVideo_shouldUseAuthenticatedUserId() throws Exception {
        mockMvc.perform(delete("/api/videos/1").principal(authenticated("7")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        verify(managementService).deleteVideo(7L, 1L);
    }

    @Test
    void deleteMyVideo_shouldReturn404WhenMissing() throws Exception {
        doThrow(new BusinessException(ErrorCode.NOT_FOUND, "视频不存在或已删除"))
                .when(managementService).deleteVideo(7L, 9L);

        mockMvc.perform(delete("/api/videos/9").principal(authenticated("7")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(ErrorCode.NOT_FOUND.getCode()));
    }

    private VideoManagementVO vo() {
        return new VideoManagementVO("1", "测试视频", "简介", "https://example.com/cover.jpg",
                120, 100L, 3L, "3", "COMPLETED", null,
                LocalDateTime.of(2026, 11, 29, 10, 0));
    }

    private UsernamePasswordAuthenticationToken authenticated(String userId) {
        return new UsernamePasswordAuthenticationToken(userId, null, List.of());
    }
}
