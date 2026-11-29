package com.example.backend.dto;

import jakarta.validation.constraints.Size;

/**
 * 视频恢复请求：恢复原因可选。
 */
public record RestoreVideoRequest(
        @Size(max = 500, message = "reason: 恢复原因不能超过 500 个字符")
        String reason) {
}
