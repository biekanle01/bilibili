package com.example.backend.controller;

import com.example.backend.common.BusinessException;
import com.example.backend.common.ErrorCode;
import com.example.backend.common.GlobalExceptionHandler;
import com.example.backend.service.UserFollowService;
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

class UserFollowControllerTest {

    private final UserFollowService followService = mock(UserFollowService.class);

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new UserFollowController(followService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void followUser_shouldUseAuthenticatedUserId() throws Exception {
        mockMvc.perform(post("/api/users/2/follow").principal(authenticated("1")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        verify(followService).follow(1L, 2L);
    }

    @Test
    void followUser_shouldReturn404ForMissingTarget() throws Exception {
        doThrow(new BusinessException(ErrorCode.NOT_FOUND, "用户不存在或已注销"))
                .when(followService).follow(1L, 9L);

        mockMvc.perform(post("/api/users/9/follow").principal(authenticated("1")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(ErrorCode.NOT_FOUND.getCode()));
    }

    @Test
    void unfollowUser_shouldUseAuthenticatedUserId() throws Exception {
        mockMvc.perform(delete("/api/users/2/follow").principal(authenticated("1")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        verify(followService).unfollow(1L, 2L);
    }

    @Test
    void listMyFollowing_shouldReturnPagedUsers() throws Exception {
        when(followService.pageFollowing(1L, 1, 10))
                .thenReturn(new PageResult<>(List.of(summary("2", true)), 1, 10, 1, false));

        mockMvc.perform(get("/api/users/me/following").principal(authenticated("1")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.list[0].id").value("2"))
                .andExpect(jsonPath("$.data.list[0].followed").value(true));

        verify(followService).pageFollowing(1L, 1, 10);
    }

    @Test
    void listMyFollowers_shouldReturnPagedUsers() throws Exception {
        when(followService.pageFollowers(1L, 2, 10))
                .thenReturn(new PageResult<>(List.of(summary("3", false)), 2, 10, 11, false));

        mockMvc.perform(get("/api/users/me/followers?page=2")
                        .principal(authenticated("1")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.list[0].followed").value(false))
                .andExpect(jsonPath("$.data.page").value(2));

        verify(followService).pageFollowers(1L, 2, 10);
    }

    @Test
    void listMyFollowing_shouldRejectOutOfRangeSize() throws Exception {
        mockMvc.perform(get("/api/users/me/following?size=100").principal(authenticated("1")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ErrorCode.BAD_REQUEST.getCode()));
    }

    private UserSummaryVO summary(String id, boolean followed) {
        return new UserSummaryVO(id, "用户" + id, "https://example.com/avatar.jpg", "简介", followed);
    }

    private UsernamePasswordAuthenticationToken authenticated(String userId) {
        return new UsernamePasswordAuthenticationToken(userId, null, List.of());
    }
}
