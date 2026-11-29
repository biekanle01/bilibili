-- F-29 管理员评论管理：评论删除操作记录
-- 复用 video_comment 现有逻辑删除机制；本表仅记录管理员对评论执行的操作，不修改评论与弹幕历史迁移。
CREATE TABLE admin_comment_operation
(
    id               BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    comment_id       BIGINT       NOT NULL COMMENT '被操作的评论 ID',
    video_id         BIGINT       NULL COMMENT '评论所属视频 ID（冗余，便于按内容定位）',
    content_type     VARCHAR(20)  NOT NULL DEFAULT 'COMMENT' COMMENT '内容类型，当前固定 COMMENT',
    action           VARCHAR(20)  NOT NULL COMMENT '操作类型：DELETE',
    reason           VARCHAR(500) NOT NULL COMMENT '操作原因',
    operator_user_id BIGINT       NOT NULL COMMENT '执行操作的管理员用户 ID',
    created_at       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '操作时间',
    PRIMARY KEY (id),
    KEY idx_admin_comment_operation_comment (comment_id, created_at DESC, id DESC),
    KEY idx_admin_comment_operation_operator (operator_user_id, created_at DESC)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci COMMENT = '管理员评论操作记录表';
