-- 账号认证安全与头像历史：多设备会话、Token 黑名单、密码重置凭证、头像历史
-- 说明：仅新增表与安全扩字段；不修改已有历史迁移，不删除用户数据。

-- 1. 昵称唯一化字段扩容：NFKC 规范化后可能超过原始 16 个码点（兼容字符会展开）。
--    展示字段 nickname 仍保持 VARCHAR(20)，唯一性依据 nickname_normalized 扩容到可容纳规范化结果。
ALTER TABLE app_user
    MODIFY COLUMN nickname_normalized VARCHAR(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL
        COMMENT '规范化昵称（NFKC+小写+空白折叠），唯一性依据';

-- 2. 多设备登录会话
CREATE TABLE user_session
(
    id                        BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    session_id                VARCHAR(36)  NOT NULL COMMENT '服务端会话标识（权威设备身份）',
    user_id                   BIGINT       NOT NULL COMMENT '用户 ID',
    refresh_token_hash        CHAR(64)     NOT NULL COMMENT '当前 Refresh Token 的 SHA-256 摘要',
    previous_refresh_token_hash CHAR(64)   NULL COMMENT '上一代 Refresh Token 摘要，用于重放检测',
    device_name               VARCHAR(100) NULL COMMENT '设备描述（来自 User-Agent，仅作展示）',
    os                        VARCHAR(100) NULL COMMENT '操作系统描述',
    browser                   VARCHAR(100) NULL COMMENT '浏览器描述',
    ip_address                VARCHAR(64)  NULL COMMENT '登录 IP（隐私保留，定期清理）',
    user_agent                VARCHAR(512) NULL COMMENT '原始 User-Agent',
    login_at                  DATETIME     NOT NULL COMMENT '登录时间',
    last_active_at            DATETIME     NOT NULL COMMENT '最后活跃时间',
    expires_at                DATETIME     NOT NULL COMMENT '会话过期时间',
    revoked_at                DATETIME     NULL COMMENT '撤销时间',
    status                    VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE/REVOKED/EXPIRED',
    created_at                DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at                DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_session_session_id (session_id),
    KEY idx_user_session_user_status (user_id, status),
    KEY idx_user_session_refresh_hash (refresh_token_hash),
    KEY idx_user_session_previous_hash (previous_refresh_token_hash),
    KEY idx_user_session_expires_at (expires_at)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci COMMENT = '用户登录会话';

-- 3. Access Token 黑名单（按 jti 撤销）
CREATE TABLE token_blacklist
(
    id         BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    jti        VARCHAR(36) NOT NULL COMMENT 'Access Token 唯一标识',
    user_id    BIGINT      NOT NULL COMMENT '用户 ID',
    session_id VARCHAR(36) NULL COMMENT '所属会话',
    expires_at DATETIME    NOT NULL COMMENT '该 Token 自然过期时间，到期后可清理',
    created_at DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_token_blacklist_jti (jti),
    KEY idx_token_blacklist_expires_at (expires_at)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci COMMENT = '已撤销 Access Token 黑名单';

-- 4. 密码找回凭证（仅保存摘要）
CREATE TABLE password_reset_token
(
    id         BIGINT     NOT NULL AUTO_INCREMENT COMMENT '主键',
    user_id    BIGINT     NOT NULL COMMENT '用户 ID',
    token_hash CHAR(64)   NOT NULL COMMENT '重置凭证 SHA-256 摘要',
    expires_at DATETIME   NOT NULL COMMENT '过期时间',
    used_at    DATETIME   NULL COMMENT '使用时间，非空表示已失效',
    ip_address VARCHAR(64) NULL COMMENT '请求 IP',
    created_at DATETIME   NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_password_reset_token_hash (token_hash),
    KEY idx_password_reset_user (user_id, created_at)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci COMMENT = '密码重置凭证';

-- 5. 头像历史与审核状态
CREATE TABLE user_avatar_history
(
    id            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    user_id       BIGINT       NOT NULL COMMENT '用户 ID',
    object_key    VARCHAR(255) NOT NULL COMMENT '对象存储 Key（不可变 UUID）',
    avatar_url    VARCHAR(1000) NOT NULL COMMENT '按统一 CDN/MinIO 规则生成的头像地址',
    image_format  VARCHAR(10)   NOT NULL COMMENT '图片格式：jpg/png/webp',
    file_size     BIGINT        NOT NULL COMMENT '文件字节数',
    width         INT           NULL COMMENT '图片宽度，未知为 NULL',
    height        INT           NULL COMMENT '图片高度，未知为 NULL',
    review_status VARCHAR(20)   NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/APPROVED/REJECTED',
    review_note   VARCHAR(255)  NULL COMMENT '审核备注',
    is_current    TINYINT       NOT NULL DEFAULT 0 COMMENT '是否当前头像：0 否，1 是',
    created_at    DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at    DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    KEY idx_avatar_history_user (user_id, created_at),
    KEY idx_avatar_history_current (user_id, is_current)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci COMMENT = '用户头像历史';
