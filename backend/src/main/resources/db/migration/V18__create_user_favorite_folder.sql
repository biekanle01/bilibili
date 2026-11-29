-- F-21：收藏夹分组
-- 每个用户一个默认收藏夹；默认收藏夹名称固定，配合 (user_id, name_normalized) 唯一索引保证单默认夹
CREATE TABLE user_favorite_folder
(
    id              BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    user_id         BIGINT      NOT NULL COMMENT '所属用户 ID',
    name            VARCHAR(20) NOT NULL COMMENT '收藏夹名称',
    name_normalized VARCHAR(20) NOT NULL COMMENT '规范化名称，用于同一用户重名校验',
    is_default      TINYINT     NOT NULL DEFAULT 0 COMMENT '是否默认收藏夹：0 否，1 是',
    created_at      DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at      DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_favorite_folder_name (user_id, name_normalized),
    KEY idx_user_favorite_folder_list (user_id, is_default DESC, created_at, id),
    CONSTRAINT chk_user_favorite_folder_default CHECK (is_default IN (0, 1))
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci COMMENT = '用户收藏夹';

-- 为历史用户创建默认收藏夹
INSERT INTO user_favorite_folder (user_id, name, name_normalized, is_default)
SELECT u.id, '默认收藏夹', '默认收藏夹', 1
FROM app_user u;

-- 收藏记录关联收藏夹
ALTER TABLE video_favorite
    ADD COLUMN folder_id BIGINT NULL COMMENT '收藏夹 ID' AFTER video_id;

-- 历史收藏统一进入默认收藏夹
UPDATE video_favorite f
    INNER JOIN user_favorite_folder d
        ON d.user_id = f.user_id AND d.is_default = 1
SET f.folder_id = d.id;

-- 回填完成后收敛为非空
ALTER TABLE video_favorite
    MODIFY COLUMN folder_id BIGINT NOT NULL COMMENT '收藏夹 ID';

-- 收藏夹内视频分页
CREATE INDEX idx_favorite_folder_list
    ON video_favorite (folder_id, is_deleted, created_at DESC, id DESC);
