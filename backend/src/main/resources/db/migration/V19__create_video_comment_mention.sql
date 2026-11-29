-- F-22：评论 @ 用户关系
-- 一条评论可提及多个用户；同一评论对同一用户只保留一条关系
CREATE TABLE video_comment_mention
(
    id                 BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    comment_id         BIGINT      NOT NULL COMMENT '评论 ID',
    mentioned_user_id  BIGINT      NOT NULL COMMENT '被提及用户 ID',
    mentioned_nickname VARCHAR(20) NOT NULL COMMENT '提及时的昵称快照，用于匹配评论正文',
    created_at         DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_comment_mention_user (comment_id, mentioned_user_id),
    KEY idx_comment_mention_user (mentioned_user_id, created_at DESC, id DESC),
    KEY idx_comment_mention_comment (comment_id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci COMMENT = '评论提及用户关系';
