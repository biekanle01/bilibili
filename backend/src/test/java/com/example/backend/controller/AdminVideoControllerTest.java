package com.example.backend.controller;

import com.example.backend.common.BusinessException;
import com.example.backend.common.ErrorCode;
import com.example.backend.common.GlobalExceptionHandler;
import com.example.backend.dto.RestoreVideoRequest;
import com.example.backend.dto.TakedownVideoRequest;
import com.example.backend.service.AdminVideoService;
import com.example.backend.vo.AdminVideoDetailVO;
import com.example.backend.vo.AdminVideoListVO;
import com.example.backend.vo.AdminVideoOperationVO;
import com.example.backend.vo.PageResult;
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
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AdminVideoControllerTest {

    private final AdminVideoService service = mock(AdminVideoService.class);

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new AdminVideoController(service))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void listVideos_shouldReturnPage() throws Exception {
        when(service.pageVideos(any())).thenReturn(
                new PageResult<>(List.of(listVideo()), 1, 20, 1, false));

        mockMvc.perform(get("/api/admin/videos")
                        .principal(adminAuthentication())
                        .param("title", "测试")
                        .param("reviewStatus", "APPROVED")
                        .param("visibilityStatus", "VISIBLE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.list[0].id").value("100"))
                .andExpect(jsonPath("$.data.list[0].userId").value("9"))
                .andExpect(jsonPath("$.data.list[0].visibilityStatus").value("VISIBLE"));
    }

    @Test
    void listVideos_shouldRejectInvalidStatus() throws Exception {
        mockMvc.perform(get("/api/admin/videos")
                        .principal(adminAuthentication())
                        .param("visibilityStatus", "DELETED"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40001));
    }

    @Test
    void listVideos_shouldRejectInvalidVideoId() throws Exception {
        mockMvc.perform(get("/api/admin/videos")
                        .principal(adminAuthentication())
                        .param("videoId", "0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40001));
    }

    @Test
    void getVideo_shouldReturnNotFound() throws Exception {
        when(service.getVideoDetail(99L))
                .thenThrow(new BusinessException(ErrorCode.NOT_FOUND, "视频不存在或已删除"));

        mockMvc.perform(get("/api/admin/videos/99")
                        .principal(adminAuthentication()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(40401));
    }

    @Test
    void takedownVideo_shouldUseAuthenticatedAdminId() throws Exception {
        when(service.takedownVideo(eq(100L), eq(66L), any(TakedownVideoRequest.class)))
                .thenReturn(detail("HIDDEN"));

        mockMvc.perform(post("/api/admin/videos/100/takedown")
                        .principal(adminAuthentication())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"发布违规内容\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.visibilityStatus").value("HIDDEN"));

        verify(service).takedownVideo(eq(100L), eq(66L), any(TakedownVideoRequest.class));
    }

    @Test
    void takedownVideo_shouldRejectMissingReason() throws Exception {
        mockMvc.perform(post("/api/admin/videos/100/takedown")
                        .principal(adminAuthentication())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"  \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40001));
    }

    @Test
    void restoreVideo_shouldAllowEmptyBody() throws Exception {
        when(service.restoreVideo(eq(100L), eq(66L), isNull())).thenReturn(detail("VISIBLE"));

        mockMvc.perform(post("/api/admin/videos/100/restore")
                        .principal(adminAuthentication()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.visibilityStatus").value("VISIBLE"));

        verify(service).restoreVideo(eq(100L), eq(66L), isNull());
    }

    @Test
    void listOperations_shouldReturnPage() throws Exception {
        when(service.pageOperations(100L, 1, 20)).thenReturn(
                new PageResult<>(List.of(new AdminVideoOperationVO(
                        "1", "100", "66", "管理员", "TAKEDOWN", "违规",
                        LocalDateTime.of(2026, 11, 29, 10, 0))), 1, 20, 1, false));

        mockMvc.perform(get("/api/admin/videos/100/operations")
                        .principal(adminAuthentication()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.list[0].operationType").value("TAKEDOWN"))
                .andExpect(jsonPath("$.data.list[0].adminUserId").value("66"));
    }

    private UsernamePasswordAuthenticationToken adminAuthentication() {
        return new UsernamePasswordAuthenticationToken("66", null, List.of());
    }

    private AdminVideoListVO listVideo() {
        return new AdminVideoListVO("100", "https://example.com/cover.jpg", "测试视频",
                "9", "投稿者", LocalDateTime.of(2026, 11, 20, 10, 0),
                "APPROVED", "COMPLETED", "VISIBLE");
    }

    private AdminVideoDetailVO detail(String visibilityStatus) {
        return new AdminVideoDetailVO("100", "测试视频", "简介", "https://example.com/cover.jpg",
                "https://example.com/video.mp4", 120, "9", "投稿者", "uploader", null,
                LocalDateTime.of(2026, 11, 20, 10, 0), "5", "科技",
                "APPROVED", "COMPLETED", null, visibilityStatus, 10, 2, 3, List.of());
    }
}
