package com.example.backend.dto;

import lombok.Data;

/**
 * 关注/粉丝列表联表查询行。
 */
@Data
public class UserSummaryRow {

    private Long id;

    private String nickname;

    private String avatarUrl;

    private String bio;

    private Boolean followed;
}
