-- F-28 管理员后台视频管理：审核状态、可见状态与视频管理操作记录
-- 说明：仅新增视频状态字段与操作记录表，不改动历史迁移或既有视频数据。
-- 状态口径：
--   is_deleted        用户主动删除（既有字段，本次不改变语义）
--   processing_status 视频处理状态（既有字段，失败视频不可播放）
--   review_status     视频审核状态（本次新增，存量视频默认 APPROVED）
--   visibility_status 管理员可见状态（本次新增，存量视频默认 VISIBLE）
-- 管理员下架只切换 visibility_status，不删除原始视频文件与数据库记录。

ALTER TABLE video
    ADD COLUMN review_status     VARCHAR(20) NOT NULL DEFAULT 'APPROVED' COMMENT '审核状态：PENDING 待审核 / APPROVED 审核通过 / REJECTED 审核未通过' AFTER processing_status,
    ADD COLUMN visibility_status VARCHAR(20) NOT NULL DEFAULT 'VISIBLE' COMMENT '可见状态：VISIBLE 公开 / HIDDEN 管理员下架' AFTER review_status;

-- 管理员列表的可见状态 + 审核状态 + 投稿时间组合筛选
CREATE INDEX idx_video_admin_filter ON video (visibility_status, review_status, created_at DESC, id DESC);

-- 管理员按投稿用户 UID 筛选
CREATE INDEX idx_video_admin_user ON video (user_id, created_at DESC, id DESC);

-- 视频管理操作记录：只追加、不修改，记录管理员、视频、操作类型、原因与时间
CREATE TABLE video_admin_operation
(
    id              BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    video_id        BIGINT       NOT NULL COMMENT '被操作视频 ID',
    admin_user_id   BIGINT       NOT NULL COMMENT '操作管理员 ID',
    operation_type  VARCHAR(20)  NOT NULL COMMENT '操作类型：TAKEDOWN 下架 / RESTORE 恢复',
    reason          VARCHAR(500) NULL COMMENT '操作原因',
    created_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '操作时间',
    PRIMARY KEY (id),
    KEY idx_video_admin_operation_video (video_id, created_at DESC, id DESC),
    KEY idx_video_admin_operation_admin (admin_user_id, created_at, id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci COMMENT = '视频管理操作记录表';
