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
 * 视频上传任务表
 * </p>
 *
 * @author backend
 * @since 2026-11-29
 */
@Getter
@Setter
@ToString
@TableName("video_upload_task")
public class VideoUploadTask implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 上传任务 ID
     */
    private String uploadId;

    /**
     * 上传用户 ID
     */
    private Long userId;

    /**
     * MinIO 对象键
     */
    private String objectKey;

    /**
     * 原始文件名
     */
    private String originalFilename;

    /**
     * 声明的 MIME 类型
     */
    private String contentType;

    /**
     * 声明的文件大小（字节）
     */
    private Long declaredSize;

    /**
     * 状态：PENDING/COMPLETED/CANCELLED/EXPIRED
     */
    private String status;

    /**
     * 发布后的视频 ID
     */
    private Long videoId;

    /**
     * 上传任务过期时间
     */
    private LocalDateTime expiresAt;

    /**
     * 创建时间
     */
    private LocalDateTime createdAt;

    /**
     * 更新时间
     */
    private LocalDateTime updatedAt;
}
