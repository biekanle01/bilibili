package com.example.backend.dto;

import jakarta.validation.constraints.Min;
import lombok.Data;

/**
 * 弹幕时间窗口查询参数。
 */
@Data
public class DanmakuQuery {

    @Min(value = 0, message = "fromMs 不能小于 0")
    private Long fromMs;

    @Min(value = 1, message = "toMs 必须大于 0")
    private Long toMs;

    @Min(value = 1, message = "limit 最小为 1")
    private Integer limit;
}
