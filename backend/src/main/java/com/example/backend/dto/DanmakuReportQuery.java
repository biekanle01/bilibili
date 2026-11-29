package com.example.backend.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 管理员弹幕举报列表查询参数：服务端分页，可按状态、原因与关键词筛选。
 */
@Data
public class DanmakuReportQuery {

    @Min(value = 1, message = "page 最小为 1")
    private int page = 1;

    @Min(value = 1, message = "size 最小为 1")
    @Max(value = 50, message = "size 最大为 50")
    private int size = 20;

    @Pattern(regexp = "PENDING|APPROVED|REJECTED",
            message = "status 仅支持 PENDING、APPROVED、REJECTED")
    private String status;

    @Size(max = 100, message = "reason 长度不能超过 100")
    private String reason;

    @Size(max = 100, message = "keyword 长度不能超过 100")
    private String keyword;
}
