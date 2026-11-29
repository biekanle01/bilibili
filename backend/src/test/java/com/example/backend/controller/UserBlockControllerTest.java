package com.example.backend.controller;

import com.example.backend.common.BusinessException;
import com.example.backend.common.ErrorCode;
import com.example.backend.common.GlobalExceptionHandler;
import com.example.backend.service.UserBlockService;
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

class UserBlockControllerTest {

    private final UserBlockService blockService = mock(UserBlockService.class);

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new UserBlockController(blockService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void blockUser_shouldUseAuthenticatedUserId() throws Exception {
        mockMvc.perform(post("/api/users/2/block").principal(authenticated("1")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        verify(blockService).block(1L, 2L);
    }

    @Test
    void blockUser_shouldRejectSelfBlock() throws Exception {
        doThrow(new BusinessException(ErrorCode.BAD_REQUEST, "不能拉黑自己"))
                .when(blockService).block(1L, 1L);

        mockMvc.perform(post("/api/users/1/block").principal(authenticated("1")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ErrorCode.BAD_REQUEST.getCode()));
    }

    @Test
    void unblockUser_shouldUseAuthenticatedUserId() throws Exception {
        mockMvc.perform(delete("/api/users/2/block").principal(authenticated("1")))
                .andExpect(status().isOk());

        verify(blockService).unblock(1L, 2L);
    }

    @Test
    void listMyBlockedUsers_shouldReturnPagedUsers() throws Exception {
        when(blockService.pageBlocked(1L, 2, 10))
                .thenReturn(new PageResult<>(List.of(summary("3")), 2, 10, 11, false));

        mockMvc.perform(get("/api/users/me/blocked?page=2").principal(authenticated("1")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.list[0].id").value("3"))
                .andExpect(jsonPath("$.data.page").value(2));

        verify(blockService).pageBlocked(1L, 2, 10);
    }

    private UserSummaryVO summary(String id) {
        return new UserSummaryVO(id, "用户" + id, "https://example.com/avatar.jpg", "简介", false);
    }

    private UsernamePasswordAuthenticationToken authenticated(String userId) {
        return new UsernamePasswordAuthenticationToken(userId, null, List.of());
    }
}
