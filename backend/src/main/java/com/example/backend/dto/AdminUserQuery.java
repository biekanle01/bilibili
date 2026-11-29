package com.example.backend.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 管理员用户列表查询参数：服务端分页，支持 UID/昵称搜索、状态筛选与注册时间排序。
 */
@Data
public class AdminUserQuery {

    @Min(value = 1, message = "page 最小为 1")
    private int page = 1;

    @Min(value = 1, message = "size 最小为 1")
    @Max(value = 50, message = "size 最大为 50")
    private int size = 20;

    @Positive(message = "uid 必须为正整数")
    private Long uid;

    @Size(max = 20, message = "nickname 长度不能超过 20")
    private String nickname;

    @Pattern(regexp = "ACTIVE|BANNED", message = "status 仅支持 ACTIVE、BANNED")
    private String status;

    @Pattern(regexp = "LATEST|OLDEST", message = "sort 仅支持 LATEST、OLDEST")
    private String sort;
}
