package com.example.backend.vo;

/**
 * 关注/粉丝列表中的用户摘要，只暴露公开资料。
 */
public record UserSummaryVO(
        String id,
        String nickname,
        String avatarUrl,
        String bio,
        boolean followed) {
}
