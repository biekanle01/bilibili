-- F-24：用户拉黑（block）与内容屏蔽（mute）
-- 拉黑：限制双方互动关系；屏蔽：在本人浏览体验中隐藏对方内容。二者独立存储。

CREATE TABLE user_block
(
    id         BIGINT   NOT NULL AUTO_INCREMENT COMMENT '主键',
    blocker_id BIGINT   NOT NULL COMMENT '发起拉黑的用户 ID',
    blocked_id BIGINT   NOT NULL COMMENT '被拉黑的用户 ID',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '拉黑时间',
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    is_deleted TINYINT  NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 拉黑中，1 已解除',
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_block_pair (blocker_id, blocked_id),
    KEY idx_user_block_blocker (blocker_id, is_deleted, created_at DESC, id DESC),
    KEY idx_user_block_blocked (blocked_id, is_deleted),
    CONSTRAINT chk_user_block_not_self CHECK (blocker_id <> blocked_id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci COMMENT = '用户拉黑关系表';

CREATE TABLE user_mute
(
    id         BIGINT   NOT NULL AUTO_INCREMENT COMMENT '主键',
    muter_id   BIGINT   NOT NULL COMMENT '发起屏蔽的用户 ID',
    muted_id   BIGINT   NOT NULL COMMENT '被屏蔽的用户 ID',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '屏蔽时间',
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    is_deleted TINYINT  NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 屏蔽中，1 已取消',
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_mute_pair (muter_id, muted_id),
    KEY idx_user_mute_muter (muter_id, is_deleted, created_at DESC, id DESC),
    KEY idx_user_mute_muted (muted_id, is_deleted),
    CONSTRAINT chk_user_mute_not_self CHECK (muter_id <> muted_id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci COMMENT = '用户内容屏蔽关系表';
