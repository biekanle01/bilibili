-- 视频点赞表：一个用户对同一视频最多一条记录，点赞/取消点赞通过状态位切换
CREATE TABLE video_like
(
    id         BIGINT   NOT NULL AUTO_INCREMENT COMMENT '主键',
    video_id   BIGINT   NOT NULL COMMENT '视频 ID',
    user_id    BIGINT   NOT NULL COMMENT '点赞用户 ID',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '首次点赞时间',
    is_deleted TINYINT  NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 已点赞，1 已取消',
    PRIMARY KEY (id),
    UNIQUE KEY uk_like_video_user (video_id, user_id),
    KEY idx_like_video_count (video_id, is_deleted)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci COMMENT = '视频点赞表';
