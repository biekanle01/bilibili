package com.example.backend.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * 从视频指定时间点截取封面。
 */
public record ExtractCoverRequest(
        @NotNull(message = "timeSec: 截取时间不能为空")
        @Min(value = 0, message = "timeSec: 截取时间不能小于 0")
        @Max(value = 86400, message = "timeSec: 截取时间超出允许范围")
        Integer timeSec) {
}
