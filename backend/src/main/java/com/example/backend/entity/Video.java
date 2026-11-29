package com.example.backend.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * <p>
 * 视频表
 * </p>
 *
 * @author backend
 * @since 2026-11-29
 */
@Getter
@Setter
@ToString
public class Video implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 投稿用户 ID，历史种子数据可能为空
     */
    private Long userId;

    /**
     * 视频标题
     */
    private String title;

    /**
     * 封面地址
     */
    private String coverUrl;

    /**
     * 视频地址（MP4）
     */
    private String videoUrl;

    /**
     * F-10 原始上传对象 Key
     */
    private String sourceObjectKey;

    /**
     * 处理状态：PENDING/PROCESSING/COMPLETED/FAILED
     */
    private String processingStatus;

    /**
     * 最近一次处理失败原因
     */
    private String processingError;

    /**
     * 审核状态：PENDING/APPROVED/REJECTED
     */
    private String reviewStatus;

    /**
     * 管理员可见状态：VISIBLE/HIDDEN
     */
    private String visibilityStatus;

    /**
     * 已尝试处理次数
     */
    private Integer processingAttempts;

    /**
     * 最近一次处理开始时间
     */
    private LocalDateTime processingStartedAt;

    /**
     * 处理完成时间
     */
    private LocalDateTime processingCompletedAt;

    /**
     * 视频宽度（像素）
     */
    private Integer width;

    /**
     * 视频高度（像素）
     */
    private Integer height;

    /**
     * 视频编码格式
     */
    private String codec;

    /**
     * 标准播放文件大小（字节）
     */
    private Long fileSize;

    /**
     * 视频时长（秒）
     */
    private Integer durationSec;

    /**
     * 播放量
     */
    private Long playCount;

    /**
     * UP 主昵称
     */
    private String upName;

    /**
     * 分类 ID
     */
    private Long categoryId;

    /**
     * 视频简介
     */
    private String description;

    /**
     * 创建时间
     */
    private LocalDateTime createdAt;

    /**
     * 逻辑删除：0 正常，1 删除
     */
    @TableLogic
    private Integer isDeleted;
}
