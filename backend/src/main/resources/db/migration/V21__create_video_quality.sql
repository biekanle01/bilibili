-- F-26：视频多清晰度播放
-- 每个视频按原始分辨率生成多个清晰度版本，独立记录文件与处理状态。
-- 历史视频没有记录，播放器继续使用 video.video_url 单文件播放。

CREATE TABLE video_quality
(
    id            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    video_id      BIGINT       NOT NULL COMMENT '视频 ID',
    quality_label VARCHAR(20)  NOT NULL COMMENT '清晰度标识：360P/480P/720P/1080P',
    quality_rank  INT          NOT NULL COMMENT '清晰度排序，数值越大越清晰',
    width         INT          NOT NULL COMMENT '视频宽度（像素）',
    height        INT          NOT NULL COMMENT '视频高度（像素）',
    object_key    VARCHAR(255) NULL COMMENT 'MinIO 对象 Key',
    video_url     VARCHAR(500) NULL COMMENT '播放地址',
    file_size     BIGINT       NULL COMMENT '文件大小（字节）',
    status        VARCHAR(20)  NOT NULL DEFAULT 'PENDING' COMMENT '处理状态：PENDING/PROCESSING/COMPLETED/FAILED',
    error_message VARCHAR(1000) NULL COMMENT '转码失败原因',
    created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_video_quality_label (video_id, quality_label),
    KEY idx_video_quality_video (video_id, status, quality_rank DESC)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci COMMENT = '视频清晰度版本表';
