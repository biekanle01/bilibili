-- 视频弹幕与举报记录：按视频时间窗口查询，逻辑删除
CREATE TABLE video_danmaku
(
    id             BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    video_id       BIGINT       NOT NULL COMMENT '视频 ID',
    user_id        BIGINT       NOT NULL COMMENT '发送用户 ID',
    content        VARCHAR(100) NOT NULL COMMENT '弹幕内容（纯文本）',
    time_offset_ms BIGINT       NOT NULL COMMENT '相对视频时间位置（毫秒）',
    type           VARCHAR(20)  NOT NULL DEFAULT 'SCROLL' COMMENT '类型：SCROLL/TOP/BOTTOM',
    color          VARCHAR(7)   NOT NULL DEFAULT '#FFFFFF' COMMENT '颜色 #RRGGBB',
    font_size      VARCHAR(10)  NOT NULL DEFAULT 'MEDIUM' COMMENT '字号：SMALL/MEDIUM/LARGE',
    status         VARCHAR(20)  NOT NULL DEFAULT 'NORMAL' COMMENT '状态：NORMAL/REJECTED',
    created_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    is_deleted     TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常，1 删除',
    PRIMARY KEY (id),
    KEY idx_danmaku_video_time (video_id, status, is_deleted, time_offset_ms, id),
    KEY idx_danmaku_user_created (user_id, created_at)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci COMMENT = '视频弹幕表';

CREATE TABLE video_danmaku_report
(
    id               BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    danmaku_id       BIGINT       NOT NULL COMMENT '被举报弹幕 ID',
    reporter_user_id BIGINT       NOT NULL COMMENT '举报用户 ID',
    reason           VARCHAR(100) NOT NULL COMMENT '举报原因',
    description      VARCHAR(500) NULL COMMENT '补充说明',
    status           VARCHAR(20)  NOT NULL DEFAULT 'PENDING' COMMENT '状态：PENDING/ACCEPTED/REJECTED',
    created_at       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_danmaku_report_user (danmaku_id, reporter_user_id),
    KEY idx_danmaku_report_status (status, created_at, id),
    KEY idx_danmaku_report_danmaku (danmaku_id, status)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci COMMENT = '视频弹幕举报表';
