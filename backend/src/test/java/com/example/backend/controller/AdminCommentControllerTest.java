package com.example.backend.controller;

import com.example.backend.common.BusinessException;
import com.example.backend.common.ErrorCode;
import com.example.backend.common.GlobalExceptionHandler;
import com.example.backend.dto.AdminDeleteCommentRequest;
import com.example.backend.service.AdminCommentService;
import com.example.backend.vo.AdminCommentContextVO;
import com.example.backend.vo.AdminCommentDetailVO;
import com.example.backend.vo.AdminCommentListVO;
import com.example.backend.vo.AdminCommentOperationVO;
import com.example.backend.vo.PageResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AdminCommentControllerTest {

    private final AdminCommentService service = mock(AdminCommentService.class);

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new AdminCommentController(service))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void listComments_shouldReturnPageWithFilters() throws Exception {
        when(service.pageComments(any())).thenReturn(
                new PageResult<>(List.of(listVO()), 1, 20, 1, false));

        mockMvc.perform(get("/api/admin/comments")
                        .principal(adminAuthentication())
                        .param("commentId", "5")
                        .param("keyword", "违规")
                        .param("userId", "7")
                        .param("videoId", "9")
                        .param("status", "ACTIVE")
                        .param("sort", "asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.list[0].id").value("5"))
                .andExpect(jsonPath("$.data.list[0].nickname").value("评论者"))
                .andExpect(jsonPath("$.data.list[0].videoTitle").value("视频标题"))
                .andExpect(jsonPath("$.data.list[0].deleted").value(false));
    }

    @Test
    void listComments_shouldRejectInvalidFilter() throws Exception {
        mockMvc.perform(get("/api/admin/comments")
                        .principal(adminAuthentication())
                        .param("status", "UNKNOWN"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40001));

        mockMvc.perform(get("/api/admin/comments")
                        .principal(adminAuthentication())
                        .param("userId", "0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40001));
    }

    @Test
    void getComment_shouldReturnContext() throws Exception {
        when(service.getComment(5L)).thenReturn(detailVO());

        mockMvc.perform(get("/api/admin/comments/5").principal(adminAuthentication()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value("5"))
                .andExpect(jsonPath("$.data.parent.id").value("3"))
                .andExpect(jsonPath("$.data.replies[0].id").value("6"));
    }

    @Test
    void getComment_shouldReturnNotFound() throws Exception {
        when(service.getComment(99L))
                .thenThrow(new BusinessException(ErrorCode.NOT_FOUND, "评论不存在"));

        mockMvc.perform(get("/api/admin/comments/99").principal(adminAuthentication()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(40401));
    }

    @Test
    void deleteComment_shouldUseAuthenticatedOperatorId() throws Exception {
        mockMvc.perform(delete("/api/admin/comments/5")
                        .principal(adminAuthentication())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"包含违规内容\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        verify(service).deleteComment(eq(5L), eq(66L),
                eq(new AdminDeleteCommentRequest("包含违规内容")));
    }

    @Test
    void deleteComment_shouldRejectBlankReason() throws Exception {
        mockMvc.perform(delete("/api/admin/comments/5")
                        .principal(adminAuthentication())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"   \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40001));

        verifyNoInteractions(service);
    }

    @Test
    void listOperations_shouldReturnRecords() throws Exception {
        when(service.listOperations(5L)).thenReturn(List.of(operationVO()));

        mockMvc.perform(get("/api/admin/comments/5/operations").principal(adminAuthentication()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].action").value("DELETE"))
                .andExpect(jsonPath("$.data[0].operatorId").value("66"))
                .andExpect(jsonPath("$.data[0].reason").value("包含违规内容"));
    }

    private Authentication adminAuthentication() {
        return new UsernamePasswordAuthenticationToken("66", null, List.of());
    }

    private AdminCommentListVO listVO() {
        return new AdminCommentListVO("5", "违规评论内容", "7", "评论者", "9",
                "视频标题", null, false, LocalDateTime.of(2026, 11, 29, 10, 0));
    }

    private AdminCommentDetailVO detailVO() {
        AdminCommentContextVO parent = new AdminCommentContextVO("3", "8", "被回复者",
                "父评论", false, LocalDateTime.of(2026, 11, 29, 9, 0));
        AdminCommentContextVO reply = new AdminCommentContextVO("6", "10", "回复者",
                "回复内容", false, LocalDateTime.of(2026, 11, 29, 11, 0));
        return new AdminCommentDetailVO("5", "违规评论内容", "7", "评论者", null, "9",
                "视频标题", false, LocalDateTime.of(2026, 11, 29, 10, 0), parent, List.of(reply));
    }

    private AdminCommentOperationVO operationVO() {
        return new AdminCommentOperationVO("1", "5", "COMMENT", "DELETE", "包含违规内容",
                "66", "管理员", LocalDateTime.of(2026, 11, 29, 12, 0));
    }
}
