package com.example.backend.controller;

import com.example.backend.common.GlobalExceptionHandler;
import com.example.backend.config.SecurityConfig;
import com.example.backend.entity.User;
import com.example.backend.mapper.UserMapper;
import com.example.backend.security.JwtProperties;
import com.example.backend.security.JwtService;
import com.example.backend.security.RestAccessDeniedHandler;
import com.example.backend.security.RestAuthenticationEntryPoint;
import com.example.backend.security.SessionValidator;
import com.example.backend.security.TokenBlacklistService;
import com.example.backend.service.AdminAdministratorService;
import com.example.backend.service.AdminDashboardService;
import com.example.backend.vo.AdminAccountVO;
import com.example.backend.vo.AdminDashboardStatsVO;
import com.example.backend.vo.AdminDashboardVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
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

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 管理后台基础权限边界：匿名 401、普通用户 403、ADMIN 可用、
 * SUPER_ADMIN 可访问最高权限接口，且伪造请求参数无法提权。
 */
@ExtendWith(SpringExtension.class)
@WebAppConfiguration
@ContextConfiguration(classes = {
        AdminApiSecurityTest.TestConfig.class,
        SecurityConfig.class,
        RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class,
        AdminDashboardController.class,
        AdminAdministratorController.class,
        GlobalExceptionHandler.class
})
@TestPropertySource(properties = {
        "app.jwt.secret=0123456789abcdef0123456789abcdef",
        "app.jwt.issuer=bilibili-backend",
        "app.jwt.expire-seconds=3600"
})
class AdminApiSecurityTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private UserMapper userMapper;

    @Autowired
    private AdminDashboardService adminDashboardService;

    @Autowired
    private AdminAdministratorService adminAdministratorService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        when(adminDashboardService.getOverview()).thenReturn(new AdminDashboardVO(
                new AdminDashboardStatsVO(1, 2, 0, 0, 3, 4), List.of(), List.of(), "2026-11-29"));
        when(adminAdministratorService.listAdministrators()).thenReturn(List.of(
                new AdminAccountVO("1", "root", "超级管理员", "SUPER_ADMIN",
                        LocalDateTime.of(2026, 1, 1, 0, 0))));
    }

    @Test
    void anonymous_shouldReceiveUnauthorized() throws Exception {
        mockMvc.perform(get("/api/admin/dashboard"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(40101));
    }

    @Test
    void normalUser_shouldReceiveForbidden() throws Exception {
        mockUser(7L, "USER");

        mockMvc.perform(get("/api/admin/dashboard")
                        .header("Authorization", "Bearer " + jwtService.generateToken(7L)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(40301));
    }

    @Test
    void normalUser_cannotEscalateByRequestParameters() throws Exception {
        mockUser(7L, "USER");

        mockMvc.perform(get("/api/admin/dashboard")
                        .param("role", "ADMIN")
                        .param("admin", "true")
                        .header("Authorization", "Bearer " + jwtService.generateToken(7L)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(40301));
    }

    @Test
    void admin_shouldAccessDashboard() throws Exception {
        mockUser(66L, "ADMIN");

        mockMvc.perform(get("/api/admin/dashboard")
                        .header("Authorization", "Bearer " + jwtService.generateToken(66L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.stats.totalUsers").value(1));
    }

    @Test
    void admin_shouldBeForbiddenFromSuperAdminEndpoint() throws Exception {
        mockUser(66L, "ADMIN");

        mockMvc.perform(get("/api/admin/administrators")
                        .header("Authorization", "Bearer " + jwtService.generateToken(66L)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(40301));
    }

    @Test
    void superAdmin_shouldAccessDashboardAndHighestPermissionEndpoint() throws Exception {
        mockUser(99L, "SUPER_ADMIN");

        mockMvc.perform(get("/api/admin/dashboard")
                        .header("Authorization", "Bearer " + jwtService.generateToken(99L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        mockMvc.perform(get("/api/admin/administrators")
                        .header("Authorization", "Bearer " + jwtService.generateToken(99L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data[0].role").value("SUPER_ADMIN"))
                .andExpect(jsonPath("$.data[0].passwordHash").doesNotExist());
    }

    private void mockUser(long id, String role) {
        User user = new User();
        user.setId(id);
        user.setRole(role);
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
        SessionValidator sessionValidator() {
            SessionValidator validator = mock(SessionValidator.class);
            when(validator.isActive(org.mockito.ArgumentMatchers.anyString())).thenReturn(true);
            return validator;
        }

        @Bean
        TokenBlacklistService tokenBlacklistService() {
            TokenBlacklistService service = mock(TokenBlacklistService.class);
            when(service.isRevoked(org.mockito.ArgumentMatchers.anyString())).thenReturn(false);
            return service;
        }

        @Bean
        AdminDashboardService adminDashboardService() {
            return mock(AdminDashboardService.class);
        }

        @Bean
        AdminAdministratorService adminAdministratorService() {
            return mock(AdminAdministratorService.class);
        }
    }
}
