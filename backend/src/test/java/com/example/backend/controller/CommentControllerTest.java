package com.example.backend.controller;

import com.example.backend.common.BusinessException;
import com.example.backend.common.ErrorCode;
import com.example.backend.common.GlobalExceptionHandler;
import com.example.backend.service.CommentService;
import com.example.backend.vo.CommentVO;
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
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class CommentControllerTest {

    private final CommentService commentService = mock(CommentService.class);

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new CommentController(commentService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void listComments_shouldReturnPage() throws Exception {
        when(commentService.pageComments(1L, 1, 10, null))
                .thenReturn(new PageResult<>(List.of(commentVO()), 1, 10, 1, false));

        mockMvc.perform(get("/api/videos/1/comments"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.list[0].id").value("1"))
                .andExpect(jsonPath("$.data.list[0].nickname").value("爱丽丝"))
                .andExpect(jsonPath("$.data.list[0].content").value("很棒的视频"))
                .andExpect(jsonPath("$.data.total").value(1));
    }

    @Test
    void listComments_shouldRejectMissingVideo() throws Exception {
        when(commentService.pageComments(99L, 1, 10, null))
                .thenThrow(new BusinessException(ErrorCode.NOT_FOUND, "视频不存在或已删除"));

        mockMvc.perform(get("/api/videos/99/comments"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(40401));
    }

    @Test
    void createComment_shouldUseAuthenticatedUserId() throws Exception {
        when(commentService.createComment(eq(1L), eq(7L), any())).thenReturn(commentVO());

        mockMvc.perform(post("/api/videos/1/comments")
                        .principal(new UsernamePasswordAuthenticationToken("7", null))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"很棒的视频\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.userId").value("1"));

        verify(commentService).createComment(eq(1L), eq(7L), any());
    }

    @Test
    void createComment_shouldRejectBlankContent() throws Exception {
        mockMvc.perform(post("/api/videos/1/comments")
                        .principal(new UsernamePasswordAuthenticationToken("7", null))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40001));
    }

    @Test
    void deleteComment_shouldReturnOk() throws Exception {
        mockMvc.perform(delete("/api/comments/5")
                        .principal(new UsernamePasswordAuthenticationToken("7", null)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        verify(commentService).deleteComment(5L, 7L);
    }

    @Test
    void deleteComment_shouldReturnForbiddenForOtherAuthor() throws Exception {
        org.mockito.Mockito.doThrow(new BusinessException(ErrorCode.FORBIDDEN, "无权删除该评论"))
                .when(commentService).deleteComment(5L, 7L);

        mockMvc.perform(delete("/api/comments/5")
                        .principal(new UsernamePasswordAuthenticationToken("7", null)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(40301));
    }

    @Test
    void updateComment_shouldUseAuthenticatedUserId() throws Exception {
        when(commentService.updateComment(eq(5L), eq(7L), any())).thenReturn(commentVO());

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .patch("/api/comments/5")
                        .principal(new UsernamePasswordAuthenticationToken("7", null))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"修改后的评论\",\"mentionUserIds\":[2]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        verify(commentService).updateComment(eq(5L), eq(7L), any());
    }

    private CommentVO commentVO() {
        return new CommentVO("1", "1", "1", "爱丽丝", null, null, "很棒的视频",
                List.of(), LocalDateTime.of(2026, 11, 29, 10, 0));
    }
}
