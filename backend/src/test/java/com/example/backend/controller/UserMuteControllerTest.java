package com.example.backend.controller;

import com.example.backend.common.BusinessException;
import com.example.backend.common.ErrorCode;
import com.example.backend.common.GlobalExceptionHandler;
import com.example.backend.service.UserMuteService;
import com.example.backend.vo.PageResult;
import com.example.backend.vo.UserSummaryVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class UserMuteControllerTest {

    private final UserMuteService muteService = mock(UserMuteService.class);

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new UserMuteController(muteService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void muteUser_shouldUseAuthenticatedUserId() throws Exception {
        mockMvc.perform(post("/api/users/2/mute").principal(authenticated("1")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        verify(muteService).mute(1L, 2L);
    }

    @Test
    void muteUser_shouldRejectSelfMute() throws Exception {
        doThrow(new BusinessException(ErrorCode.BAD_REQUEST, "不能屏蔽自己"))
                .when(muteService).mute(1L, 1L);

        mockMvc.perform(post("/api/users/1/mute").principal(authenticated("1")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ErrorCode.BAD_REQUEST.getCode()));
    }

    @Test
    void unmuteUser_shouldUseAuthenticatedUserId() throws Exception {
        mockMvc.perform(delete("/api/users/2/mute").principal(authenticated("1")))
                .andExpect(status().isOk());

        verify(muteService).unmute(1L, 2L);
    }

    @Test
    void listMyMutedUsers_shouldReturnPagedUsers() throws Exception {
        when(muteService.pageMuted(1L, 1, 10))
                .thenReturn(new PageResult<>(List.of(summary("4")), 1, 10, 1, false));

        mockMvc.perform(get("/api/users/me/muted").principal(authenticated("1")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.list[0].id").value("4"));

        verify(muteService).pageMuted(1L, 1, 10);
    }

    private UserSummaryVO summary(String id) {
        return new UserSummaryVO(id, "用户" + id, "https://example.com/avatar.jpg", "简介", false);
    }

    private UsernamePasswordAuthenticationToken authenticated(String userId) {
        return new UsernamePasswordAuthenticationToken(userId, null, List.of());
    }
}
