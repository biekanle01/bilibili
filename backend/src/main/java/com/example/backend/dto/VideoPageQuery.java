package com.example.backend.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 视频列表分页、搜索、分类与排序查询参数。
 */
@Data
public class VideoPageQuery {

    public static final String DEFAULT_SORT = "recommend";

    @Min(value = 1, message = "page 最小为 1")
    private int page = 1;

    @Min(value = 1, message = "size 最小为 1")
    @Max(value = 50, message = "size 最大为 50")
    private int size = 12;

    @Size(max = 100, message = "keyword 长度不能超过 100")
    private String keyword;

    @Positive(message = "categoryId 必须为正整数")
    private Long categoryId;

    @Pattern(regexp = "recommend|latest|most_played",
            message = "sort 仅支持 recommend、latest、most_played")
    private String sort = DEFAULT_SORT;

    /**
     * 去除首尾空白，空串按未提供关键词处理。
     */
    public String normalizedKeyword() {
        if (keyword == null) {
            return null;
        }
        String trimmed = keyword.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    public String normalizedSort() {
        return sort == null || sort.isBlank() ? DEFAULT_SORT : sort;
    }
}
