package com.example.backend.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 管理员视频列表查询参数：服务端分页，支持视频 ID/标题/投稿用户搜索、
 * 审核与可见状态筛选、投稿时间排序。
 */
@Data
public class AdminVideoQuery {

    @Min(value = 1, message = "page 最小为 1")
    private int page = 1;

    @Min(value = 1, message = "size 最小为 1")
    @Max(value = 50, message = "size 最大为 50")
    private int size = 20;

    @Positive(message = "videoId 必须为正整数")
    private Long videoId;

    @Size(max = 120, message = "title 长度不能超过 120")
    private String title;

    @Positive(message = "userId 必须为正整数")
    private Long userId;

    @Pattern(regexp = "PENDING|APPROVED|REJECTED",
            message = "reviewStatus 仅支持 PENDING、APPROVED、REJECTED")
    private String reviewStatus;

    @Pattern(regexp = "VISIBLE|HIDDEN",
            message = "visibilityStatus 仅支持 VISIBLE、HIDDEN")
    private String visibilityStatus;

    @Pattern(regexp = "LATEST|OLDEST", message = "sort 仅支持 LATEST、OLDEST")
    private String sort;

    /**
     * 去除首尾空白，空串按未提供关键词处理。
     */
    public String normalizedTitle() {
        if (title == null) {
            return null;
        }
        String trimmed = title.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    public boolean oldestFirst() {
        return "OLDEST".equals(sort);
    }
}
