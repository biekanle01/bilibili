package com.example.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;

/**
 * 发表评论请求。内容长度与空白规则在 Service 层统一校验。
 * parentId 为空表示顶层评论，非空表示回复指定评论。
 */
public record CreateCommentRequest(
        @NotBlank(message = "评论内容不能为空")
        String content,
        @Positive(message = "parentId 必须为正整数")
        Long parentId) {
}
