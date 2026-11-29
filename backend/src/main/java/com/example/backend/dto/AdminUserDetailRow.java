package com.example.backend.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 管理员用户详情行：用户资料 + 统计 + 最近封禁信息，敏感字段一律不查询。
 */
@Data
public class AdminUserDetailRow {

    private Long id;

    private String username;

    private String nickname;

    private String avatarUrl;

    private String bio;

    private String role;

    private String status;

    private LocalDateTime createdAt;

    private Long videoCount;

    private Long commentCount;

    private Long followerCount;

    private Long followingCount;

    private String banReason;

    private LocalDateTime bannedAt;

    private Long bannedBy;

    private String bannedByNickname;
}
