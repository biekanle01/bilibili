package com.example.backend.controller;

import com.example.backend.common.GlobalExceptionHandler;
import com.example.backend.service.AuthService;
import com.example.backend.service.UserSearchService;
import com.example.backend.vo.MentionUserVO;
import com.example.backend.vo.UserVO;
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

class UserControllerTest {

    private final AuthService authService = mock(AuthService.class);
    private final UserSearchService userSearchService = mock(UserSearchService.class);

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new UserController(authService, userSearchService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void me_shouldReturnCurrentUserWithoutInternalFields() throws Exception {
        when(authService.currentUser(1L)).thenReturn(
                new UserVO("1", "Alice_01", "爱丽丝", null, "USER", LocalDateTime.of(2026, 11, 28, 22, 0)));

        mockMvc.perform(get("/api/users/me")
                        .principal(new UsernamePasswordAuthenticationToken("1", null)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.id").value("1"))
                .andExpect(jsonPath("$.data.username").value("Alice_01"))
                .andExpect(jsonPath("$.data.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.data.isDeleted").doesNotExist());

        verify(authService).currentUser(1L);
    }

    @Test
    void searchUsers_shouldReturnPublicFields() throws Exception {
        when(userSearchService.searchByNickname("鲍", 10))
                .thenReturn(List.of(new MentionUserVO("2", "鲍勃", null)));

        mockMvc.perform(get("/api/users/search?keyword=鲍")
                        .principal(new UsernamePasswordAuthenticationToken("1", null)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].id").value("2"))
                .andExpect(jsonPath("$.data[0].nickname").value("鲍勃"))
                .andExpect(jsonPath("$.data[0].passwordHash").doesNotExist());

        verify(userSearchService).searchByNickname("鲍", 10);
    }
}
