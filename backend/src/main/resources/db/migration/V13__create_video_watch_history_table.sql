-- 观看历史表：同一用户对同一视频只保留一条记录，重复观看更新进度
CREATE TABLE video_watch_history
(
    id               BIGINT   NOT NULL AUTO_INCREMENT COMMENT '主键',
    user_id          BIGINT   NOT NULL COMMENT '观看用户 ID',
    video_id         BIGINT   NOT NULL COMMENT '视频 ID',
    progress_seconds INT      NOT NULL DEFAULT 0 COMMENT '最后观看进度（秒）',
    duration_seconds INT      NOT NULL DEFAULT 0 COMMENT '视频总时长（秒）',
    last_watched_at  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '最后观看时间',
    created_at       DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '首次观看时间',
    updated_at       DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    is_deleted       TINYINT  NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常，1 删除',
    PRIMARY KEY (id),
    UNIQUE KEY uk_watch_history_user_video (user_id, video_id),
    KEY idx_watch_history_user_last (user_id, is_deleted, last_watched_at DESC, id DESC)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci COMMENT = '视频观看历史表';
