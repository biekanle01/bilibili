package com.example.backend.controller;

import com.example.backend.common.GlobalExceptionHandler;
import com.example.backend.dto.UploadCompleteRequest;
import com.example.backend.dto.UploadInitRequest;
import com.example.backend.service.VideoUploadTaskService;
import com.example.backend.vo.UploadCompleteVO;
import com.example.backend.vo.UploadInitVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class VideoUploadControllerTest {

    private final VideoUploadTaskService uploadService = mock(VideoUploadTaskService.class);

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new VideoUploadController(uploadService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void initUpload_shouldUseAuthenticatedUserId() throws Exception {
        when(uploadService.initUpload(eq(7L), any()))
                .thenReturn(new UploadInitVO("up1", "http://minio/presigned", 900,
                        Map.of("Content-Type", "video/mp4")));

        mockMvc.perform(post("/api/videos/upload/init")
                        .principal(authenticated("7"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"filename\":\"a.mp4\",\"contentType\":\"video/mp4\",\"fileSize\":1024}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.uploadId").value("up1"))
                .andExpect(jsonPath("$.data.uploadUrl").value("http://minio/presigned"))
                .andExpect(jsonPath("$.data.expiresInSeconds").value(900));

        verify(uploadService).initUpload(eq(7L), any(UploadInitRequest.class));
    }

    @Test
    void initUpload_shouldRejectMissingFilename() throws Exception {
        mockMvc.perform(post("/api/videos/upload/init")
                        .principal(authenticated("7"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"contentType\":\"video/mp4\",\"fileSize\":1024}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40001));
    }

    @Test
    void completeUpload_shouldReturnVideoId() throws Exception {
        when(uploadService.completeUpload(eq(7L), any()))
                .thenReturn(new UploadCompleteVO("42", "http://minio/media/a.mp4"));

        mockMvc.perform(post("/api/videos/upload/complete")
                        .principal(authenticated("7"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"uploadId\":\"up1\",\"title\":\"视频\",\"description\":\"简介\",\"categoryId\":1}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.videoId").value("42"))
                .andExpect(jsonPath("$.data.videoUrl").value("http://minio/media/a.mp4"));

        verify(uploadService).completeUpload(eq(7L), any(UploadCompleteRequest.class));
    }

    @Test
    void completeUpload_shouldRejectBlankTitle() throws Exception {
        mockMvc.perform(post("/api/videos/upload/complete")
                        .principal(authenticated("7"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"uploadId\":\"up1\",\"title\":\"  \",\"categoryId\":1}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40001));
    }

    @Test
    void cancelUpload_shouldPassUploadId() throws Exception {
        mockMvc.perform(delete("/api/videos/upload/up1").principal(authenticated("7")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        verify(uploadService).cancelUpload(7L, "up1");
    }

    private UsernamePasswordAuthenticationToken authenticated(String userId) {
        return new UsernamePasswordAuthenticationToken(userId, null, List.of());
    }
}
