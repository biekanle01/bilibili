package com.example.backend.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * <p>
 * 视频弹幕举报表
 * </p>
 *
 * @author backend
 * @since 2026-11-29
 */
@Getter
@Setter
@ToString
@TableName("video_danmaku_report")
public class VideoDanmakuReport implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 被举报弹幕 ID
     */
    private Long danmakuId;

    /**
     * 举报用户 ID
     */
    private Long reporterUserId;

    /**
     * 举报原因
     */
    private String reason;

    /**
     * 补充说明
     */
    private String description;

    /**
     * 状态：PENDING/APPROVED/REJECTED
     */
    private String status;

    /**
     * 审核管理员 ID，未审核时为空
     */
    private Long reviewerUserId;

    /**
     * 审核时间，未审核时为空
     */
    private LocalDateTime reviewedAt;

    /**
     * 审核备注
     */
    private String reviewNote;

    /**
     * 创建时间
     */
    private LocalDateTime createdAt;
}
