package com.example.backend.controller;

import com.example.backend.common.BusinessException;
import com.example.backend.common.ErrorCode;
import com.example.backend.common.GlobalExceptionHandler;
import com.example.backend.service.VideoFavoriteService;
import com.example.backend.vo.FavoriteStatusVO;
import com.example.backend.vo.PageResult;
import com.example.backend.vo.VideoListItemVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class FavoriteControllerTest {

    private final VideoFavoriteService favoriteService = mock(VideoFavoriteService.class);

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new FavoriteController(favoriteService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void getStatus_shouldReturnAnonymousFalse() throws Exception {
        when(favoriteService.getStatus(1L, null)).thenReturn(new FavoriteStatusVO(false, 10L, null));

        mockMvc.perform(get("/api/videos/1/favorite"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.favorited").value(false))
                .andExpect(jsonPath("$.data.favoriteCount").value(10));

        verify(favoriteService).getStatus(1L, null);
    }

    @Test
    void getStatus_shouldUseAuthenticatedUserId() throws Exception {
        when(favoriteService.getStatus(1L, 7L)).thenReturn(new FavoriteStatusVO(true, 10L, "5"));

        mockMvc.perform(get("/api/videos/1/favorite").principal(authenticated("7")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.favorited").value(true));

        verify(favoriteService).getStatus(1L, 7L);
    }

    @Test
    void favoriteVideo_shouldUseAuthenticatedUserId() throws Exception {
        when(favoriteService.favorite(1L, 7L, null)).thenReturn(new FavoriteStatusVO(true, 11L, "5"));

        mockMvc.perform(post("/api/videos/1/favorite").principal(authenticated("7")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.favorited").value(true))
                .andExpect(jsonPath("$.data.favoriteCount").value(11))
                .andExpect(jsonPath("$.data.folderId").value("5"));

        verify(favoriteService).favorite(1L, 7L, null);
    }

    @Test
    void favoriteVideo_shouldPassFolderId() throws Exception {
        when(favoriteService.favorite(1L, 7L, 9L)).thenReturn(new FavoriteStatusVO(true, 11L, "9"));

        mockMvc.perform(post("/api/videos/1/favorite?folderId=9").principal(authenticated("7")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.folderId").value("9"));

        verify(favoriteService).favorite(1L, 7L, 9L);
    }

    @Test
    void moveFavoriteVideo_shouldPassFolderId() throws Exception {
        when(favoriteService.moveFavorite(1L, 7L, 9L))
                .thenReturn(new FavoriteStatusVO(true, 11L, "9"));

        mockMvc.perform(patch("/api/videos/1/favorite")
                        .principal(authenticated("7"))
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .content("{\"folderId\":9}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.folderId").value("9"));

        verify(favoriteService).moveFavorite(1L, 7L, 9L);
    }

    @Test
    void moveFavoriteVideo_shouldRejectMissingFolderId() throws Exception {
        mockMvc.perform(patch("/api/videos/1/favorite")
                        .principal(authenticated("7"))
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ErrorCode.BAD_REQUEST.getCode()));
    }

    @Test
    void unfavoriteVideo_shouldUseAuthenticatedUserId() throws Exception {
        when(favoriteService.unfavorite(1L, 7L)).thenReturn(new FavoriteStatusVO(false, 10L, null));

        mockMvc.perform(delete("/api/videos/1/favorite").principal(authenticated("7")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.favorited").value(false))
                .andExpect(jsonPath("$.data.favoriteCount").value(10));

        verify(favoriteService).unfavorite(1L, 7L);
    }

    @Test
    void favoriteVideo_shouldReturn404WhenVideoMissing() throws Exception {
        when(favoriteService.favorite(9L, 7L, null))
                .thenThrow(new BusinessException(ErrorCode.NOT_FOUND, "视频不存在或已删除"));

        mockMvc.perform(post("/api/videos/9/favorite").principal(authenticated("7")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(ErrorCode.NOT_FOUND.getCode()));
    }

    @Test
    void listMyFavorites_shouldReturnPagedVideos() throws Exception {
        VideoListItemVO item = new VideoListItemVO("3", "测试视频", "https://example.com/cover/3.jpg",
                120, 100L, "UP 主", LocalDateTime.of(2026, 11, 29, 10, 0));
        when(favoriteService.pageFavorites(7L, 1, 12))
                .thenReturn(new PageResult<>(List.of(item), 1, 12, 1, false));

        mockMvc.perform(get("/api/users/me/favorites").principal(authenticated("7")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.list[0].id").value("3"))
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.hasMore").value(false));

        verify(favoriteService).pageFavorites(7L, 1, 12);
    }

    @Test
    void listMyFavorites_shouldRejectOutOfRangeSize() throws Exception {
        mockMvc.perform(get("/api/users/me/favorites?size=0").principal(authenticated("7")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ErrorCode.BAD_REQUEST.getCode()));
    }

    private UsernamePasswordAuthenticationToken authenticated(String userId) {
        return new UsernamePasswordAuthenticationToken(userId, null, List.of());
    }
}
