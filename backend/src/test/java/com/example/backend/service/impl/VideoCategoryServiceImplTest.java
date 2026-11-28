package com.example.backend.service.impl;

import com.example.backend.entity.VideoCategory;
import com.example.backend.mapper.VideoCategoryMapper;
import com.example.backend.vo.VideoCategoryVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class VideoCategoryServiceImplTest {

    private VideoCategoryMapper categoryMapper;
    private VideoCategoryServiceImpl categoryService;

    @BeforeEach
    void setUp() {
        categoryMapper = mock(VideoCategoryMapper.class);
        categoryService = new VideoCategoryServiceImpl();
        ReflectionTestUtils.setField(categoryService, "baseMapper", categoryMapper);
    }

    @Test
    void listCategories_shouldMapAndPreserveOrder() {
        when(categoryMapper.selectList(any())).thenReturn(List.of(
                category(2L, "影视", 2),
                category(1L, "动画", 1)));

        List<VideoCategoryVO> result = categoryService.listCategories();

        verify(categoryMapper).selectList(any());
        assertThat(result).hasSize(2);
        assertThat(result.get(0).id()).isEqualTo("2");
        assertThat(result.get(0).name()).isEqualTo("影视");
        assertThat(result.get(0).sortOrder()).isEqualTo(2);
    }

    @Test
    void listCategories_shouldReturnEmptyWhenNoData() {
        when(categoryMapper.selectList(any())).thenReturn(List.of());

        assertThat(categoryService.listCategories()).isEmpty();
    }

    private VideoCategory category(long id, String name, int sortOrder) {
        VideoCategory category = new VideoCategory();
        category.setId(id);
        category.setName(name);
        category.setSortOrder(sortOrder);
        category.setIsDeleted(0);
        return category;
    }
}
