package com.example.backend.controller;

import com.example.backend.common.BusinessException;
import com.example.backend.common.ErrorCode;
import com.example.backend.common.GlobalExceptionHandler;
import com.example.backend.service.VideoCoverService;
import com.example.backend.vo.CoverUploadVO;
import com.example.backend.vo.VideoManagementVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class VideoCoverControllerTest {

    private final VideoCoverService videoCoverService = mock(VideoCoverService.class);

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new VideoCoverController(videoCoverService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void uploadDraftCover_shouldUseAuthenticatedUserId() throws Exception {
        when(videoCoverService.uploadDraftCover(eq(7L), any()))
                .thenReturn(new CoverUploadVO("http://localhost:9000/bilibili-media/covers/custom/7/a.png"));
        MockMultipartFile file = new MockMultipartFile("file", "cover.png", "image/png",
                new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47});

        mockMvc.perform(multipart("/api/videos/cover").file(file).principal(authenticated("7")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.coverUrl")
                        .value("http://localhost:9000/bilibili-media/covers/custom/7/a.png"));
    }

    @Test
    void replaceCover_shouldUseAuthenticatedUserId() throws Exception {
        when(videoCoverService.replaceCover(eq(7L), eq(1L), any())).thenReturn(vo());
        MockMultipartFile file = new MockMultipartFile("file", "cover.png", "image/png",
                new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47});

        mockMvc.perform(multipart(HttpMethod.PUT, "/api/videos/1/cover")
                        .file(file).principal(authenticated("7")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value("1"));
    }

    @Test
    void replaceCover_shouldReturn403ForOtherUsersVideo() throws Exception {
        when(videoCoverService.replaceCover(eq(7L), eq(1L), any()))
                .thenThrow(new BusinessException(ErrorCode.FORBIDDEN, "无权操作该视频"));
        MockMultipartFile file = new MockMultipartFile("file", "cover.png", "image/png",
                new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47});

        mockMvc.perform(multipart(HttpMethod.PUT, "/api/videos/1/cover")
                        .file(file).principal(authenticated("7")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(ErrorCode.FORBIDDEN.getCode()));
    }

    @Test
    void extractFrameCover_shouldUseTimeAndUserId() throws Exception {
        when(videoCoverService.extractFrameCover(eq(7L), eq(1L), eq(5))).thenReturn(vo());

        mockMvc.perform(post("/api/videos/1/cover/frame")
                        .principal(authenticated("7"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"timeSec\":5}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value("1"));
    }

    @Test
    void extractFrameCover_shouldRejectNegativeTime() throws Exception {
        mockMvc.perform(post("/api/videos/1/cover/frame")
                        .principal(authenticated("7"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"timeSec\":-1}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ErrorCode.BAD_REQUEST.getCode()));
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
