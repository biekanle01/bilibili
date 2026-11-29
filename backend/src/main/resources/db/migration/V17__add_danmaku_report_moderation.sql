-- F-18 弹幕举报审核：最小角色体系与举报审核信息
-- 注意：本迁移在 F-17 的 V16 之后执行，禁止调整版本号顺序。

-- 用户角色：默认 USER，由服务端可信数据决定，不接受注册接口传入
ALTER TABLE app_user
    ADD COLUMN role VARCHAR(20) NOT NULL DEFAULT 'USER' COMMENT '角色：USER/ADMIN' AFTER bio;

-- 举报审核信息：保留全部历史举报，仅更新当前记录状态
ALTER TABLE video_danmaku_report
    ADD COLUMN reviewer_user_id BIGINT NULL COMMENT '审核管理员 ID' AFTER status,
    ADD COLUMN reviewed_at      DATETIME NULL COMMENT '审核时间' AFTER reviewer_user_id,
    ADD COLUMN review_note      VARCHAR(500) NULL COMMENT '审核备注' AFTER reviewed_at,
    MODIFY COLUMN status VARCHAR(20) NOT NULL DEFAULT 'PENDING'
        COMMENT '状态：PENDING/APPROVED/REJECTED';

-- 审核列表按状态 + 创建时间排序；补充原因筛选索引
CREATE INDEX idx_danmaku_report_reason ON video_danmaku_report (reason);
