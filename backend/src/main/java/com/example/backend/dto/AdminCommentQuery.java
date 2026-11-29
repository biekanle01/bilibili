package com.example.backend.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 管理员评论列表查询参数：服务端分页，支持精确 ID 与关键词筛选。
 */
@Data
public class AdminCommentQuery {

    @Min(value = 1, message = "page 最小为 1")
    private int page = 1;

    @Min(value = 1, message = "size 最小为 1")
    @Max(value = 50, message = "size 最大为 50")
    private int size = 20;

    @Positive(message = "commentId 必须为正整数")
    private Long commentId;

    @Positive(message = "userId 必须为正整数")
    private Long userId;

    @Positive(message = "videoId 必须为正整数")
    private Long videoId;

    @Size(max = 100, message = "keyword 长度不能超过 100")
    private String keyword;

    @Pattern(regexp = "ACTIVE|DELETED", message = "status 仅支持 ACTIVE、DELETED")
    private String status;

    @Pattern(regexp = "asc|desc", message = "sort 仅支持 asc、desc")
    private String sort = "desc";
}
