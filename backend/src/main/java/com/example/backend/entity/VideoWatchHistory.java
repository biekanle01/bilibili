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
 * 视频观看历史表
 * </p>
 *
 * @author backend
 * @since 2026-11-29
 */
@Getter
@Setter
@ToString
@TableName("video_watch_history")
public class VideoWatchHistory implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 观看用户 ID
     */
    private Long userId;

    /**
     * 视频 ID
     */
    private Long videoId;

    /**
     * 最后观看进度（秒）
     */
    private Integer progressSeconds;

    /**
     * 视频总时长（秒）
     */
    private Integer durationSeconds;

    /**
     * 最后观看时间
     */
    private LocalDateTime lastWatchedAt;

    /**
     * 首次观看时间
     */
    private LocalDateTime createdAt;

    /**
     * 更新时间
     */
    private LocalDateTime updatedAt;

    /**
     * 逻辑删除：0 正常，1 删除
     */
    @TableLogic
    private Integer isDeleted;
}
