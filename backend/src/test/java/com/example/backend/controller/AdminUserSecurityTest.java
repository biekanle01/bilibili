package com.example.backend.controller;

import com.example.backend.common.GlobalExceptionHandler;
import com.example.backend.config.SecurityConfig;
import com.example.backend.entity.User;
import com.example.backend.mapper.UserMapper;
import com.example.backend.security.JwtProperties;
import com.example.backend.security.JwtService;
import com.example.backend.security.RestAccessDeniedHandler;
import com.example.backend.security.RestAuthenticationEntryPoint;
import com.example.backend.service.AdminUserService;
import com.example.backend.vo.AdminUserListVO;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 管理员用户管理接口安全边界测试：真实装配 SecurityFilterChain + JWT 过滤器。
 * 重点验证匿名 401、普通用户 403、封禁用户旧 Token 无法继续访问。
 */
@ExtendWith(SpringExtension.class)
@WebAppConfiguration
@ContextConfiguration(classes = {
        AdminUserSecurityTest.TestConfig.class,
        SecurityConfig.class,
        RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class,
        AdminUserController.class,
        GlobalExceptionHandler.class
})
@TestPropertySource(properties = {
        "app.jwt.secret=0123456789abcdef0123456789abcdef",
        "app.jwt.issuer=bilibili-backend",
        "app.jwt.expire-seconds=3600"
})
class AdminUserSecurityTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private UserMapper userMapper;

    @Autowired
    private AdminUserService adminUserService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @Test
    void anonymous_shouldReceiveUnauthorized() throws Exception {
        mockMvc.perform(get("/api/admin/users"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(40101));
    }

    @Test
    void normalUser_shouldReceiveForbidden() throws Exception {
        mockUser(7L, "USER", "ACTIVE");

        mockMvc.perform(get("/api/admin/users")
                        .header("Authorization", "Bearer " + jwtService.generateToken(7L)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(40301));
    }

    @Test
    void bannedUser_shouldNotBypassStatusCheckWithOldToken() throws Exception {
        mockUser(7L, "USER", "BANNED");

        mockMvc.perform(get("/api/admin/users")
                        .header("Authorization", "Bearer " + jwtService.generateToken(7L)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(40101));
    }

    @Test
    void admin_shouldQueryUserList() throws Exception {
        mockUser(66L, "ADMIN", "ACTIVE");
        when(adminUserService.pageUsers(any())).thenReturn(
                new PageResult<>(List.of(new AdminUserListVO(
                        "5", "user5", "用户5", null, "USER", "ACTIVE",
                        LocalDateTime.of(2026, 11, 20, 10, 0), 3)), 1, 20, 1, false));

        mockMvc.perform(get("/api/admin/users")
                        .header("Authorization", "Bearer " + jwtService.generateToken(66L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.list[0].id").value("5"));
    }

    @Test
    void admin_shouldBanWithTokenAdminId() throws Exception {
        mockUser(66L, "ADMIN", "ACTIVE");
        when(adminUserService.banUser(eq(5L), eq(66L), any())).thenThrow(
                new com.example.backend.common.BusinessException(
                        com.example.backend.common.ErrorCode.NOT_FOUND, "用户不存在或已注销"));

        mockMvc.perform(post("/api/admin/users/5/ban")
                        .header("Authorization", "Bearer " + jwtService.generateToken(66L))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"违规\"}"))
                .andExpect(status().isNotFound());

        verify(adminUserService).banUser(eq(5L), eq(66L), any());
    }

    private void mockUser(long id, String role, String status) {
        User user = new User();
        user.setId(id);
        user.setRole(role);
        user.setStatus(status);
        user.setIsDeleted(0);
        when(userMapper.selectById(id)).thenReturn(user);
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
        AdminUserService adminUserService() {
            return mock(AdminUserService.class);
        }
    }
}
