package com.example.backend.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * 发表评论请求。内容长度与空白规则在 Service 层统一校验。
 */
public record CreateCommentRequest(
        @NotBlank(message = "评论内容不能为空")
        String content) {
}
