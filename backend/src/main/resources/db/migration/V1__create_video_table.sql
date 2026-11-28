CREATE TABLE video
(
    id           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    title        VARCHAR(120) NOT NULL COMMENT '视频标题',
    cover_url    VARCHAR(500) NOT NULL COMMENT '封面地址',
    video_url    VARCHAR(500) NOT NULL COMMENT '视频地址（MP4）',
    duration_sec INT          NOT NULL COMMENT '视频时长（秒）',
    play_count   BIGINT       NOT NULL DEFAULT 0 COMMENT '播放量',
    up_name      VARCHAR(60)  NOT NULL COMMENT 'UP 主昵称',
    description  TEXT         NULL COMMENT '视频简介',
    created_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    is_deleted   TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常，1 删除',
    PRIMARY KEY (id),
    KEY idx_video_list (is_deleted, created_at DESC, id DESC)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci COMMENT = '视频表';
