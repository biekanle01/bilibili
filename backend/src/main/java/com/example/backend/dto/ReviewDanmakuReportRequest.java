package com.example.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 弹幕举报审核请求：审核人由 JWT 当前登录用户决定，不接受前端传入。
 */
public record ReviewDanmakuReportRequest(
        @NotBlank(message = "result: 审核结果不能为空")
        @Pattern(regexp = "APPROVED|REJECTED",
                message = "result: 仅支持 APPROVED、REJECTED")
        String result,
        @Size(max = 500, message = "note: 审核备注不能超过 500 个字符")
        String note) {
}
