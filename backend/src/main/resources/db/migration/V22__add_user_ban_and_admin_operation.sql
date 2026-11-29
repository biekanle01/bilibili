-- F-28 管理员后台用户管理：账号状态（封禁/解封）与用户管理操作记录
-- 说明：仅新增字段与表，不改动历史迁移与既有用户数据；存量用户默认为 ACTIVE。

ALTER TABLE app_user
    ADD COLUMN status     VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE' COMMENT '账号状态：ACTIVE 正常 / BANNED 已封禁' AFTER role,
    ADD COLUMN ban_reason VARCHAR(500) NULL COMMENT '最近一次封禁原因' AFTER status,
    ADD COLUMN banned_at  DATETIME     NULL COMMENT '最近一次封禁时间' AFTER ban_reason,
    ADD COLUMN banned_by  BIGINT       NULL COMMENT '最近一次封禁管理员 ID' AFTER banned_at;

-- 管理员列表按状态筛选 + 注册时间排序
CREATE INDEX idx_app_user_status_created ON app_user (status, created_at DESC, id DESC);

-- 用户管理操作记录：只追加、不删除，为后续管理员审计模块保留扩展空间
CREATE TABLE user_admin_operation
(
    id              BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    admin_user_id   BIGINT       NOT NULL COMMENT '操作管理员 ID',
    target_user_id  BIGINT       NOT NULL COMMENT '被操作用户 ID',
    operation_type  VARCHAR(20)  NOT NULL COMMENT '操作类型：BAN 封禁 / UNBAN 解封',
    reason          VARCHAR(500) NULL COMMENT '操作原因',
    created_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '操作时间',
    PRIMARY KEY (id),
    KEY idx_user_admin_operation_target (target_user_id, created_at DESC, id DESC),
    KEY idx_user_admin_operation_admin (admin_user_id, created_at, id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci COMMENT = '用户管理操作记录表';
