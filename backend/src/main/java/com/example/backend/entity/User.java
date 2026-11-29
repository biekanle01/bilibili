package com.example.backend.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 用户表实体。
 */
@Data
@TableName("app_user")
public class User {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private String username;

    private String usernameNormalized;

    private String passwordHash;

    private String nickname;

    private String nicknameNormalized;

    private String avatarUrl;

    private String bio;

    /**
     * 角色：USER/ADMIN/SUPER_ADMIN，默认 USER，仅由服务端可信数据维护。
     */
    private String role;

    /**
     * 账号状态：ACTIVE/BANNED，默认 ACTIVE，仅由管理员用户管理接口维护。
     */
    private String status;

    private String banReason;

    private LocalDateTime bannedAt;

    private Long bannedBy;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    @TableLogic
    private Integer isDeleted;

    private Integer version;
}
