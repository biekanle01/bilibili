package com.example.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;

import java.util.List;

/**
 * 编辑本人评论请求；提及列表为编辑后的完整集合。
 */
public record UpdateCommentRequest(
        @NotBlank(message = "评论内容不能为空")
        String content,
        List<@Positive(message = "mentionUserIds 必须为正整数") Long> mentionUserIds) {
}
