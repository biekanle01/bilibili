package com.example.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 管理员删除评论请求：必须填写删除原因，操作人由服务端认证上下文确定。
 */
public record AdminDeleteCommentRequest(
        @NotBlank(message = "请填写删除原因")
        @Size(max = 500, message = "删除原因不能超过 500 个字符")
        String reason) {
}
