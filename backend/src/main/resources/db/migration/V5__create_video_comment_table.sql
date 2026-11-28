-- 视频评论表：按视频分页查询，逻辑删除
CREATE TABLE video_comment
(
    id         BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    video_id   BIGINT       NOT NULL COMMENT '视频 ID',
    user_id    BIGINT       NOT NULL COMMENT '评论作者 ID',
    content    VARCHAR(500) NOT NULL COMMENT '评论内容（纯文本）',
    created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    is_deleted TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常，1 删除',
    PRIMARY KEY (id),
    KEY idx_comment_video_list (video_id, is_deleted, created_at DESC, id DESC)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci COMMENT = '视频评论表';
