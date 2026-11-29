package com.example.backend.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 用户登录会话：服务端权威设备身份，Refresh Token 仅保存摘要。
 */
@Data
@TableName("user_session")
public class UserSession {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private String sessionId;

    private Long userId;

    private String refreshTokenHash;

    private String previousRefreshTokenHash;

    private String deviceName;

    private String os;

    private String browser;

    private String ipAddress;

    private String userAgent;

    private LocalDateTime loginAt;

    private LocalDateTime lastActiveAt;

    private LocalDateTime expiresAt;

    private LocalDateTime revokedAt;

    private String status;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
