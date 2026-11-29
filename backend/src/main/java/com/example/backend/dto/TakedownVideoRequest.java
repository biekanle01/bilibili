package com.example.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 视频下架请求：必须填写下架原因。
 */
public record TakedownVideoRequest(
        @NotBlank(message = "reason: 下架原因不能为空")
        @Size(max = 500, message = "reason: 下架原因不能超过 500 个字符")
        String reason) {
}
