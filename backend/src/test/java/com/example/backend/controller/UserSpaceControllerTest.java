package com.example.backend.controller;

import com.example.backend.common.BusinessException;
import com.example.backend.common.ErrorCode;
import com.example.backend.common.GlobalExceptionHandler;
import com.example.backend.service.UserSpaceService;
import com.example.backend.vo.PageResult;
import com.example.backend.vo.SpaceProfileVO;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class UserSpaceControllerTest {

    private final UserSpaceService spaceService = mock(UserSpaceService.class);

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new UserSpaceController(spaceService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void getUserSpace_shouldAllowAnonymous() throws Exception {
        when(spaceService.getSpaceProfile(2L, null)).thenReturn(profile(false, false));

        mockMvc.perform(get("/api/users/2/space"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.id").value("2"))
                .andExpect(jsonPath("$.data.followed").value(false))
                .andExpect(jsonPath("$.data.self").value(false));

        verify(spaceService).getSpaceProfile(2L, null);
    }

    @Test
    void getUserSpace_shouldUseViewerForFollowState() throws Exception {
        when(spaceService.getSpaceProfile(2L, 1L)).thenReturn(profile(true, false));

        mockMvc.perform(get("/api/users/2/space").principal(authenticated("1")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.followed").value(true));

        verify(spaceService).getSpaceProfile(2L, 1L);
    }

    @Test
    void getUserSpace_shouldReturn404ForMissingUser() throws Exception {
        when(spaceService.getSpaceProfile(9L, null))
                .thenThrow(new BusinessException(ErrorCode.NOT_FOUND, "用户不存在或已注销"));

        mockMvc.perform(get("/api/users/9/space"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(ErrorCode.NOT_FOUND.getCode()));
    }

    @Test
    void listUserVideos_shouldReturnPagedVideos() throws Exception {
        VideoListItemVO item = new VideoListItemVO("3", "视频三", "https://example.com/cover/3.jpg",
                120, 100L, "UP 主", LocalDateTime.of(2026, 11, 29, 10, 0));
        when(spaceService.pageUserVideos(2L, 1, 10, null))
                .thenReturn(new PageResult<>(List.of(item), 1, 10, 1, false));

        mockMvc.perform(get("/api/users/2/videos"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.list[0].id").value("3"))
                .andExpect(jsonPath("$.data.total").value(1));

        verify(spaceService).pageUserVideos(2L, 1, 10, null);
    }

    @Test
    void listUserVideos_shouldRejectOutOfRangeSize() throws Exception {
        mockMvc.perform(get("/api/users/2/videos?size=0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ErrorCode.BAD_REQUEST.getCode()));
    }

    private SpaceProfileVO profile(boolean followed, boolean self) {
        return new SpaceProfileVO("2", "UP 主", "https://example.com/avatar.jpg", "简介",
                LocalDateTime.of(2026, 11, 29, 10, 0), 3, 4, 5, followed, self, false, false);
    }

    private UsernamePasswordAuthenticationToken authenticated(String userId) {
        return new UsernamePasswordAuthenticationToken(userId, null, List.of());
    }
}
