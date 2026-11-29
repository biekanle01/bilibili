package com.example.backend.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 管理员评论联表查询行，一次带出评论、作者与视频信息，避免 N+1。
 */
@Data
public class AdminCommentRow {

    private Long id;

    private Long videoId;

    private String videoTitle;

    private Long userId;

    private String username;

    private String nickname;

    private String avatarUrl;

    private Long parentId;

    private String content;

    private Integer isDeleted;

    private LocalDateTime createdAt;
}
