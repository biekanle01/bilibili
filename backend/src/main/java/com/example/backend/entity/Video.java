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
