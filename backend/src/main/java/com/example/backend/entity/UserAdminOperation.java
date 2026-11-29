package com.example.backend.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 用户管理操作记录（封禁/解封），只追加不修改。
 */
@Data
@TableName("user_admin_operation")
public class UserAdminOperation {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long adminUserId;

    private Long targetUserId;

    /**
     * 操作类型：BAN/UNBAN。
     */
    private String operationType;

    private String reason;

    private LocalDateTime createdAt;
}
