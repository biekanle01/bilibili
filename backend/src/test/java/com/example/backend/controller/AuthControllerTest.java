package com.example.backend.controller;

import com.example.backend.common.BusinessException;
import com.example.backend.common.ErrorCode;
import com.example.backend.common.GlobalExceptionHandler;
import com.example.backend.dto.RegisterRequest;
import com.example.backend.security.AuthCookieService;
import com.example.backend.service.AuthService;
import com.example.backend.service.AuthSessionResult;
import com.example.backend.vo.AuthTokenVO;
import com.example.backend.vo.UserVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AuthControllerTest {

    private final AuthService authService = mock(AuthService.class);
    private final AuthCookieService authCookieService = mock(AuthCookieService.class);

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new AuthController(authService, authCookieService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void register_shouldReturnTokenAndPublicUserFields() throws Exception {
        when(authService.register(any(RegisterRequest.class), any())).thenReturn(authSession());

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"Alice_01\",\"password\":\"abc12345\",\"nickname\":\"爱丽丝\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.token").value("jwt-token"))
                .andExpect(jsonPath("$.data.expiresIn").value(86400))
                .andExpect(jsonPath("$.data.user.id").value("1"))
                .andExpect(jsonPath("$.data.user.username").value("Alice_01"))
                .andExpect(jsonPath("$.data.user.nickname").value("爱丽丝"))
                .andExpect(jsonPath("$.data.user.avatarUrl").doesNotExist())
                .andExpect(jsonPath("$.data.user.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.data.user.usernameNormalized").doesNotExist())
                .andExpect(jsonPath("$.data.user.isDeleted").doesNotExist());
    }

    @Test
    void register_shouldReturnConflictWhenUsernameExists() throws Exception {
        when(authService.register(any(RegisterRequest.class), any()))
                .thenThrow(new BusinessException(ErrorCode.CONFLICT, "用户名已存在"));

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"alice_01\",\"password\":\"abc12345\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(40901))
                .andExpect(jsonPath("$.message").value("用户名已存在"))
                .andExpect(jsonPath("$.data").doesNotExist());
    }

    @Test
    void register_shouldRejectBlankUsername() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"\",\"password\":\"abc12345\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40001));
    }

    @Test
    void login_shouldReturnUnauthorizedWithUnifiedMessage() throws Exception {
        when(authService.login(any(), any()))
                .thenThrow(new BusinessException(ErrorCode.UNAUTHORIZED, "用户名或密码错误"));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"alice_01\",\"password\":\"wrong12345\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(40101))
                .andExpect(jsonPath("$.message").value("用户名或密码错误"))
                .andExpect(jsonPath("$.data").doesNotExist());
    }

    private AuthSessionResult authSession() {
        return new AuthSessionResult(authToken(), "refresh-token", LocalDateTime.now().plusDays(7));
    }

    private AuthTokenVO authToken() {
        return AuthTokenVO.of("jwt-token", 86400, 1209600,
                new UserVO("1", "Alice_01", "爱丽丝", null, "USER", LocalDateTime.of(2026, 11, 28, 22, 0)));
    }
}
