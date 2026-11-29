package com.example.backend.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 我的投稿分页、状态筛选与标题搜索参数。
 */
@Data
public class VideoManagementPageQuery {

    @Min(value = 1, message = "page 最小为 1")
    private int page = 1;

    @Min(value = 1, message = "size 最小为 1")
    @Max(value = 50, message = "size 最大为 50")
    private int size = 10;

    @Pattern(regexp = "PENDING|PROCESSING|COMPLETED|FAILED",
            message = "status 仅支持 PENDING、PROCESSING、COMPLETED、FAILED")
    private String status;

    @Size(max = 100, message = "keyword 长度不能超过 100")
    private String keyword;

    public String normalizedStatus() {
        return status == null || status.isBlank() ? null : status.trim();
    }

    public String normalizedKeyword() {
        if (keyword == null) {
            return null;
        }
        String trimmed = keyword.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
