-- 视频收藏表：同一用户对同一视频最多一条记录，取消收藏通过逻辑删除标记
CREATE TABLE video_favorite
(
    id         BIGINT   NOT NULL AUTO_INCREMENT COMMENT '主键',
    user_id    BIGINT   NOT NULL COMMENT '收藏用户 ID',
    video_id   BIGINT   NOT NULL COMMENT '视频 ID',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '收藏时间（再次收藏会刷新）',
    is_deleted TINYINT  NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 已收藏，1 已取消',
    PRIMARY KEY (id),
    UNIQUE KEY uk_favorite_user_video (user_id, video_id),
    KEY idx_favorite_user_list (user_id, is_deleted, created_at DESC, id DESC),
    KEY idx_favorite_video_count (video_id, is_deleted)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci COMMENT = '视频收藏表';
