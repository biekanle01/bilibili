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
 * 视频清晰度版本表。
 */
@Getter
@Setter
@ToString
@TableName("video_quality")
public class VideoQuality implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 视频 ID。
     */
    private Long videoId;

    /**
     * 清晰度标识，例如 720P。
     */
    private String qualityLabel;

    /**
     * 清晰度排序，数值越大越清晰。
     */
    private Integer qualityRank;

    private Integer width;

    private Integer height;

    /**
     * MinIO 对象 Key。
     */
    private String objectKey;

    /**
     * 播放地址。
     */
    private String videoUrl;

    /**
     * 文件大小（字节）。
     */
    private Long fileSize;

    /**
     * 处理状态：PENDING/PROCESSING/COMPLETED/FAILED。
     */
    private String status;

    /**
     * 转码失败原因。
     */
    private String errorMessage;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
