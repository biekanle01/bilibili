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
 * 视频点赞表
 * </p>
 *
 * @author backend
 * @since 2026-11-29
 */
@Getter
@Setter
@ToString
@TableName("video_like")
public class VideoLike implements Serializable {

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
     * 点赞用户 ID
     */
    private Long userId;

    /**
     * 首次点赞时间
     */
    private LocalDateTime createdAt;

    /**
     * 逻辑删除：0 已点赞，1 已取消
     */
    @TableLogic
    private Integer isDeleted;
}
