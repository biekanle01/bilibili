package com.example.backend.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 视频管理操作记录（下架/恢复），只追加不修改。
 */
@Data
@TableName("video_admin_operation")
public class VideoAdminOperation {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long videoId;

    private Long adminUserId;

    /**
     * 操作类型：TAKEDOWN/RESTORE。
     */
    private String operationType;

    private String reason;

    private LocalDateTime createdAt;
}
