package com.example.backend.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * Access Token 黑名单记录，按 jti 撤销，Token 自然过期后可清理。
 */
@Data
@TableName("token_blacklist")
public class TokenBlacklistEntry {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private String jti;

    private Long userId;

    private String sessionId;

    private LocalDateTime expiresAt;

    private LocalDateTime createdAt;
}
