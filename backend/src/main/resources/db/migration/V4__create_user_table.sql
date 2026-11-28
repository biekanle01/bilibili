-- 用户表：登录名大小写不敏感唯一性由 username_normalized 唯一索引保证
CREATE TABLE app_user
(
    id                  BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    username            VARCHAR(20)  NOT NULL COMMENT '登录名，保留用户输入大小写，用于展示',
    username_normalized VARCHAR(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL
        COMMENT '规范化登录名（trim + 小写），唯一性依据',
    password_hash       VARCHAR(100) NOT NULL COMMENT 'BCrypt 密码哈希',
    nickname            VARCHAR(20)  NOT NULL COMMENT '昵称，默认等于 username',
    avatar_url          VARCHAR(500) NULL COMMENT '头像地址，P0 固定为 NULL',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    is_deleted          TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常，1 删除',
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_username_normalized (username_normalized)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci COMMENT = '用户表';
