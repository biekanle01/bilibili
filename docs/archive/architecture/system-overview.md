# 系统架构总览

> 依据：当前实际代码（后端 `backend/`、前端 `frontend/`）、V1–V17 迁移、`docker-compose.yml`、构建配置。
> 本文档描述**当前真实架构**；历史设计与演进见 [phases/](./phases/) 各阶段文档，决策依据见 [decisions/](./decisions/)。
> 配套：[数据库设计](./database-design.md)、[API 目录](./api-catalog.md)、[总索引](./README.md)。

## 1. 项目整体架构

前后端分离的单体应用 + 本地对象存储 + 关系数据库，无 Redis/MQ/搜索引擎。

```mermaid
flowchart TB
    subgraph Browser["浏览器 (React SPA :5173)"]
        UI[页面/组件]
        TQ[TanStack Query 缓存]
        AX[axios 统一封装]
        DM[danmu.js 弹幕渲染]
        LS[localStorage<br/>token/进度/弹幕设置]
    end
    subgraph Backend["Spring Boot 单体 :8080"]
        SEC[Security JWT 过滤链]
        CTRL[Controllers]
        SVC[Services]
        PROC[处理 Worker<br/>FFmpeg 子进程]
        SCHED[调度: 处理轮询/上传清理]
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

要点：媒体流量（播放/封面/上传）**直连 MinIO**，后端只负责元数据、鉴权与预签名；弹幕渲染在浏览器内完成，后端只做窗口查询与写入校验。

## 2. 前后端技术栈

| 层 | 技术 | 版本（构建文件） | 用途 |
|---|---|---|---|
| 后端框架 | Spring Boot | 4.2.0（Java 17） | Web/Security/Validation/Scheduling |
| ORM | MyBatis-Plus（spring-boot4-starter + jsqlparser） | pom 属性 | CRUD/分页/逻辑删除 |
| 迁移 | Flyway + flyway-mysql | starter | V1–V17 |
| 数据库 | MySQL | 8.4（docker-compose） | 业务数据 |
| 认证 | jjwt（api/impl/jackson） | pom 属性 | HS256 JWT |
| 对象存储 | MinIO SDK + okhttp 4.12.0 | pom | 媒体读写/预签名 |
| API 文档 | springdoc-openapi-starter-webmvc-ui | pom 属性 | /v3/api-docs |
| 工具 | Lombok、MapStruct、hutool-all | pom | 样板/映射/工具 |
| 代码生成 | mybatis-plus-generator + velocity-engine-core | pom | Entity/Mapper/Service 样板 |
| 前端框架 | React / react-dom | ^19.3.1 | UI |
| 路由 | react-router-dom | ^7.18.7 | SPA 路由 |
| 构建 | Vite | ^8.4.0 | 开发/打包 |
| 语言 | TypeScript | ~7.0.2 | 类型 |
| 服务端状态 | @tanstack/react-query | ^5.108.4 | 缓存/失效 |
| HTTP | axios | ^1.21.1 | 统一请求 |
| API 生成 | orval | ^8.48.0 | OpenAPI→hooks/类型 |
| UI | shadcn/ui（radix-nova）+ Tailwind CSS | ^4.3.5 | 组件/样式 |
| 图标 | lucide-react | ^1.83.0 | 图标 |
| 弹幕 | danmu.js | ^1.2.1 | 弹幕渲染引擎 |
| 测试 | Vitest ^5.1.2 / JUnit5+Mockito | — | 前端纯逻辑/后端单元 |
| Lint | oxlint | ^1.94.0 | 前端 |

## 3. 核心业务模块

| 模块 | 功能编号 | 后端入口 | 前端入口 |
|---|---|---|---|
| 视频浏览/播放 | F-01 | VideoController | HomePage/VideoDetailPage |
| 媒体存储 | F-02 | MinioStorageService | （直连 MinIO） |
| 账号认证 | F-03 | AuthController/UserController + security/ | LoginPage/RegisterPage/AuthContext |
| 评论 | F-04 | CommentController | CommentSection |
| 工程基建 | F-05 | common/config/generator | lib/axios/query-client/orval |
| 个人资料 | F-06 | ProfileController | ProfilePage/AvatarCropDialog |
| 点赞 | F-07 | LikeController | VideoDetailPage |
| 收藏 | F-08 | FavoriteController | FavoritesPage |
| 搜索/分类 | F-09 | VideoController(searchVideos)/VideoCategoryController | SearchPage/HomePage |
| 上传 | F-10 | VideoUploadController | UploadPage |
| 转码处理 | F-11 | processing/ + VideoController(processing-status) | VideoDetailPage 轮询 |
| 自定义播放器 | F-12 | — | VideoPlayer + lib/player-* |
| 弹幕 | F-13 | DanmakuController | DanmakuLayer/Controls/Composer |
| 观看历史 | F-14 | WatchHistoryController | HistoryPage/useWatchHistorySync |
| 主页/关注 | F-15 | UserSpaceController/UserFollowController | SpacePage/UserRelationsPage |
| 投稿管理 | F-16 | SubmissionController / VideoManagementService | MySubmissionsPage |
| 站内通知 | F-17 | NotificationController + event/ | NotificationBell/NotificationsPage |
| 弹幕举报审核 | F-18 | AdminDanmakuReportController | AdminRouteGuard/AdminDanmakuReportsPage/AdminDanmakuReportDetailPage |

## 4. 前端模块关系

```mermaid
flowchart TD
    Router[router/index.tsx] --> Pages
    subgraph Pages["页面"]
        Home[HomePage] --> Detail[VideoDetailPage]
        Search[SearchPage] --> Detail
        Detail --> Player[VideoPlayer]
        Player --> DanmakuLayer
        Detail --> CommentSection
        Detail --> DanmakuComposer
        Space[SpacePage] --> Detail
        Upload[UploadPage] --> Detail
        History[HistoryPage] --> Detail
        Favorites[FavoritesPage] --> Detail
    end
    AuthContext --> Pages
    DanmakuSettingsContext --> DanmakuLayer
    DanmakuSettingsContext --> DanmakuComposer
    Pages --> Gen[api/generated<br/>Orval hooks]
    Gen --> Axios[lib/axios]
    Pages --> Libs[lib/* 纯逻辑]
    Player --> Progress[player-progress localStorage]
    Detail --> Sync[useWatchHistorySync]
```

`VideoDetailPage` 是全站集成枢纽：聚合播放器、弹幕、评论、点赞、收藏、历史上报、UP 主入口。

## 5. 后端模块关系

```mermaid
flowchart TD
    Controllers --> Services
    Services --> Mappers --> DB[(MySQL)]
    Services --> Storage[MinioStorageService] --> MinIO
    Security[JwtAuthenticationFilter] --> Controllers
    Worker[VideoProcessingWorker] --> ProcessingService
    ProcessingService --> Storage
    ProcessingService --> Ffmpeg[FFmpeg/FFprobe]
    ProcessingService --> Mappers
    Cleanup[UploadTaskCleanupScheduler] --> UploadTaskService
    UploadTaskService --> Storage
    UploadTaskService --> Mappers
    Services --> Common[ApiResponse/ErrorCode/<br/>ProfileValidation/SensitiveWordChecker]
```

分层：`controller → service(+impl) → mapper(+XML) → entity`；横切 `common/config/security/storage/processing/scheduler/generator`。DTO（请求）/VO（响应）分离，record 类型。

## 6. 数据库整体结构

12 张业务表，无外键，逻辑删除，关系表 upsert 幂等范式。以 `video` 与 `app_user` 为双核心，互动/弹幕/历史/关注/通知围绕二者展开。完整字段、索引、迁移历史与一致性约束见 **[数据库设计文档](./database-design.md)**。

## 7. 媒体上传、存储与转码架构

```mermaid
flowchart LR
    subgraph Upload["上传 F-10"]
        U1[init 建任务+预签名] --> U2[前端 PUT 直传 MinIO]
        U2 --> U3[complete 行锁+stat 校验<br/>建 video PENDING]
    end
    subgraph Process["处理 F-11"]
        P1[轮询 claim 抢占] --> P2[下载源对象]
        P2 --> P3[ffprobe 校验]
        P3 --> P4[ffmpeg H.264/AAC/faststart]
        P4 --> P5[封面取帧]
        P5 --> P6[上传产物+回写 COMPLETED]
    end
    subgraph Play["播放 F-01/F-12"]
        L1[详情返回 video_url] --> L2[浏览器直连 MinIO Range 拉流]
    end
    U3 --> P1
    P6 --> L1
```

对象键约定：种子 `videos/{id}/cover.jpg|source.mp4`；上传 `uploads/{userId}/{uploadId}/source.*`；头像 `avatars/{userId}/{uuid}.{ext}`。bucket `bilibili-media` 匿名只读，写仅后端凭证。

## 8. 用户身份认证流程

```mermaid
sequenceDiagram
    participant FE as 前端
    participant F as JwtAuthenticationFilter
    participant S as SecurityConfig 授权
    participant C as Controller
    FE->>F: 请求(可选 Bearer)
    alt 有效 token
        F->>F: 解析 HS256→查 app_user→SecurityContext
    end
    F->>S: 进入授权规则
    alt 公开端点
        S->>C: 放行(匿名或已认证)
    else 受保护且已认证
        S->>C: 放行
    else 受保护且匿名
        S-->>FE: 401 {code:40101}
    end
```

无状态 STATELESS、CSRF 关闭；JWT 24h 无 refresh；前端 localStorage 存 token，401 白名单清理登录态。详见[阶段二](./phases/phase-02-account-profile.md)与 [ADR-003](./decisions/ADR-003-stateless-jwt-auth.md)。

F-18 起 JWT 仍只保存 `userId`，但过滤器每次请求从 `app_user.role` 重建权限：一律授予 `ROLE_USER`，`ADMIN` 额外授予 `ROLE_ADMIN`；`/api/admin/**` 要求 `ROLE_ADMIN`。因此角色变更即时生效，不受 24h Token 有效期影响（见 §18）。

## 9. API 通信规范

- 响应 `{code,message,data}`，`code=0` 成功；业务异常经 `GlobalExceptionHandler` 映射 HTTP+码。
- ID 字符串化；分页 `PageResult{list,page,size,total,hasMore}`，size≤50。
- 前端 axios 解包 data、非 0 抛错；Orval 生成类型安全 hooks（`src/api/generated/` 禁手改）。
- 公开/受保护边界由 SecurityConfig 显式 matcher 决定。完整端点见 **[API 目录](./api-catalog.md)**。

## 10. 文件存储与媒体访问流程

- 写：后端持 MinIO 凭证（upload/delete/presignedPutUrl）；前端仅通过预签名 URL 直传视频。
- 读：`publicUrl(objectKey)` 拼 `MINIO_PUBLIC_ENDPOINT`（默认 http://localhost:9000），浏览器直连，支持 Range。
- 启动：`StorageInitializer.ensureReady`（建桶+公开读策略，不可达则启动失败）→ `MediaMigrationRunner`（外链媒体搬迁，幂等）。
- 头像上传：multipart→魔数校验→MinIO→DB（事务外存储，失败尽力删新对象）。

## 11. 弹幕系统架构

REST 30s 窗口分段加载 + danmu.js 浏览器渲染（无 WebSocket）。后端 `VideoDanmakuServiceImpl` 校验/频控/窗口查询；前端 `useDanmakuData`（当前+预取窗口、5min 缓存）→ `danmaku-convert` → `danmaku-renderer`（danmu.js 适配）→ `DanmakuLayer`（VideoPlayer children）。设置 localStorage 持久化。详见[阶段七](./phases/phase-07-danmaku.md)、[ADR-007](./decisions/ADR-007-danmujs-rest-danmaku.md)。

举报审核（F-18）复用 `video_danmaku_report`，新增 `reviewer_user_id/reviewed_at/review_note` 与 `app_user.role`；管理员通过 `/api/admin/danmaku-reports/**` 审核，成立时在同一事务内按既有规范逻辑删除弹幕。详见§18 与[阶段七 §5.3](./phases/phase-07-danmaku.md)。

## 12. 观看历史架构

双轨：登录用户服务端 `video_watch_history`（upsert，12s 节流+flush）；匿名沿用 F-12 本地进度记忆。续播决策 `resolveResumePlan`：登录→服务端优先，失败降级本地，无记录从 0。历史页登录门槛。详见[阶段八](./phases/phase-08-watch-history.md)、[ADR-009](./decisions/ADR-009-watch-history-dual-track.md)。

## 13. 用户关注与个人主页架构

`video.user_id` 归属（发布写入+V14 回填）→ 投稿列表（COMPLETED 过滤）；`user_follow` 单向边（upsert 幂等+CHECK 禁自关注）→ 关注/粉丝列表（双向索引）+ 实时 COUNT。主页公开聚合 `SpaceProfileVO`。详情页/评论区用户入口链接到 `/space/{userId}`。详见[阶段九](./phases/phase-09-space-follow.md)、[ADR-008](./decisions/ADR-008-video-ownership-and-follow.md)。

## 14. 前后端目录结构及职责

```text
bilibili/
├── backend/src/main/java/com/example/backend/
│   ├── controller/   # REST 入口（16 个 Controller）
│   ├── service/impl/ # 业务逻辑（事务边界）
│   ├── mapper/       # MyBatis-Plus 接口
│   ├── entity/       # 表映射（生成）
│   ├── dto/ vo/      # 请求/响应 record
│   ├── common/       # ApiResponse/ErrorCode/异常/校验/敏感词
│   ├── config/       # Security/CORS/MybatisPlus/OpenApi/Scheduling/Properties
│   ├── security/     # JWT 签发/解析/过滤/EntryPoint
│   ├── storage/      # MinIO 抽象/实现/初始化/媒体迁移
│   ├── processing/   # FFmpeg 转码/探测/Worker
│   ├── scheduler/    # 上传清理调度
│   └── generator/    # CodeGenerator
│   └── resources/{application.yaml, db/migration/, mapper/}
├── frontend/src/
│   ├── pages/        # 路由页面
│   ├── components/   # video/profile/ui(shadcn)/layout
│   ├── contexts/     # Auth/DanmakuSettings
│   ├── hooks/        # useWatchHistorySync/useDanmakuData
│   ├── lib/          # 纯逻辑+axios/query-client+测试
│   ├── api/generated/# Orval（禁手改）
│   └── router/
├── docs/             # implemented-features/roadmap/prd/architecture(本套)
├── assets/           # 本地媒体种子
└── docker-compose.yml
```

## 15. 主要第三方依赖及用途

见 §2 技术栈表。关键外部运行时依赖：**MySQL 8.4**、**MinIO**（docker-compose）、**FFmpeg/FFprobe**（宿主机安装，处理必需）。前端关键库：danmu.js（弹幕）、TanStack Query（缓存）、Orval（生成）。

## 16. 当前系统的关键架构约束

1. 已定稿的 Flyway 迁移（V1–V17）不可改；结构变更走 V18+。
2. `frontend/src/api/generated/` 禁手改，只能 Orval 重生成（需后端运行）。
3. 新表/新列必须先迁移再 CodeGenerator，业务代码手写，生成器跳过已存在文件。
4. 全库无外键，一致性靠业务层；逻辑删除全局自动过滤。
5. 公开端点必须 SecurityConfig 显式 matcher；`GET /api/videos/**` 通配公开；`/api/admin/**` 统一要求 `ROLE_ADMIN`。
6. COMPLETED 门槛贯穿播放/搜索/播放量/投稿/弹幕。
7. 媒体直连 MinIO，后端不转发媒体流。
8. 不引入 Redis/MQ/WebSocket/ES（roadmap 约束，当前架构前提）；通知用轮询。
9. 分页 size≤50；ID 字符串化；统一响应契约。
10. shadcn 组件 CLI 安装，禁手写已有组件。

## 17. 当前系统已知技术债务（汇总）

按优先级（详细论证见各阶段文档 §8）：

| 级别 | 债务 | 位置 |
|---|---|---|
| 高（安全） | JWT yaml 默认密钥回退可通过启动校验，违反 PRD/文档 | application.yaml + JwtProperties（[阶段二](./phases/phase-02-account-profile.md)） |
| 高（安全） | token 存 localStorage（XSS 可窃取） | auth-token.ts（PRD 已接受，生产必改） |
| 中 | 弹幕/历史写 401 不在前端清理白名单，登录态不一致 | auth-state.ts |
| 中 | picsum 占位封面在处理关闭/失败时残留外链 | completeUpload |
| 中 | up_name 冗余，改昵称不回写，搜索匹配冗余列 | completeUpload + searchVideos |
| 中 | 播放量无服务端去重（可刷量） | incrementPlayCount（PRD 已接受） |
| 中 | 实时 COUNT + 深分页，大 V/大数据量性能 | UserFollow/VideoLike/Favorite |
| 中 | 管理员授权依赖手工执行 SQL，无审计与可视化授权 | `db/admin/grant-admin.sql`、`app_user.role`（§18） |
| 中 | 通知采用 60s 轮询，未读最多延迟 60s；无删除/分类/免打扰 | NotificationBell/NotificationsPage（§18） |
| 中 | 弹幕举报审核无审计日志、无完整运营后台；普通用户举报无前端入口 | AdminDanmakuReportService、`useDanmakuData` |
| 中 | 单机 FFmpeg/调度，无分布式扩展 | Worker/Scheduler |
| 低 | LIKE 搜索全表扫描；recommend 排序占位 | searchVideos |
| 低 | bio 无编辑入口（投稿管理已由 F-16 补齐） | F-15 遗留 |
| 待核实 | `video_danmaku_report.status` 历史 `ACCEPTED` 值未被 V17 转换，代码无写入点但生产库未知 | V12/V17 |
| 低 | 文档漂移（AGENTS.md/implemented-features 多处滞后） | [阶段四](./phases/phase-04-engineering.md) §7 |
| 低 | 前端单 chunk >500KB；无 CI；无集成/E2E 测试 | roadmap |
| 潜在 | nickname_normalized NFKC 扩长超 VARCHAR(20)；staleTimeout=timeout 边界竞态；多标签页进度覆盖 | 各阶段 §8 |

**架构限制与债务的完整分析以各阶段文档 §8 为准；本表仅为入口汇总。**

## 18. 站内通知与管理员审核架构（F-17 / F-18）

### 18.1 通知

```mermaid
flowchart LR
    A[点赞/评论/关注业务事务] -->|publishAfterCommit| B[NotificationPublisher]
    B -->|afterCommit| C[NotificationService.createNotification]
    C --> D[(user_notification)]
    E[NotificationBell 60s 轮询] --> F[GET unread-count]
    G[NotificationsPage] --> H[GET /api/notifications]
```

- 四类通知：`VIDEO_LIKE`（首次点赞、作者非空且非本人）、`VIDEO_COMMENT`（顶层评论、非自己视频）、`COMMENT_REPLY`（只通知被回复评论作者）、`USER_FOLLOW`（首次关注）。
- 事件在业务事务内发布，`TransactionSynchronization.afterCommit` 提交后才落库；回滚不创建，创建异常只记 `ERROR` 日志，不影响主流程。
- 列表与未读数只用 JWT 当前用户 ID 过滤；`UserNotificationMapper.xml` 以 `LEFT JOIN app_user` 取发送者昵称，已注销时前端兜底"已注销用户"。
- 评论回复复用 `video_comment.parent_comment_id`；列表仍为平铺分页，父评论昵称按主键批量回填。通知只存业务 ID 与视频 ID，不存跳转 URL。

### 18.2 最小 RBAC 与举报审核

- `app_user.role`（`USER`/`ADMIN`）是唯一权限来源，注册固定写 `USER`；首个管理员靠运维执行 `db/admin/grant-admin.sql`，脚本不建号、不含密码、应用不自动执行。
- `JwtAuthenticationFilter` 每次请求读库授予 `ROLE_USER` / 附加 `ROLE_ADMIN`；`SecurityConfig` 用 `hasRole("ADMIN")` 保护 `/api/admin/**`，401 由 `RestAuthenticationEntryPoint`、403 由 `RestAccessDeniedHandler` 输出统一 JSON。
- 审核使用带 `status='PENDING'` 条件的原子 UPDATE：并发只有一个事务成功，另一个受影响行数为 0 返回 `40905`；`APPROVED` 在同一事务内逻辑删除弹幕，`REJECTED` 保留。
- 列表 SQL 一次 `LEFT JOIN` 弹幕/视频/举报人/审核人；`reason` 精确匹配、`keyword` 转义后 LIKE 弹幕内容/视频标题/举报人昵称。
- 前端 `AdminRouteGuard` 只按服务端 `user.role` 隐藏入口和阻止误入，最终权限以后端为准。

**未做**：实时推送（WebSocket/SSE）、通知删除/分类/免打扰、完整运营后台（用户管理、弹幕全局检索、举报统计与审计）、普通用户举报提交 UI。详见[阶段十](./phases/phase-10-notification.md)、[阶段七 §5.3](./phases/phase-07-danmaku.md)。