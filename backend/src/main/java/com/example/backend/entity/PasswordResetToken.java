package com.example.backend.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 密码重置凭证，仅保存 SHA-256 摘要，一次性使用。
 */
@Data
@TableName("password_reset_token")
public class PasswordResetToken {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long userId;

    private String tokenHash;

    private LocalDateTime expiresAt;

    private LocalDateTime usedAt;

    private String ipAddress;

    private LocalDateTime createdAt;
}
