# F-18 管理员权限与弹幕举报审核架构补充

> 状态说明：本文是 F-18 开发期的独立补充文档，**内容已整合**进 [系统架构总览 §18](./system-overview.md)、[阶段七 §4.4/§4.5/§5.3](./phases/phase-07-danmaku.md)、[数据库设计 §2.2/§2.9](./database-design.md) 与 [API 目录 §12/§15](./api-catalog.md)。原文件保留作历史记录，后续以共享文档为准。

## 管理员鉴权链路

1. 登录 / 注册签发 JWT，JWT 只保存 `userId`。
2. 每次请求 `JwtAuthenticationFilter` 校验签名后从 `app_user` 读取用户。
3. 依据数据库 `role` 授予 `ROLE_USER`，管理员额外授予 `ROLE_ADMIN`。
4. `SecurityConfig` 对 `/api/admin/**` 使用 `hasRole("ADMIN")`。
5. 认证失败由 `RestAuthenticationEntryPoint` 返回 `40101`；权限不足由 `RestAccessDeniedHandler` 返回 `40301`。
6. 业务层审核人 ID 始终取自 `Authentication.getName()`。

角色实时读取数据库，避免长有效期 JWT 中的旧角色造成权限残留。

## 举报数据模型

`video_danmaku_report` 在原表上扩展：

- `status`：`PENDING` → `APPROVED` / `REJECTED`
- `reviewer_user_id`：审核管理员
- `reviewed_at`：审核时间
- `review_note`：审核备注

举报历史不随审核删除；同一条弹幕可存在多条举报，各自独立审核。

## API 与查询

- `GET /api/admin/danmaku-reports`：服务端分页；`status`、`reason`、`keyword` 组合筛选。
- `GET /api/admin/danmaku-reports/{id}`：单条详情。
- `PUT /api/admin/danmaku-reports/{id}/review`：审核。

列表 SQL 一次 `LEFT JOIN` 弹幕、视频、举报人、审核人，避免 N+1；关键词对弹幕内容、视频标题、举报人昵称做转义后的模糊匹配。

## 并发与一致性

审核采用：

```sql
UPDATE video_danmaku_report
SET status = ?, reviewer_user_id = ?, reviewed_at = ?, review_note = ?
WHERE id = ? AND status = 'PENDING'
```

两个管理员同时审核时，只有一个事务能更新成功；另一个受影响行数为 0，返回 `40905`。举报状态更新与弹幕逻辑删除在同一事务中完成。

## 首管理员初始化

- 注册接口固定写入 `USER`，不接受角色参数。
- 管理员提升使用非 Flyway 脚本 `backend/src/main/resources/db/admin/grant-admin.sql`，由运维手动执行。
- 不提供默认管理员密码，不在公开接口暴露管理员创建能力。
