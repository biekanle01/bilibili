package com.example.backend.controller;

import com.example.backend.common.ApiResponse;
import com.example.backend.service.VideoCategoryService;
import com.example.backend.vo.VideoCategoryVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 视频分类接口：公开只读。
 */
@RestController
@RequestMapping("/api/video-categories")
@RequiredArgsConstructor
@Tag(name = "category", description = "视频分类")
public class VideoCategoryController {

    private final VideoCategoryService videoCategoryService;

    @GetMapping
    @Operation(operationId = "listVideoCategories", summary = "查询视频分类列表")
    public ApiResponse<List<VideoCategoryVO>> listCategories() {
        return ApiResponse.ok(videoCategoryService.listCategories());
    }
}
