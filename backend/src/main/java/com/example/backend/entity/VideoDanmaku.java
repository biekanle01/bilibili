package com.example.backend.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * <p>
 * 视频弹幕表
 * </p>
 *
 * @author backend
 * @since 2026-11-29
 */
@Getter
@Setter
@ToString
@TableName("video_danmaku")
public class VideoDanmaku implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 视频 ID
     */
    private Long videoId;

    /**
     * 发送用户 ID
     */
    private Long userId;

    /**
     * 弹幕内容（纯文本）
     */
    private String content;

    /**
     * 相对视频时间位置（毫秒）
     */
    private Long timeOffsetMs;

    /**
     * 类型：SCROLL/TOP/BOTTOM
     */
    private String type;

    /**
     * 颜色 #RRGGBB
     */
    private String color;

    /**
     * 字号：SMALL/MEDIUM/LARGE
     */
    private String fontSize;

    /**
     * 状态：NORMAL/REJECTED
     */
    private String status;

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
