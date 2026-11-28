package com.example.backend.controller;

import com.example.backend.common.BusinessException;
import com.example.backend.common.ErrorCode;
import com.example.backend.common.GlobalExceptionHandler;
import com.example.backend.service.VideoLikeService;
import com.example.backend.vo.LikeStatusVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class LikeControllerTest {

    private final VideoLikeService likeService = mock(VideoLikeService.class);

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new LikeController(likeService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void getStatus_shouldReturnAnonymousFalse() throws Exception {
        when(likeService.getStatus(1L, null)).thenReturn(new LikeStatusVO(false, 10L));

        mockMvc.perform(get("/api/videos/1/like"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.liked").value(false))
                .andExpect(jsonPath("$.data.likeCount").value(10));

        verify(likeService).getStatus(1L, null);
    }

    @Test
    void getStatus_shouldUseAuthenticatedUserId() throws Exception {
        when(likeService.getStatus(1L, 7L)).thenReturn(new LikeStatusVO(true, 10L));

        mockMvc.perform(get("/api/videos/1/like").principal(authenticated("7")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.liked").value(true));

        verify(likeService).getStatus(1L, 7L);
    }

    @Test
    void likeVideo_shouldUseAuthenticatedUserId() throws Exception {
        when(likeService.like(1L, 7L)).thenReturn(new LikeStatusVO(true, 11L));

        mockMvc.perform(post("/api/videos/1/like").principal(authenticated("7")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.liked").value(true))
                .andExpect(jsonPath("$.data.likeCount").value(11));

        verify(likeService).like(1L, 7L);
    }

    @Test
    void unlikeVideo_shouldUseAuthenticatedUserId() throws Exception {
        when(likeService.unlike(1L, 7L)).thenReturn(new LikeStatusVO(false, 10L));

        mockMvc.perform(delete("/api/videos/1/like").principal(authenticated("7")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.liked").value(false))
                .andExpect(jsonPath("$.data.likeCount").value(10));

        verify(likeService).unlike(1L, 7L);
    }

    @Test
    void likeVideo_shouldReturn404WhenVideoMissing() throws Exception {
        when(likeService.like(9L, 7L))
                .thenThrow(new BusinessException(ErrorCode.NOT_FOUND, "视频不存在或已删除"));

        mockMvc.perform(post("/api/videos/9/like").principal(authenticated("7")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(ErrorCode.NOT_FOUND.getCode()))
                .andExpect(jsonPath("$.message").value("视频不存在或已删除"));
    }

    private UsernamePasswordAuthenticationToken authenticated(String userId) {
        return new UsernamePasswordAuthenticationToken(userId, null, List.of());
    }
}
