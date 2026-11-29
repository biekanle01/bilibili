package com.example.backend.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 管理员用户列表行：只包含列表展示所需的公开字段与投稿数。
 */
@Data
public class AdminUserRow {

    private Long id;

    private String username;

    private String nickname;

    private String avatarUrl;

    private String role;

    private String status;

    private LocalDateTime createdAt;

    private Long videoCount;
}
