package com.example.backend.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * 发送弹幕请求。详细内容、颜色、类型与频率校验在 Service 层完成。
 */
public record CreateDanmakuRequest(
        @NotBlank(message = "content: 弹幕内容不能为空")
        String content,
        @NotNull(message = "timeOffsetMs: 视频时间位置不能为空")
        @Min(value = 0, message = "timeOffsetMs: 不能小于 0")
        Long timeOffsetMs,
        @NotBlank(message = "type: 弹幕类型不能为空")
        String type,
        @NotBlank(message = "color: 弹幕颜色不能为空")
        String color,
        @NotBlank(message = "fontSize: 弹幕字号不能为空")
        String fontSize) {
}
