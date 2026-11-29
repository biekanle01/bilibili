-- F-16：我的投稿管理列表按用户 + 创建时间倒序查询
CREATE INDEX idx_video_user_manage
    ON video (user_id, is_deleted, created_at DESC, id DESC);
