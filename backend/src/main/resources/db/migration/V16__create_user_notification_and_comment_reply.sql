-- F-17：站内通知表 + 评论回复关系
-- 通知收件人列表索引：按接收者过滤后按创建时间倒序分页
CREATE TABLE user_notification
(
    id           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    recipient_id BIGINT       NOT NULL COMMENT '通知接收者用户 ID',
    sender_id    BIGINT       NOT NULL COMMENT '触发通知的用户 ID',
    type         VARCHAR(30)  NOT NULL COMMENT '通知类型：VIDEO_LIKE/VIDEO_COMMENT/COMMENT_REPLY/USER_FOLLOW',
    target_type  VARCHAR(20)  NOT NULL COMMENT '关联对象类型：VIDEO/COMMENT/USER',
    target_id    BIGINT       NOT NULL COMMENT '关联对象 ID',
    video_id     BIGINT       NULL COMMENT '关联视频 ID，用于评论回复定位视频',
    content      VARCHAR(500) NULL COMMENT '通知描述或评论摘要',
    is_read      TINYINT      NOT NULL DEFAULT 0 COMMENT '是否已读：0 未读，1 已读',
    created_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    is_deleted   TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常，1 删除',
    PRIMARY KEY (id),
    KEY idx_notification_recipient_list (recipient_id, is_deleted, created_at DESC, id DESC),
    KEY idx_notification_recipient_unread (recipient_id, is_deleted, is_read)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci COMMENT = '站内通知表';

-- 评论回复：顶层评论为空，回复评论指向被回复评论
ALTER TABLE video_comment
    ADD COLUMN parent_comment_id BIGINT NULL COMMENT '被回复的评论 ID，顶层评论为空' AFTER user_id;
