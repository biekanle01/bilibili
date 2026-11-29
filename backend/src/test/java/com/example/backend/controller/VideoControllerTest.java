package com.example.backend.controller;

import com.example.backend.common.BusinessException;
import com.example.backend.common.ErrorCode;
import com.example.backend.common.GlobalExceptionHandler;
import com.example.backend.dto.VideoPageQuery;
import com.example.backend.service.VideoService;
import com.example.backend.vo.PageResult;
import com.example.backend.vo.VideoDetailVO;
import com.example.backend.vo.VideoListItemVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class VideoControllerTest {

    private final VideoService videoService = mock(VideoService.class);

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new VideoController(videoService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void listVideos_shouldReturnWrappedPage() throws Exception {
        VideoListItemVO item = new VideoListItemVO("1", "测试视频", "https://example.com/cover/1.jpg",
                183, 12345L, "测试 UP 主", LocalDateTime.of(2026, 11, 20, 21, 30));
        when(videoService.pageVideos(any(VideoPageQuery.class), any()))
                .thenReturn(new PageResult<>(List.of(item), 1, 12, 1, false));

        mockMvc.perform(get("/api/videos"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.list[0].id").value("1"))
                .andExpect(jsonPath("$.data.list[0].title").value("测试视频"))
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.hasMore").value(false));
    }

    @Test
    void listVideos_shouldBindSearchAndFilterParams() throws Exception {
        when(videoService.pageVideos(any(VideoPageQuery.class), any()))
                .thenReturn(new PageResult<>(List.of(), 2, 12, 0, false));

        mockMvc.perform(get("/api/videos")
                        .param("keyword", " Java ")
                        .param("categoryId", "3")
                        .param("sort", "latest")
                        .param("page", "2"))
                .andExpect(status().isOk());

        ArgumentCaptor<VideoPageQuery> captor = ArgumentCaptor.forClass(VideoPageQuery.class);
        verify(videoService).pageVideos(captor.capture(), any());
        assertThat(captor.getValue().getKeyword()).isEqualTo(" Java ");
        assertThat(captor.getValue().getCategoryId()).isEqualTo(3L);
        assertThat(captor.getValue().getSort()).isEqualTo("latest");
        assertThat(captor.getValue().getPage()).isEqualTo(2);
    }

    @Test
    void listVideos_shouldRejectUnsupportedSort() throws Exception {
        mockMvc.perform(get("/api/videos").param("sort", "hot"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ErrorCode.BAD_REQUEST.getCode()));
    }

    @Test
    void listVideos_shouldRejectNonPositiveCategoryId() throws Exception {
        mockMvc.perform(get("/api/videos").param("categoryId", "0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ErrorCode.BAD_REQUEST.getCode()));
    }

    @Test
    void listVideos_shouldRejectOutOfRangeSize() throws Exception {
        mockMvc.perform(get("/api/videos").param("size", "0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ErrorCode.BAD_REQUEST.getCode()));
    }

    @Test
    void getVideo_shouldReturnDetail() throws Exception {
        VideoDetailVO detail = new VideoDetailVO("1", "2", "测试视频", "https://example.com/cover/1.jpg",
                "https://example.com/video/1.mp4", 183, 12345L, "测试 UP 主", "测试简介",
                LocalDateTime.of(2026, 11, 20, 21, 30), List.of());
        when(videoService.getVideoDetail(1L)).thenReturn(detail);

        mockMvc.perform(get("/api/videos/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.videoUrl").value("https://example.com/video/1.mp4"));
    }

    @Test
    void getVideo_shouldReturn404WhenMissing() throws Exception {
        when(videoService.getVideoDetail(999L))
                .thenThrow(new BusinessException(ErrorCode.NOT_FOUND, "视频不存在或已删除"));

        mockMvc.perform(get("/api/videos/999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(ErrorCode.NOT_FOUND.getCode()))
                .andExpect(jsonPath("$.message").value("视频不存在或已删除"))
                .andExpect(jsonPath("$.data").doesNotExist());
    }

    @Test
    void incrementPlayCount_shouldReturnLatestCount() throws Exception {
        when(videoService.incrementPlayCount(1L)).thenReturn(12346L);

        mockMvc.perform(post("/api/videos/1/play"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.playCount").value(12346));
    }
}
