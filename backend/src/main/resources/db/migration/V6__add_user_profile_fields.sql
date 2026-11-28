-- 用户资料：昵称唯一化索引与乐观锁版本
ALTER TABLE app_user
    ADD COLUMN nickname_normalized VARCHAR(20) NULL AFTER nickname,
    ADD COLUMN version INT NOT NULL DEFAULT 0 AFTER is_deleted;

UPDATE app_user
SET nickname_normalized = LOWER(TRIM(nickname));

-- 历史重名兜底：保留 id 最小者，其余改为 u{id}
-- 借助临时表避免 MySQL 1093（不能在子查询中更新目标表）
CREATE TEMPORARY TABLE tmp_duplicate_nickname
(
    id BIGINT NOT NULL PRIMARY KEY
);

INSERT INTO tmp_duplicate_nickname (id)
SELECT id
FROM (SELECT id,
             ROW_NUMBER() OVER (PARTITION BY nickname_normalized ORDER BY id) AS rn
      FROM app_user) ranked
WHERE ranked.rn > 1;

UPDATE app_user u
    JOIN tmp_duplicate_nickname d ON u.id = d.id
SET u.nickname            = CONCAT('u', u.id),
    u.nickname_normalized = LOWER(CONCAT('u', u.id));

DROP TEMPORARY TABLE tmp_duplicate_nickname;

ALTER TABLE app_user
    MODIFY COLUMN nickname_normalized VARCHAR(20) NOT NULL;

ALTER TABLE app_user
    ADD UNIQUE KEY uk_user_nickname_normalized (nickname_normalized);
