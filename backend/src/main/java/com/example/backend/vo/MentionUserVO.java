package com.example.backend.vo;

/**
 * @ 用户搜索结果：只暴露公开资料。
 */
public record MentionUserVO(
        String id,
        String nickname,
        String avatarUrl) {
}
