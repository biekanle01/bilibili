-- 视频处理：处理状态、元信息与原始对象引用
ALTER TABLE video
    ADD COLUMN source_object_key     VARCHAR(255) NULL COMMENT 'F-10 原始上传对象 Key' AFTER video_url,
    ADD COLUMN processing_status     VARCHAR(20)  NOT NULL DEFAULT 'COMPLETED' COMMENT '处理状态：PENDING/PROCESSING/COMPLETED/FAILED' AFTER source_object_key,
    ADD COLUMN processing_error      VARCHAR(1000) NULL COMMENT '最近一次处理失败原因' AFTER processing_status,
    ADD COLUMN processing_attempts   INT          NOT NULL DEFAULT 0 COMMENT '已尝试处理次数' AFTER processing_error,
    ADD COLUMN processing_started_at DATETIME     NULL COMMENT '最近一次处理开始时间' AFTER processing_attempts,
    ADD COLUMN processing_completed_at DATETIME   NULL COMMENT '处理完成时间' AFTER processing_started_at,
    ADD COLUMN width                 INT          NULL COMMENT '视频宽度（像素）' AFTER processing_completed_at,
    ADD COLUMN height                INT          NULL COMMENT '视频高度（像素）' AFTER width,
    ADD COLUMN codec                 VARCHAR(50)  NULL COMMENT '视频编码格式' AFTER height,
    ADD COLUMN file_size             BIGINT       NULL COMMENT '标准播放文件大小（字节）' AFTER codec;

-- 历史视频已可播放，直接视为处理完成
UPDATE video
SET processing_status = 'COMPLETED',
    processing_completed_at = COALESCE(created_at, NOW())
WHERE processing_status = 'COMPLETED';

CREATE INDEX idx_video_processing ON video (processing_status, processing_attempts, id);
