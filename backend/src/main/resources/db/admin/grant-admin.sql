-- F-18 首个管理员安全初始化脚本（非 Flyway 迁移，不会自动执行）
-- 使用方式：
--   1. 先通过公开注册接口创建普通账号；
--   2. 由具备数据库写权限的运维人员连接目标数据库；
--   3. 修改下方 @admin_username 为已存在的用户名后手动执行。
-- 本脚本不创建账号、不设置密码，也不暴露任何管理员注册接口。

SET @admin_username = 'replace-with-existing-username';

UPDATE app_user
SET role = 'ADMIN'
WHERE username_normalized = LOWER(TRIM(@admin_username))
  AND is_deleted = 0;
