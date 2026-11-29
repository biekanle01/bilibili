package com.example.backend.vo;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 管理员用户详情，展示现有用户资料与统计，不包含密码哈希、JWT 等敏感信息。
 */
public record AdminUserDetailVO(
        String id,
        String username,
        String nickname,
        String avatarUrl,
        String bio,
        String role,
        String status,
        LocalDateTime createdAt,
        long videoCount,
        long commentCount,
        long followerCount,
        long followingCount,
        String banReason,
        LocalDateTime bannedAt,
        String bannedBy,
        String bannedByNickname,
        List<AdminUserVideoVO> recentVideos) {
}
