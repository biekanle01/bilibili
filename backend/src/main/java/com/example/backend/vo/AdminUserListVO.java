package com.example.backend.vo;

import java.time.LocalDateTime;

/**
 * 管理员用户列表项，只暴露必要字段，不包含密码哈希等敏感信息。
 */
public record AdminUserListVO(
        String id,
        String username,
        String nickname,
        String avatarUrl,
        String role,
        String status,
        LocalDateTime createdAt,
        long videoCount) {
}
