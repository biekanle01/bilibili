package com.example.backend.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 管理首页最近注册用户行，仅包含公开字段。
 */
@Data
public class AdminRecentUserRow {

    private Long id;

    private String username;

    private String nickname;

    private String avatarUrl;

    private LocalDateTime createdAt;
}
