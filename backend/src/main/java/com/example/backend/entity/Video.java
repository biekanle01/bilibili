package com.example.backend.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 视频表实体。
 */
@Data
@TableName("video")
public class Video {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private String title;

    private String coverUrl;

    private String videoUrl;

    private Integer durationSec;

    private Long playCount;

    private String upName;

    private String description;

    private LocalDateTime createdAt;

    @TableLogic
    private Integer isDeleted;
}
