package com.example.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;

import java.util.List;

/**
 * 发表评论请求。内容长度、空白与提及合法性在 Service 层统一校验。
 * parentId 为空表示顶层评论，非空表示回复指定评论。
 * mentionUserIds 为用户选择器明确选择的被提及用户；仅作为待校验输入，不能直接信任。
 */
public record CreateCommentRequest(
        @NotBlank(message = "评论内容不能为空")
        String content,
        @Positive(message = "parentId 必须为正整数")
        Long parentId,
        List<@Positive(message = "mentionUserIds 必须为正整数") Long> mentionUserIds) {
}
