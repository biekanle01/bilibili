package com.example.backend.vo;

import java.time.LocalDateTime;

/**
 * UP 主个人主页公开资料与统计信息。
 * id 使用字符串返回，避免前端 JavaScript 大整数精度丢失。
 */
public record SpaceProfileVO(
        String id,
        String nickname,
        String avatarUrl,
        String bio,
        LocalDateTime createdAt,
        long videoCount,
        long followingCount,
        long followerCount,
        boolean followed,
        boolean self,
        boolean blocked,
        boolean muted) {
}
