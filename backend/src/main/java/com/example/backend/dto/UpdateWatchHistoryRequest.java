package com.example.backend.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * 更新观看进度请求。进度与时长均为秒。
 */
public record UpdateWatchHistoryRequest(
        @NotNull(message = "progressSeconds: 播放进度不能为空")
        @Min(value = 0, message = "progressSeconds: 不能小于 0")
        Integer progressSeconds,
        @NotNull(message = "durationSeconds: 视频时长不能为空")
        @Min(value = 1, message = "durationSeconds: 必须大于 0")
        Integer durationSeconds) {
}
