package com.example.backend.controller;

import com.example.backend.common.BusinessException;
import com.example.backend.common.ErrorCode;
import com.example.backend.common.GlobalExceptionHandler;
import com.example.backend.service.VideoDanmakuService;
import com.example.backend.vo.DanmakuSegmentVO;
import com.example.backend.vo.DanmakuVO;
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

class DanmakuControllerTest {

    private final VideoDanmakuService danmakuService = mock(VideoDanmakuService.class);

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new DanmakuController(danmakuService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void listDanmaku_shouldReturnSegment() throws Exception {
        when(danmakuService.pageDanmaku(eq(1L), any(), any()))
                .thenReturn(new DanmakuSegmentVO(List.of(danmakuVO()), 0L, 30_000L, false));

        mockMvc.perform(get("/api/videos/1/danmaku"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.fromMs").value(0))
                .andExpect(jsonPath("$.data.list[0].id").value("5"))
                .andExpect(jsonPath("$.data.list[0].content").value("前方高能"));
    }

    @Test
    void listDanmaku_shouldReturnNotFound() throws Exception {
        when(danmakuService.pageDanmaku(eq(99L), any(), any()))
                .thenThrow(new BusinessException(ErrorCode.NOT_FOUND, "视频不存在或已删除"));

        mockMvc.perform(get("/api/videos/99/danmaku"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(40401));
    }

    @Test
    void createDanmaku_shouldUseAuthenticatedUserId() throws Exception {
        when(danmakuService.createDanmaku(eq(1L), eq(7L), any())).thenReturn(danmakuVO());

        mockMvc.perform(post("/api/videos/1/danmaku")
                        .principal(new UsernamePasswordAuthenticationToken("7", null))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"content":"前方高能","timeOffsetMs":1000,"type":"SCROLL","color":"#FFFFFF","fontSize":"MEDIUM"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.id").value("5"));

        verify(danmakuService).createDanmaku(eq(1L), eq(7L), any());
    }

    @Test
    void createDanmaku_shouldRejectInvalidBody() throws Exception {
        mockMvc.perform(post("/api/videos/1/danmaku")
                        .principal(new UsernamePasswordAuthenticationToken("7", null))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"\",\"timeOffsetMs\":-1,\"type\":\"\",\"color\":\"\",\"fontSize\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40001));
    }

    @Test
    void deleteDanmaku_shouldUseAuthenticatedUserId() throws Exception {
        mockMvc.perform(delete("/api/danmaku/5")
                        .principal(new UsernamePasswordAuthenticationToken("7", null)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        verify(danmakuService).deleteDanmaku(5L, 7L);
    }

    @Test
    void deleteDanmaku_shouldReturnForbidden() throws Exception {
        org.mockito.Mockito.doThrow(new BusinessException(ErrorCode.FORBIDDEN, "无权删除该弹幕"))
                .when(danmakuService).deleteDanmaku(5L, 8L);

        mockMvc.perform(delete("/api/danmaku/5")
                        .principal(new UsernamePasswordAuthenticationToken("8", null)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(40301));
    }

    @Test
    void reportDanmaku_shouldUseAuthenticatedUserId() throws Exception {
        mockMvc.perform(post("/api/danmaku/5/report")
                        .principal(new UsernamePasswordAuthenticationToken("7", null))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"攻击性内容\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        verify(danmakuService).reportDanmaku(eq(5L), eq(7L), any());
    }

    @Test
    void reportDanmaku_shouldReturnDuplicateError() throws Exception {
        org.mockito.Mockito.doThrow(new BusinessException(ErrorCode.DUPLICATE_REPORT, "请勿重复举报同一条弹幕"))
                .when(danmakuService).reportDanmaku(eq(5L), eq(7L), any());

        mockMvc.perform(post("/api/danmaku/5/report")
                        .principal(new UsernamePasswordAuthenticationToken("7", null))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"重复举报\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(40904));
    }

    private DanmakuVO danmakuVO() {
        return new DanmakuVO("5", "1", "7", "前方高能", 1000L, "SCROLL",
                "#FFFFFF", "MEDIUM", LocalDateTime.now());
    }
}
