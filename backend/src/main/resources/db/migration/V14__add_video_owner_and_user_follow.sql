-- F-15：视频投稿归属、用户简介与关注关系
ALTER TABLE app_user
    ADD COLUMN bio VARCHAR(200) NULL COMMENT '个人简介' AFTER avatar_url;

ALTER TABLE video
    ADD COLUMN user_id BIGINT NULL COMMENT '投稿用户 ID，历史种子数据可能为空' AFTER id;

-- 可确认归属的历史视频：上传任务中记录了发布结果，按 video_id 回填
UPDATE video v
    JOIN video_upload_task t ON t.video_id = v.id AND t.status = 'COMPLETED'
SET v.user_id = t.user_id
WHERE v.user_id IS NULL;

-- 个人主页投稿列表：用户 + 可见状态 + 发布时间倒序
CREATE INDEX idx_video_user_published
    ON video (user_id, is_deleted, processing_status, created_at DESC, id DESC);

-- 关注关系：follower_id 发起关注，following_id 被关注
CREATE TABLE user_follow
(
    id           BIGINT   NOT NULL AUTO_INCREMENT COMMENT '主键',
    follower_id  BIGINT   NOT NULL COMMENT '发起关注的用户 ID',
    following_id BIGINT   NOT NULL COMMENT '被关注用户 ID',
    created_at   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '关注时间（再次关注会刷新）',
    updated_at   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    is_deleted   TINYINT  NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 关注中，1 已取消',
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_follow_pair (follower_id, following_id),
    KEY idx_user_follow_following (follower_id, is_deleted, created_at DESC, id DESC),
    KEY idx_user_follow_followers (following_id, is_deleted, created_at DESC, id DESC),
    CONSTRAINT chk_user_follow_not_self CHECK (follower_id <> following_id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci COMMENT = '用户关注关系表';
