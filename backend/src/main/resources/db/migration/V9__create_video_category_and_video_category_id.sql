-- 视频分类表与视频分类关联字段
CREATE TABLE video_category
(
    id         BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    name       VARCHAR(50) NOT NULL COMMENT '分类名称',
    sort_order INT         NOT NULL DEFAULT 0 COMMENT '排序权重，越小越靠前',
    created_at DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    is_deleted TINYINT     NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常，1 删除',
    PRIMARY KEY (id),
    UNIQUE KEY uk_category_name (name),
    KEY idx_category_sort (is_deleted, sort_order, id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci COMMENT = '视频分类表';

INSERT INTO video_category (name, sort_order)
VALUES ('动画', 1),
       ('影视', 2),
       ('汽车', 3),
       ('生活', 4),
       ('科技', 5);

-- 视频与分类为多对一关系，使用 video.category_id 关联
ALTER TABLE video
    ADD COLUMN category_id BIGINT NULL COMMENT '分类 ID' AFTER up_name;

CREATE INDEX idx_video_category_list ON video (category_id, is_deleted, created_at DESC, id DESC);
CREATE INDEX idx_video_play_sort ON video (is_deleted, play_count DESC, id DESC);

-- 为现有视频补充初始分类
UPDATE video SET category_id = 1 WHERE id IN (1, 2, 3);
UPDATE video SET category_id = 2 WHERE id = 4;
UPDATE video SET category_id = 3 WHERE id IN (5, 6);
UPDATE video SET category_id = 4 WHERE id = 7;
UPDATE video SET category_id = 5 WHERE id IN (8, 9, 10, 11, 12);
