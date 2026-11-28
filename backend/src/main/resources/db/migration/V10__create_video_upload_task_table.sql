-- 视频上传任务表：记录预签名直传任务、状态与发布结果
CREATE TABLE video_upload_task
(
    id                BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    upload_id         VARCHAR(64)  NOT NULL COMMENT '上传任务 ID',
    user_id           BIGINT       NOT NULL COMMENT '上传用户 ID',
    object_key        VARCHAR(255) NOT NULL COMMENT 'MinIO 对象键',
    original_filename VARCHAR(255) NOT NULL COMMENT '原始文件名',
    content_type      VARCHAR(100) NOT NULL COMMENT '声明的 MIME 类型',
    declared_size     BIGINT       NOT NULL COMMENT '声明的文件大小（字节）',
    status            VARCHAR(20)  NOT NULL DEFAULT 'PENDING' COMMENT '状态：PENDING/COMPLETED/CANCELLED/EXPIRED',
    video_id          BIGINT       NULL COMMENT '发布后的视频 ID',
    expires_at        DATETIME     NOT NULL COMMENT '上传任务过期时间',
    created_at        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_upload_task_upload_id (upload_id),
    UNIQUE KEY uk_upload_task_object_key (object_key),
    KEY idx_upload_task_user (user_id, status),
    KEY idx_upload_task_cleanup (status, expires_at)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci COMMENT = '视频上传任务表';
