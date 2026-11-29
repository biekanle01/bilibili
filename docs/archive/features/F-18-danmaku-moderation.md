# F-18 弹幕举报审核实现说明

> 状态说明：本文件是 F-18 开发期实现说明，内容已整合进 [implemented-features.md](../../implemented-features.md) §24、[阶段七 §4.4/§4.5/§5.3](../architecture/phases/phase-07-danmaku.md) 与 [API 目录 §15](../architecture/api-catalog.md)。原文件保留作历史记录，后续以共享文档为准。

## 1. 范围

在已有弹幕举报（F-13）基础上补充管理员审核能力，不重复实现弹幕发送、展示与举报提交。

- 管理员分页查询举报列表
- 管理员查看举报详情
- 管理员审核举报（成立 / 驳回）
- 举报成立后按既有弹幕删除规范逻辑删除弹幕
- 普通用户与未登录用户无法访问管理接口
- 前端管理入口、举报列表页与审核详情页

## 2. 数据库迁移

迁移文件：`backend/src/main/resources/db/migration/V17__add_danmaku_report_moderation.sql`

> V16 预留给 F-17，本功能只使用 V17。集成时须保证 V16 先于 V17 执行。

### 2.1 `app_user`

| 字段 | 类型 | 说明 |
|---|---|---|
| `role` | `VARCHAR(20) NOT NULL DEFAULT 'USER'` | 角色：`USER` / `ADMIN` |

### 2.2 `video_danmaku_report`

| 字段 | 类型 | 说明 |
|---|---|---|
| `reviewer_user_id` | `BIGINT NULL` | 审核管理员 ID |
| `reviewed_at` | `DATETIME NULL` | 审核时间 |
| `review_note` | `VARCHAR(500) NULL` | 审核备注 |

`status` 注释调整为 `PENDING/APPROVED/REJECTED`，默认仍为 `PENDING`。

未新建重复的举报表；同一条弹幕可保留多条举报记录，审核只更新当前举报记录，不删除历史举报。

## 3. 管理员角色

### 3.1 实现方式

- 使用用户表 `role` 字段，最小 RBAC：`USER` / `ADMIN`。
- 注册接口不接收角色参数，注册时固定写入 `USER`。
- `JwtAuthenticationFilter` 每次请求都按 JWT 中的 `userId` 从数据库读取用户：
  - 普通用户授予 `ROLE_USER`
  - `role = ADMIN` 额外授予 `ROLE_ADMIN`
- 因此角色变更立即生效，不依赖 JWT 过期时间，旧 Token 无法保留已撤销的管理员权限。
- `SecurityConfig` 对 `/api/admin/**` 强制 `hasRole("ADMIN")`，未登录返回 401，已登录非管理员返回 403。
- 审核人 ID 只从 `Authentication.getName()` 获取，请求体不包含审核人字段。

### 3.2 首个管理员安全初始化

仓库提供非 Flyway 脚本：`backend/src/main/resources/db/admin/grant-admin.sql`。

步骤：

1. 通过正常注册接口创建普通账号；
2. 由具备数据库写权限的运维人员手动执行脚本；
3. 将脚本中的 `@admin_username` 替换为该账号用户名。

脚本不创建账号、不包含默认密码，也不会被应用自动执行。

## 4. 后端接口

| 方法 | 路径 | 权限 | 说明 |
|---|---|---|---|
| GET | `/api/admin/danmaku-reports` | ADMIN | 分页查询；支持 `page`、`size`、`status`、`reason`、`keyword` |
| GET | `/api/admin/danmaku-reports/{id}` | ADMIN | 举报详情；不存在返回 404 |
| PUT | `/api/admin/danmaku-reports/{id}/review` | ADMIN | 审核举报 |

审核请求：

```json
{ "result": "APPROVED", "note": "确认违规" }
```

`result` 仅允许 `APPROVED` / `REJECTED`，`note` 可为空且最长 500 字符。

列表与详情一次联表带出举报人、弹幕、视频与审核人信息，避免 N+1；分页在数据库执行，`size` 上限 50。

## 5. 审核业务流程

1. 校验请求结果枚举与备注长度。
2. 查询举报详情，不存在返回 `40401`。
3. 当前状态不是 `PENDING`，返回 `40905`（已完成审核）。
4. 执行带 `status = 'PENDING'` 条件的原子更新：
   - 更新状态、审核人、审核时间、审核备注；
   - 受影响行数为 0 视为并发已被处理，返回 `40905`。
5. 若结果为 `APPROVED`，复用 `VideoDanmakuMapper.deleteById` 的逻辑删除处理弹幕；弹幕已删除时该操作幂等。
6. 结果与弹幕处理处于同一事务。
7. 返回刷新后的举报详情。

并发控制采用**带状态条件的原子 UPDATE**，不做额外的分布式锁或版本字段。

## 6. 前端

| 路由 | 页面 |
|---|---|
| `/admin/danmaku-reports` | 举报列表、状态筛选、关键词搜索、分页 |
| `/admin/danmaku-reports/:id` | 详情、审核备注、二次确认、审核提交 |

- `AdminRouteGuard` 仅允许 `user.role === 'ADMIN'`；未登录跳转登录页，非管理员显示无权访问。
- Header 用户菜单中的“举报审核”入口仅对管理员展示。
- 列表与详情使用 Orval 生成的 TanStack Query hooks；审核使用 Mutation，成功后刷新列表与详情。
- 弹窗使用 shadcn `AlertDialog`，展示与状态使用 `Table`、`Badge`、`Alert`、`Card`、`Skeleton`、`Textarea`、`Field`。
- 桌面端表格、移动端卡片两种布局。

## 7. 测试

后端（`mvn test`）：

- 管理员角色与普通用户角色解析
- 未登录访问管理接口返回 401
- 普通用户访问管理接口返回 403
- 管理员查询列表 / 详情 / 审核
- 审核人 ID 取自 JWT
- 已审核记录不可重复审核
- 不存在记录返回 404
- 并发审核仅一次成功（条件更新返回 0）
- 通过后弹幕逻辑删除；驳回后不删除
- 注册用户默认角色为 USER

本次文档同步实测（`master`，2026-11-29）：

- 后端全量 `mvn test`：358 用例、0 失败、0 错误，BUILD SUCCESS。其中 `AdminDanmakuReportServiceImplTest` 8、`AdminDanmakuReportControllerTest` 6、`AdminDanmakuReportSecurityTest` 5、`JwtAuthenticationFilterTest` 5。
- 前端全量 `npm run test`：202 用例通过（`admin-report-state.test.ts` 6）。
- `npm run build` 通过（单 chunk 842 kB 仍有 `>500 kB` 提示）；`npm run lint` 0 error / 12 warning。
- 未执行：管理员页面、403 页面、审核弹窗的浏览器点击验收。

前端：

- `admin-report-state` 纯逻辑测试（角色识别、分页/状态解析、查询参数、审核请求）
- `npm run test`
- `npm run lint`
- `npm run build`

## 8. 已知问题与未完成事项

- 未实现完整运营后台（用户管理、弹幕全局检索等）。
- **普通用户举报提交仍无前端入口**：举报接口 `POST /api/danmaku/{id}/report` 与 `useDanmakuData.reportDanmaku` 已存在，但没有任何组件调用；管理员审核页只能处理通过接口或其他客户端产生的举报。
- 举报原因由用户自由填写，暂未提供固定原因字典与原因下拉筛选（后端支持 `reason` 精确筛选，前端未暴露该筛选）。
- 列表关键词为 `LIKE` 模糊搜索，大数据量时需评估索引或全文检索。
- 管理员账号的日常授予/撤销目前需运维执行 SQL，未提供可视化后台，也无授权审计日志。
- 举报审核无操作审计、无统计看板；同一弹幕的多条举报需逐条处理。

## 9. `docs/implemented-features.md` 建议追加内容（已整合，保留作历史记录）

> 下列建议已在 [implemented-features.md](../../implemented-features.md) §1.1 与 §24 落地，此处仅保留原始合并建议，避免并行分支丢失信息。

功能总览表新增一行：

```markdown
| F-18 | 弹幕举报审核 | 已完成 | 管理员角色、举报分页/详情/审核、举报成立删除弹幕、驳回保留弹幕、条件更新防并发、管理入口与审核页 |
```

章节建议追加：

```markdown
## F-18 弹幕举报审核

- 用户表新增 `role`（USER/ADMIN），注册默认 USER；角色每次请求从数据库读取。
- 管理员接口：`GET /api/admin/danmaku-reports`、`GET /api/admin/danmaku-reports/{id}`、`PUT /api/admin/danmaku-reports/{id}/review`。
- 举报状态：PENDING/APPROVED/REJECTED；审核记录审核人、审核时间与备注。
- 举报成立按既有逻辑删除规范删除弹幕；驳回保留弹幕。
- 带状态条件的原子更新保证并发下仅审核一次；未登录 401、非管理员 403、不存在 404、重复审核 40905。
- 前端入口 `/admin/danmaku-reports`，仅管理员可见，含列表筛选、分页、详情与二次确认审核。
- 首个管理员通过非 Flyway 脚本 `backend/src/main/resources/db/admin/grant-admin.sql` 手动提升。
```
