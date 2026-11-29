# 内容治理模块

## 1. 模块职责

本模块负责最小化的内容治理能力：

- `app_user.role` 最小角色体系（`USER` / `ADMIN`）。
- `/api/admin/**` 管理员鉴权边界。
- 管理员弹幕举报分页、筛选、详情与审核。
- 审核成立时逻辑删除弹幕，驳回时保留。
- 审核并发控制与审核信息记录。
- 管理员用户管理：全站用户分页/搜索/筛选、用户详情、封禁与解封、操作记录（F-28）。

不包含：完整运营后台、视频审核、弹幕全局检索、举报统计、审计日志、可视化角色授权、管理员角色体系管理。

## 2. 技术选型

| 技术 | 用途 |
|---|---|
| Spring Security `hasRole("ADMIN")` | 管理员接口保护 |
| JWT 过滤器 + 数据库角色 | 每次请求重建 `ROLE_USER` / `ROLE_ADMIN` |
| MyBatis-Plus + 条件 UPDATE | 举报审核与并发控制 |
| React 路由守卫 | 前端入口隐藏与误入拦截 |
| TanStack Query | 举报列表、详情与审核后刷新 |

## 3. 实现机制

### 3.1 角色来源

- `app_user.role` 默认 `USER`，取值 `USER` / `ADMIN`。
- 注册接口固定写入 `USER`，不接受客户端传入角色。
- JWT 只保存 `userId`，不保存角色。
- `JwtAuthenticationFilter` 每次请求根据 `userId` 从数据库读取用户：
  - 所有有效用户授予 `ROLE_USER`。
  - `role = ADMIN` 额外授予 `ROLE_ADMIN`。
- 因此角色变更即时生效，旧 Token 不会保留已撤销的管理员权限。

### 3.2 鉴权边界

- `SecurityConfig`：`/api/admin/**` 要求 `ROLE_ADMIN`。
- 未登录：401 / `40101`，由 `RestAuthenticationEntryPoint` 输出。
- 已登录非管理员：403 / `40301`，由 `RestAccessDeniedHandler` 输出。
- 管理员接口与公开接口无交集；新增管理端点放在 `/api/admin/**` 下即可自动受保护。

### 3.3 举报审核流程

1. 校验请求 `result` 为 `APPROVED` / `REJECTED`，`note` ≤ 500 字符。
2. 查询举报详情，不存在 404 / `40401`。
3. 状态非 `PENDING` 直接 409 / `40905`。
4. 执行条件更新：

   ```sql
   UPDATE video_danmaku_report
   SET status = ?, reviewer_user_id = ?, reviewed_at = ?, review_note = ?
   WHERE id = ? AND status = 'PENDING'
   ```

5. 受影响行数为 0 视为并发已处理，返回 409 / `40905`。
6. `APPROVED` 时在同一事务内逻辑删除对应弹幕；弹幕已删除时操作幂等。
7. `REJECTED` 保留弹幕。
8. 返回刷新后的举报详情。

审核人 ID 只取自 `Authentication.getName()`，请求体不包含审核人字段。

### 3.4 查询

- 列表一次 `LEFT JOIN` 弹幕、视频、举报人与审核人，避免 N+1。
- `reason` 精确匹配，`keyword` 转义后 LIKE 弹幕内容、视频标题、举报人昵称。
- 按 `created_at DESC, id DESC` 分页，`size` 上限 50。
- 举报记录保留历史，不物理删除；同一条弹幕可有多条举报分别审核。

### 3.5 前端

- 路由 `/admin/danmaku-reports`、`/admin/danmaku-reports/:id` 由 `AdminRouteGuard` 保护：
  - 未登录跳登录。
  - 非 `ADMIN` 展示“无权访问”。
- Header“举报审核”入口仅管理员可见。
- 列表支持状态筛选、关键词搜索、URL 状态同步、分页、加载/空态/错误重试；桌面表格 + 移动卡片。
- 详情展示举报人、弹幕、视频、原因与审核信息；`PENDING` 时可填写备注并提交“举报成立/驳回”，使用 `AlertDialog` 二次确认。
- 前端守卫只用于入口隐藏和误入拦截，最终权限以后端为准。

### 3.6 用户管理（F-28）

- 路由 `/admin/users`、`/admin/users/:id` 复用 `AdminRouteGuard`，未新建 Layout/登录系统。
- 列表服务端分页，支持 UID 精确搜索、昵称模糊搜索（与昵称写入口径一致：NFKC + 空白折叠 + 小写）、状态筛选与注册时间排序。
- 详情展示现有资料与统计（投稿/评论/粉丝/关注）以及最近 10 条投稿，不查询 `password_hash`。
- 封禁/解封使用 `AlertDialog` 二次确认；封禁原因必填（≤500），解封原因可选；操作管理员取自 `Authentication`。
- 管理员账号受保护，不允许封禁（403）；重复封禁/解封 409。
- 封禁状态每次请求从数据库读取，`JwtAuthenticationFilter` 对 `BANNED` 用户清空认证上下文，旧 JWT 立即失效；登录接口也会拒绝封禁账号。
- 封禁/解封与 `user_admin_operation` 写入在同一事务内，不删除用户任何内容数据。
- 当前仅支持永久封禁，未实现封禁期限与到期自动解封。

## 4. 前后端职责

| 职责 | 前端 | 后端 |
|---|---|---|
| 角色展示 | 根据 `user.role` 显示管理入口 | 每次请求从数据库重建权限 |
| 路由保护 | `AdminRouteGuard` 拦截未登录/非管理员 | `SecurityConfig` 强制 `ROLE_ADMIN` |
| 举报列表/详情 | 筛选、搜索、分页、详情展示 | JOIN 查询、分页、详情 |
| 审核 | 二次确认、提交结果与备注 | 校验、条件更新、同事务删除弹幕 |
| 审计信息 | 展示审核人/时间/备注 | 写入 `reviewer_user_id`/`reviewed_at`/`review_note` |

## 5. 数据流

```mermaid
sequenceDiagram
    participant FE as 管理员前端
    participant SEC as SecurityConfig
    participant C as AdminDanmakuReportController
    participant S as AdminDanmakuReportServiceImpl
    participant DB as MySQL

    FE->>SEC: GET /api/admin/danmaku-reports
    SEC->>SEC: 校验 ROLE_ADMIN
    SEC->>C: 放行
    C->>S: pageReports
    S->>DB: JOIN 查询举报/弹幕/视频/用户
    S-->>FE: PageResult<AdminDanmakuReportVO>

    FE->>C: PUT /review {result, note}
    C->>S: review
    S->>DB: UPDATE ... WHERE status='PENDING'
    alt APPROVED
        S->>DB: 逻辑删除弹幕
    end
    S-->>FE: 刷新后的举报详情
```

## 6. 数据结构

主要表：

- `app_user.role`：`VARCHAR(20) NOT NULL DEFAULT 'USER'`，`USER` / `ADMIN`。
- `video_danmaku_report`：举报与审核信息。
  - `status`：`PENDING` / `APPROVED` / `REJECTED`
  - `reviewer_user_id`、`reviewed_at`、`review_note`
  - UNIQUE `(danmaku_id, reporter_user_id)`
  - INDEX `(status, created_at, id)`、`(danmaku_id, status)`、`(reason)`
- `video_danmaku`：审核成立时按既有逻辑删除规范置 `is_deleted = 1`。
- `app_user.status`：`ACTIVE` / `BANNED`（`V21`），附 `ban_reason`、`banned_at`、`banned_by`。
- `user_admin_operation`：`admin_user_id`、`target_user_id`、`operation_type`（`BAN`/`UNBAN`）、`reason`、`created_at`，只追加不删除。

完整定义见 [database.md](../database.md)。

## 7. API 接口

| 方法 | 路径 | 鉴权 | 说明 |
|---|---|---|---|
| GET | `/api/admin/danmaku-reports` | ROLE_ADMIN | 举报分页与筛选 |
| GET | `/api/admin/danmaku-reports/{id}` | ROLE_ADMIN | 举报详情 |
| PUT | `/api/admin/danmaku-reports/{id}/review` | ROLE_ADMIN | 审核 |
| GET | `/api/admin/users` | ROLE_ADMIN | 用户分页、搜索、状态筛选与排序 |
| GET | `/api/admin/users/{id}` | ROLE_ADMIN | 用户详情与最近投稿 |
| POST | `/api/admin/users/{id}/ban` | ROLE_ADMIN | 封禁用户 |
| POST | `/api/admin/users/{id}/unban` | ROLE_ADMIN | 解封用户 |
| GET | `/api/admin/users/{id}/operations` | ROLE_ADMIN | 用户操作记录分页 |

完整参数、VO 字段与错误码见 [api.md](../api.md) §3.12、§3.13。

## 8. 代码入口

| 层 | 文件 |
|---|---|
| Controller | `backend/src/main/java/com/example/backend/controller/AdminDanmakuReportController.java`、`controller/AdminUserController.java` |
| Service | `service/AdminDanmakuReportService.java`、`service/impl/AdminDanmakuReportServiceImpl.java`、`service/AdminUserService.java`、`service/impl/AdminUserServiceImpl.java` |
| 安全 | `config/SecurityConfig.java`、`security/JwtAuthenticationFilter.java`、`security/RestAccessDeniedHandler.java`、`security/RestAuthenticationEntryPoint.java` |
| 角色/状态 | `common/UserRole.java`、`common/UserStatus.java`、`common/AdminUserOperationType.java`、`common/DanmakuReportStatus.java`、`common/ErrorCode.java` |
| 数据 | `entity/VideoDanmakuReport.java`、`mapper/VideoDanmakuReportMapper.java`、`entity/UserAdminOperation.java`、`mapper/AdminUserMapper.java`、`mapper/UserAdminOperationMapper.java` 及对应 XML |
| DTO/VO | `dto/DanmakuReportQuery.java`、`dto/AdminDanmakuReportRow.java`、`dto/ReviewDanmakuReportRequest.java`、`vo/AdminDanmakuReportVO.java`、`dto/AdminUserQuery.java`、`dto/BanUserRequest.java`、`dto/UnbanUserRequest.java`、`vo/AdminUser*.java` |
| 迁移/脚本 | `backend/src/main/resources/db/migration/V17__add_danmaku_report_moderation.sql`、`V21__add_user_ban_and_admin_operation.sql`、`backend/src/main/resources/db/admin/grant-admin.sql` |
| 前端守卫 | `frontend/src/components/admin/AdminRouteGuard.tsx` |
| 前端页面 | `frontend/src/pages/admin/AdminDanmakuReportsPage.tsx`、`AdminDanmakuReportDetailPage.tsx`、`AdminUsersPage.tsx`、`AdminUserDetailPage.tsx` |
| 前端逻辑 | `frontend/src/lib/admin-report-state.ts`、`frontend/src/lib/admin-user-state.ts`、`frontend/src/api/admin-users.ts` |
| 入口 | `frontend/src/layouts/RootLayout.tsx`、`frontend/src/router/index.tsx` |

## 9. 模块依赖

- 依赖账号模块：用户身份、`app_user.role`、JWT 过滤器。
- 依赖弹幕模块：举报对象 `video_danmaku_report` 与弹幕逻辑删除。
- 不依赖通知模块；审核结果当前不发送通知。
- 修改角色模型会影响所有 `/api/admin/**` 接口与前端管理入口。

## 10. 当前限制

- 只有 `USER` / `ADMIN` 单值角色，无独立角色表、权限表、审计表。
- 首个管理员需要运维手动执行 `grant-admin.sql`，应用不自动执行，脚本不建号、不含密码。
- 无可视化授权/撤销、无角色变更审计。
- 无完整运营后台：视频审核、弹幕全局检索、举报统计、全站审计日志；用户管理已由 F-28 提供。
- 用户管理当前仅支持永久封禁，无封禁期限、到期自动解封与封禁通知。
- 用户管理操作记录表独立于全站审计系统，后续可迁移或扩展为统一审计。
- 普通用户举报入口已由 F-19 补齐（弹幕列表举报按钮与举报 Dialog）；举报人身份由 JWT 确定。
- 后端 `reason` 仍为自由文本；前端 F-19 提供六类固定选项，未做后端枚举约束，`reason` 筛选为精确匹配。
- `V17` 只修改 `status` 注释，未转换历史 `ACCEPTED` 数据；是否存在待核实。
- 大数据量下关键词 LIKE 搜索可能需要索引或全文检索。

## 11. 改造注意事项

- 扩展为多角色/权限体系需新增关联表，不能直接改变 `app_user.role` 语义；同步调整 `JwtAuthenticationFilter`、`SecurityConfig`、前端 `AdminRouteGuard`。
- 修改审核状态枚举需同步 `DanmakuReportStatus`、数据库注释/数据迁移、前端展示与测试。
- `APPROVED` 的删除逻辑与弹幕模块共享逻辑删除规范，修改时需同时检查 `VideoDanmakuMapper` 与弹幕查询。
- 增加审核通知需要接入通知模块的事件发布。
- 不要修改已应用的 `V17`/`V21` 迁移；新增审核字段或角色扩展走 `V22+`。
- 封禁状态与角色共用 `/api/admin/**` 鉴权边界；扩展为封禁期限时需同时调整 `JwtAuthenticationFilter`、`AdminUserMapper` 的条件更新与前端状态展示。
