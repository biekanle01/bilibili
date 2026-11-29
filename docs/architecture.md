# 视频弹幕网站系统架构

本文档描述系统的整体架构、模块划分、模块依赖和全局技术约束。**各模块的详细实现不在本文展开**，请查阅 `docs/modules/` 下对应文档。

## 1. 系统整体架构

前后端分离的单体应用，无 Redis、消息队列、搜索引擎与 WebSocket：

```mermaid
flowchart TB
    subgraph Browser["浏览器（React SPA :5173）"]
        UI[页面与组件]
        TQ[TanStack Query]
        AX[axios 统一封装]
        DM[danmu.js 弹幕渲染]
        LS[localStorage<br/>Token / 播放进度 / 弹幕设置]
    end

    subgraph Backend["Spring Boot 单体 :8080"]
        SEC[JWT 安全过滤链]
        CTRL[Controllers]
        SVC[Services]
        PROC[视频处理 Worker<br/>FFmpeg 子进程]
        SCHED[调度器<br/>处理轮询 / 上传清理]
        MAP[MyBatis-Plus Mappers]
        STOR[MinioStorageService]
    end

    MySQL[(MySQL 8.4<br/>bilibili)]
    MinIO[(MinIO<br/>bilibili-media 公开读)]

    UI --> TQ --> AX -->|/api 代理| SEC --> CTRL --> SVC --> MAP --> MySQL
    SVC --> STOR --> MinIO
    SCHED --> PROC --> STOR
    AX -->|预签名 PUT 直传| MinIO
    UI -->|媒体 GET 直连| MinIO
    DM -.读取 video 时钟.-> UI
```

关键点：

- 媒体流量（播放、封面、上传）直连 MinIO，后端只负责元数据、鉴权与预签名，不转发媒体流。
- 弹幕在浏览器内用 danmu.js 渲染，后端只提供时间窗口查询、写入校验与举报审核。
- 通知采用前端轮询，没有实时推送。
- 数据库是唯一持久化业务状态；MinIO 保存对象文件。

## 2. 前后端职责

| 职责 | 前端 | 后端 |
|---|---|---|
| 页面与交互 | React 页面、组件、路由、表单校验 | — |
| 鉴权 | 内存保存 Access Token、401 单次刷新并重试、会话/密码/头像管理页面 | 双 Token 签发与轮换、会话与黑名单、按 `app_user.role` 授权 |
| 业务规则 | 展示、乐观更新、少量前端预校验 | 参数校验、权限、所有权、敏感词、频率限制、事务 |
| 数据访问 | 只通过 `/api` 与预签名 URL 访问 | MyBatis-Plus + MySQL |
| 媒体 | 预签名 PUT 直传 MinIO；播放直连 MinIO | 生成预签名、维护对象 Key、删除对象 |
| 视频处理 | 轮询处理状态 | FFmpeg 子进程转码、状态机回写 |
| 弹幕 | 时间窗加载、渲染、设置持久化 | 弹幕查询、发送校验、逻辑删除、举报 |
| 通知 | 未读数轮询、已读操作 | 事务提交后创建通知、分页查询 |

## 3. 模块划分

| 模块 | 主要职责 | 关键后端代码 | 关键前端代码 | 技术文档 |
|---|---|---|---|---|
| 账号 | 注册、登录、JWT 认证、当前用户、个人资料、头像、角色、个人主页 | `controller/AuthController.java`、`controller/UserController.java`、`controller/ProfileController.java`、`controller/UserSpaceController.java`、`security/` | `pages/LoginPage.tsx`、`pages/ProfilePage.tsx`、`pages/SpacePage.tsx`、`contexts/AuthContext.tsx`、`lib/auth-*.ts` | [modules/account.md](./modules/account.md) |
| 视频 | 列表、搜索、分类筛选、详情、播放量、自定义播放器 | `controller/VideoController.java`、`controller/VideoCategoryController.java`、`service/impl/VideoServiceImpl.java` | `pages/HomePage.tsx`、`pages/SearchPage.tsx`、`pages/VideoDetailPage.tsx`、`components/video/VideoPlayer.tsx`、`lib/player-*.ts` | [modules/video.md](./modules/video.md) |
| 投稿与媒体 | 预签名上传、MinIO 存储、FFmpeg 转码、投稿编辑/删除、上传任务清理 | `controller/VideoUploadController.java`、`controller/SubmissionController.java`、`storage/`、`processing/`、`scheduler/UploadTaskCleanupScheduler.java` | `pages/UploadPage.tsx`、`pages/MySubmissionsPage.tsx`、`components/submission/`、`lib/upload-validation.ts` | [modules/upload.md](./modules/upload.md) |
| 互动 | 评论与回复、点赞、收藏、关注、我的收藏、关注/粉丝列表 | `controller/CommentController.java`、`controller/LikeController.java`、`controller/FavoriteController.java`、`controller/UserFollowController.java` 及各 `ServiceImpl` | `components/video/CommentSection.tsx`、`VideoLikeButton.tsx`、`VideoFavoriteButton.tsx`、`pages/FavoritesPage.tsx`、`pages/UserRelationsPage.tsx` | [modules/interaction.md](./modules/interaction.md) |
| 弹幕 | 时间窗查询、danmu.js 渲染、发送、设置、本人删除、举报 | `controller/DanmakuController.java`、`service/impl/VideoDanmakuServiceImpl.java`、`config/DanmakuProperties.java` | `components/video/Danmaku*.tsx`、`hooks/useDanmakuData.ts`、`lib/danmaku-*.ts`、`contexts/DanmakuSettingsContext.tsx` | [modules/danmaku.md](./modules/danmaku.md) |
| 观看历史 | 服务端历史、匿名本地进度、续播、删除/清空 | `controller/WatchHistoryController.java`、`service/impl/VideoWatchHistoryServiceImpl.java` | `pages/HistoryPage.tsx`、`hooks/useWatchHistorySync.ts`、`lib/player-progress.ts` | [modules/history.md](./modules/history.md) |
| 通知 | 点赞/评论/回复/关注通知、未读数、已读 | `controller/NotificationController.java`、`event/`、`service/impl/NotificationServiceImpl.java` | `components/layout/NotificationBell.tsx`、`pages/NotificationsPage.tsx`、`lib/notification-state.ts` | [modules/notification.md](./modules/notification.md) |
| 内容治理与管理后台 | `USER/ADMIN/SUPER_ADMIN` 角色、管理首页统计、管理员只读列表、管理员弹幕举报审核、管理员用户管理与封禁、管理员评论管理、管理员视频下架与恢复 | `controller/AdminDashboardController.java`、`controller/AdminAdministratorController.java`、`controller/AdminDanmakuReportController.java`、`controller/AdminUserController.java`、`controller/AdminCommentController.java`、`controller/AdminVideoController.java`、`security/JwtAuthenticationFilter.java`、`config/SecurityConfig.java` | `layouts/AdminLayout.tsx`、`components/admin/`、`pages/admin/`、`lib/admin-*.ts`、`api/admin-dashboard.ts`、`api/admin-users.ts`、`api/admin-comments.ts`、`api/admin-videos.ts` | [modules/moderation.md](./modules/moderation.md) |

## 4. 模块依赖关系

```mermaid
flowchart TD
    Account[账号 / JWT]
    Video[视频浏览与播放]
    Media[投稿与媒体]
    Interaction[互动]
    Danmaku[弹幕]
    History[观看历史]
    Notification[通知]
    Moderation[内容治理]

    Account --> Video
    Account --> Media
    Account --> Interaction
    Account --> Danmaku
    Account --> History
    Account --> Notification
    Account --> Moderation

    Video --> Media
    Video --> Danmaku
    Video --> History

    Interaction --> Notification
    Notification --> Video
    Notification --> Interaction

    Danmaku --> Moderation
    Media --> Video
```

依赖说明：

- **账号是所有写操作的前置条件**：JWT 中的 `userId` 是后端唯一可信用户身份来源。
- **视频是内容核心**：互动、弹幕、历史、投稿都依赖 `video` 存在且 `processing_status = COMPLETED`。
- **投稿与媒体依赖视频**：上传完成后创建 `video`，处理完成后视频才可播放。
- **通知依赖互动**：点赞、评论、关注在事务提交后发布通知事件。
- **内容治理依赖弹幕**：审核对象是 `video_danmaku_report`，成立时逻辑删除弹幕。
- **管理后台依赖账号与现有数据表**：管理首页只读聚合 `app_user`、`video`、`video_comment`、`video_danmaku`，不修改业务数据；管理员列表只读 `app_user.role`。
- 修改视频可见性规则（`COMPLETED`）会影响列表、搜索、详情、收藏、历史、弹幕、投稿等多个模块。
- 修改 JWT 用户身份注入会影响所有需要登录的接口。

## 5. 核心数据流

### 5.1 登录与鉴权

```mermaid
sequenceDiagram
    participant FE as 前端
    participant AUTH as AuthController
    participant SS as SessionTokenService
    participant JWT as JwtService
    participant F as JwtAuthenticationFilter
    participant SEC as SecurityConfig
    participant C as Controller

    FE->>AUTH: POST /api/auth/login
    AUTH->>SS: 创建会话并生成 Refresh Token
    AUTH->>JWT: 签发短期 Access Token（jti/sid/typ）
    JWT-->>FE: {token, user} + Set-Cookie(HttpOnly Refresh)
    FE->>F: 后续请求携带 Bearer Access Token
    F->>F: 校验签名/类型/有效期 → 黑名单 → 会话状态 → 用户角色
    F->>SEC: 写入 ROLE_USER / ROLE_ADMIN
    SEC->>C: 公开端点匿名放行，其余要求已认证
    FE->>AUTH: Access 过期后 POST /api/auth/refresh（Cookie）
    AUTH->>SS: 校验摘要并轮换 Refresh Token（重放则撤销会话）
    AUTH-->>FE: 新 Access Token + 新 Refresh Cookie
```

### 5.2 上传、转码、播放

```mermaid
flowchart LR
    A[init 创建上传任务] --> B[前端 PUT 预签名 URL 直传 MinIO]
    B --> C[complete 校验对象并创建 video PENDING]
    C --> D[处理 Worker 轮询领取任务]
    D --> E[FFprobe 探测 + FFmpeg 转码 + 封面]
    E --> F[回写 COMPLETED / FAILED]
    F --> G[浏览器直连 MinIO 播放]
```

### 5.3 弹幕

```mermaid
flowchart LR
    A[VideoPlayer 播放时钟] --> B[useDanmakuData 按 30s 窗口查询]
    B --> C[GET /api/videos/{id}/danmaku]
    C --> D[danmaku-convert 转换为 danmu.js 数据]
    D --> E[danmaku-renderer / DanmakuLayer 渲染]
    F[DanmakuComposer 发送] --> G[POST /api/videos/{id}/danmaku 校验与落库]
```

### 5.4 通知

```mermaid
flowchart LR
    A[点赞/评论/关注业务事务] -->|publishAfterCommit| B[NotificationPublisher]
    B -->|afterCommit| C[NotificationService]
    C --> D[(user_notification)]
    E[NotificationBell 60s 轮询未读数] --> F[GET /api/notifications/unread-count]
    G[NotificationsPage] --> H[GET /api/notifications]
```

## 6. 全局技术约束

1. **双 Token 认证**：Access Token 为短期 HS256 JWT（`jti/sid/typ=access`），仅存前端内存；Refresh Token 为不透明随机串，仅存服务端 SHA-256 摘要，通过 HttpOnly + SameSite Cookie 下发。服务端保存 `user_session`，登出按 `jti` 写入 `token_blacklist`，撤销会话后其 Access Token 立即被过滤器拒绝。
2. **角色即时生效**：JWT 只保存 `userId`，每次请求从 `app_user.role` 重新授权；角色变更无需重新登录。
3. **公开端点必须显式放行**：`SecurityConfig` 中新增公开接口需增加 matcher；`GET /api/videos/**` 为通配公开，写方法仍需 JWT。
4. **视频可见性门槛**：只有 `processing_status = COMPLETED` 且未逻辑删除的视频可出现在列表、搜索、详情、收藏、历史、弹幕与投稿列表。
5. **媒体直连 MinIO**：后端不代理媒体流；上传使用预签名 PUT；公开 URL 由 `MINIO_PUBLIC_BASE_URL` + 桶 + 对象键拼接。
6. **数据库无外键**：一致性由业务层校验与查询 `JOIN` 保证；所有业务表使用 `is_deleted` 逻辑删除。
7. **迁移不可修改**：已应用的 Flyway 迁移（`V1`–`V17`）禁止修改，只能新增 `V18+`。
8. **生成代码不可手改**：`frontend/src/api/generated/` 只能由 Orval 重新生成；后端 Entity/Mapper/Service 样板由生成器产出，业务代码手写。
9. **统一响应契约**：`{code,message,data}`，`code = 0` 成功；ID 统一字符串化；分页 `PageResult{list,page,size,total,hasMore}`，`size ≤ 50`。
10. **不引入重型基础设施**：当前架构不包含 WebSocket、Redis、消息队列、搜索引擎；通知轮询、弹幕 REST 分段加载是既定方案。
11. **前端 UI 使用 shadcn**：组件通过 CLI 安装，禁止手写已有组件；使用语义化 Tailwind token。
12. **代码分层固定**：`controller → service(+impl) → mapper → entity`，DTO/VO 分离，横切能力放在 `common/config/security/storage/processing/scheduler`。

## 7. 模块文档索引

| 模块 | 文档 |
|---|---|
| 账号 | [modules/account.md](./modules/account.md) |
| 视频 | [modules/video.md](./modules/video.md) |
| 投稿与媒体 | [modules/upload.md](./modules/upload.md) |
| 互动 | [modules/interaction.md](./modules/interaction.md) |
| 弹幕 | [modules/danmaku.md](./modules/danmaku.md) |
| 观看历史 | [modules/history.md](./modules/history.md) |
| 通知 | [modules/notification.md](./modules/notification.md) |
| 内容治理 | [modules/moderation.md](./modules/moderation.md) |

数据库与 API 的全局信息分别见 [database.md](./database.md) 与 [api.md](./api.md)。
