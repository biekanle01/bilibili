package com.example.backend.dto;

import jakarta.validation.constraints.Size;

/**
 * 管理员解封用户请求：解封原因可选，操作管理员由服务端认证上下文确定。
 */
public record UnbanUserRequest(
        @Size(max = 500, message = "reason: 解封原因不能超过 500 个字符")
        String reason) {
}
