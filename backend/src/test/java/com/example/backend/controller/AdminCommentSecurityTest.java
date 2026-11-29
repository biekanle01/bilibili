package com.example.backend.controller;

import com.example.backend.common.GlobalExceptionHandler;
import com.example.backend.config.SecurityConfig;
import com.example.backend.entity.User;
import com.example.backend.mapper.UserMapper;
import com.example.backend.security.JwtProperties;
import com.example.backend.security.JwtService;
import com.example.backend.security.RestAccessDeniedHandler;
import com.example.backend.security.RestAuthenticationEntryPoint;
import com.example.backend.service.AdminCommentService;
import com.example.backend.vo.AdminCommentListVO;
import com.example.backend.vo.PageResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.context.web.WebAppConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 管理员评论接口安全边界测试：真实装配 SecurityFilterChain + JWT 过滤器。
 */
@ExtendWith(SpringExtension.class)
@WebAppConfiguration
@ContextConfiguration(classes = {
        AdminCommentSecurityTest.TestConfig.class,
        SecurityConfig.class,
        RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class,
        AdminCommentController.class,
        GlobalExceptionHandler.class
})
@TestPropertySource(properties = {
        "app.jwt.secret=0123456789abcdef0123456789abcdef",
        "app.jwt.issuer=bilibili-backend",
        "app.jwt.expire-seconds=3600"
})
class AdminCommentSecurityTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private UserMapper userMapper;

    @Autowired
    private AdminCommentService adminCommentService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @Test
    void anonymous_shouldReceiveUnauthorized() throws Exception {
        mockMvc.perform(get("/api/admin/comments"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(40101));
    }

    @Test
    void normalUser_shouldReceiveForbidden() throws Exception {
        mockUser(7L, "USER");

        mockMvc.perform(get("/api/admin/comments")
                        .header("Authorization", "Bearer " + jwtService.generateToken(7L)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(40301));
    }

    @Test
    void admin_shouldQueryCommentList() throws Exception {
        mockUser(66L, "ADMIN");
        when(adminCommentService.pageComments(any())).thenReturn(
                new PageResult<>(List.of(listVO()), 1, 20, 1, false));

        mockMvc.perform(get("/api/admin/comments")
                        .header("Authorization", "Bearer " + jwtService.generateToken(66L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.list[0].id").value("5"));
    }

    @Test
    void admin_shouldDeleteWithTokenUserId() throws Exception {
        mockUser(66L, "ADMIN");

        mockMvc.perform(delete("/api/admin/comments/5")
                        .header("Authorization", "Bearer " + jwtService.generateToken(66L))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"确认违规\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        verify(adminCommentService).deleteComment(eq(5L), eq(66L), any());
    }

    private void mockUser(long id, String role) {
        User user = new User();
        user.setId(id);
        user.setRole(role);
        when(userMapper.selectById(id)).thenReturn(user);
    }

    private AdminCommentListVO listVO() {
        return new AdminCommentListVO("5", "违规评论内容", "7", "评论者", "9",
                "视频标题", null, false, LocalDateTime.of(2026, 11, 29, 10, 0));
    }

    @Configuration
    @EnableWebMvc
    static class TestConfig {

        @Bean
        JwtService jwtService(JwtProperties jwtProperties) {
            return new JwtService(jwtProperties);
        }

        @Bean
        UserMapper userMapper() {
            return mock(UserMapper.class);
        }

        @Bean
        com.example.backend.security.SessionValidator sessionValidator() {
            com.example.backend.security.SessionValidator validator =
                    mock(com.example.backend.security.SessionValidator.class);
            when(validator.isActive(org.mockito.ArgumentMatchers.anyString())).thenReturn(true);
            return validator;
        }

        @Bean
        com.example.backend.security.TokenBlacklistService tokenBlacklistService() {
            com.example.backend.security.TokenBlacklistService service =
                    mock(com.example.backend.security.TokenBlacklistService.class);
            when(service.isRevoked(org.mockito.ArgumentMatchers.anyString())).thenReturn(false);
            return service;
        }

        @Bean
        AdminCommentService adminCommentService() {
            return mock(AdminCommentService.class);
        }
    }
}
