package com.example.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 举报弹幕请求。
 */
public record ReportDanmakuRequest(
        @NotBlank(message = "reason: 举报原因不能为空")
        @Size(max = 100, message = "reason: 举报原因不能超过 100 个字符")
        String reason,
        @Size(max = 500, message = "description: 补充说明不能超过 500 个字符")
        String description) {
}
