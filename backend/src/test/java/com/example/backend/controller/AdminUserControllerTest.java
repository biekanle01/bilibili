package com.example.backend.controller;

import com.example.backend.common.BusinessException;
import com.example.backend.common.ErrorCode;
import com.example.backend.common.GlobalExceptionHandler;
import com.example.backend.dto.BanUserRequest;
import com.example.backend.service.AdminUserService;
import com.example.backend.vo.AdminUserDetailVO;
import com.example.backend.vo.AdminUserListVO;
import com.example.backend.vo.AdminUserOperationVO;
import com.example.backend.vo.PageResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AdminUserControllerTest {

    private final AdminUserService service = mock(AdminUserService.class);

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new AdminUserController(service))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void listUsers_shouldReturnPage() throws Exception {
        when(service.pageUsers(any())).thenReturn(
                new PageResult<>(List.of(listUser()), 1, 20, 1, false));

        mockMvc.perform(get("/api/admin/users")
                        .principal(adminAuthentication())
                        .param("nickname", "用户")
                        .param("status", "ACTIVE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.list[0].id").value("5"))
                .andExpect(jsonPath("$.data.list[0].videoCount").value(3));
    }

    @Test
    void listUsers_shouldRejectInvalidStatus() throws Exception {
        mockMvc.perform(get("/api/admin/users")
                        .principal(adminAuthentication())
                        .param("status", "UNKNOWN"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40001));
    }

    @Test
    void listUsers_shouldRejectInvalidUid() throws Exception {
        mockMvc.perform(get("/api/admin/users")
                        .principal(adminAuthentication())
                        .param("uid", "0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40001));
    }

    @Test
    void getUser_shouldReturnNotFound() throws Exception {
        when(service.getUserDetail(99L))
                .thenThrow(new BusinessException(ErrorCode.NOT_FOUND, "用户不存在或已注销"));

        mockMvc.perform(get("/api/admin/users/99")
                        .principal(adminAuthentication()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(40401));
    }

    @Test
    void banUser_shouldUseAuthenticatedAdminId() throws Exception {
        when(service.banUser(eq(5L), eq(66L), any(BanUserRequest.class))).thenReturn(detail("BANNED"));

        mockMvc.perform(post("/api/admin/users/5/ban")
                        .principal(adminAuthentication())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"发布违规内容\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.status").value("BANNED"));

        verify(service).banUser(eq(5L), eq(66L), any(BanUserRequest.class));
    }

    @Test
    void banUser_shouldRejectMissingReason() throws Exception {
        mockMvc.perform(post("/api/admin/users/5/ban")
                        .principal(adminAuthentication())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"  \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40001));
    }

    @Test
    void unbanUser_shouldAllowEmptyBody() throws Exception {
        when(service.unbanUser(eq(5L), eq(66L), isNull())).thenReturn(detail("ACTIVE"));

        mockMvc.perform(post("/api/admin/users/5/unban")
                        .principal(adminAuthentication()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ACTIVE"));

        verify(service).unbanUser(eq(5L), eq(66L), isNull());
    }

    @Test
    void listOperations_shouldReturnPage() throws Exception {
        when(service.pageOperations(5L, 1, 20)).thenReturn(
                new PageResult<>(List.of(new AdminUserOperationVO(
                        "1", "66", "管理员", "5", "BAN", "违规",
                        LocalDateTime.of(2026, 11, 29, 10, 0))), 1, 20, 1, false));

        mockMvc.perform(get("/api/admin/users/5/operations")
                        .principal(adminAuthentication()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.list[0].operationType").value("BAN"))
                .andExpect(jsonPath("$.data.list[0].adminUserId").value("66"));
    }

    private UsernamePasswordAuthenticationToken adminAuthentication() {
        return new UsernamePasswordAuthenticationToken("66", null, List.of());
    }

    private AdminUserListVO listUser() {
        return new AdminUserListVO("5", "user5", "用户5", null, "USER", "ACTIVE",
                LocalDateTime.of(2026, 11, 20, 10, 0), 3);
    }

    private AdminUserDetailVO detail(String status) {
        return new AdminUserDetailVO("5", "user5", "用户5", null, "简介", "USER", status,
                LocalDateTime.of(2026, 11, 20, 10, 0), 3, 4, 6, 2,
                null, null, null, null, List.of());
    }
}
