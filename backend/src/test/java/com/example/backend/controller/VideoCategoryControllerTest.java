package com.example.backend.controller;

import com.example.backend.common.GlobalExceptionHandler;
import com.example.backend.service.VideoCategoryService;
import com.example.backend.vo.VideoCategoryVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class VideoCategoryControllerTest {

    private final VideoCategoryService categoryService = mock(VideoCategoryService.class);

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new VideoCategoryController(categoryService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void listCategories_shouldReturnOrderedList() throws Exception {
        when(categoryService.listCategories()).thenReturn(List.of(
                new VideoCategoryVO("1", "动画", 1),
                new VideoCategoryVO("2", "影视", 2)));

        mockMvc.perform(get("/api/video-categories"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data[0].id").value("1"))
                .andExpect(jsonPath("$.data[0].name").value("动画"))
                .andExpect(jsonPath("$.data[1].name").value("影视"));
    }

    @Test
    void listCategories_shouldReturnEmptyList() throws Exception {
        when(categoryService.listCategories()).thenReturn(List.of());

        mockMvc.perform(get("/api/video-categories"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(0));
    }
}
