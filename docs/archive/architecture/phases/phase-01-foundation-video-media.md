# 阶段一：项目基础与视频浏览播放、媒体存储（F-01、F-02）

> 信息源标注约定：【原始设计】= 可从 Git 历史中的 PRD/验收文档确认；【实际实现】= 以当前代码为准；【事后分析】= 本文档基于代码结构的推断，非历史决策记录。
> 本阶段原始设计资料完整，是全部阶段中资料最齐全的一个。

## 1. 阶段基本信息

| 项目 | 内容 |
|---|---|
| 阶段编号 | 阶段一 |
| 阶段名称 | 项目基础与视频浏览播放、媒体存储 |
| 涉及功能 | F-01（MVP 视频浏览与播放）、F-02（MinIO 媒体存储接入）；同时落地 F-05 的初始工程基建（见[阶段四](./phase-04-engineering.md)） |
| 开发时间 | 2026-11-28（PRD v1.0 与 MinIO PRD v1.0 均落款当日；初始提交 22:50） |
| 当前状态 | 已实现（后续阶段在其上持续叠加，核心链路未变） |
| 关联 Git Commit | `afd40cd`（11-28 22:50，feat: 完成 B 站 MVP 视频浏览播放与 MinIO 媒体存储接入，85 文件 +12929 行，含 F-01/F-02/工程基建）；`3ff79cb`（11-28 22:55，docs: 将 PRD、验收文档与 HTTP 验收入口纳入版本管理） |
| 关联数据库迁移 | `V1__create_video_table.sql`、`V2__insert_video_data.sql`、`V3__migrate_media_to_minio.sql` |
| 关联技术文档 | 原始 PRD：`git show f7db646^:docs/prd-mvp-video-browse-play.md`（v1.0）；MinIO PRD：`git show f7db646^:docs/prd-minio-media-storage.md`（v1.0）；验收文档：`git show f7db646^:docs/acceptance-mvp-video-browse-play.md`；现行记录：[implemented-features.md](../../../implemented-features.md) §3、§7 |

> 原始 PRD 已在 `f7db646`（11-29 01:05，"docs: 添加已实现功能清单文档"）中从工作区删除，但完整保留在 Git 历史中，用上述 `git show` 命令可随时取回。

## 2. 阶段目标与业务背景

- 解决的业务问题：从零建立"能看视频"的最小闭环——列表 → 详情 → 播放 → 播放量统计。这是 B 站类产品的内容消费主链路，没有它其余功能无从依附。
- 系统角色：奠定前后端分离骨架、统一响应/异常/分页规范、数据库迁移机制和媒体存储底座。
- 与后续阶段的关系：
  - F-03 账号体系直接复用本阶段的 `ApiResponse`/`ErrorCode`/`GlobalExceptionHandler` 与 axios 封装；
  - F-04/F-07/F-08 互动功能全部挂在 `video.id` 上；
  - F-09 搜索扩展本阶段的列表查询 SQL；
  - F-10/F-11 上传与转码向本阶段的 `video` 表写入新行/新字段；
  - F-12 播放器替换本阶段的原生 `<video controls>`；
  - F-15 为 `video` 表补充 `user_id` 归属。

## 3. 原始设计方案【原始设计】

来源：`prd-mvp-video-browse-play.md` v1.0（2026-11-28，已确认）。

### 3.1 技术选型（PRD 第 2 章，已锁定）

| 层 | 选型 | PRD 给出的理由 |
|---|---|---|
| 后端 | Java 17 + Spring Boot 4.2 + MyBatis-Plus | 团队熟悉、生态成熟 |
| 数据库 | MySQL 8 + Flyway | 版本化迁移 |
| 前端 | React 19 + Vite + TypeScript | 主流、开发体验好 |
| 数据层 | TanStack Query + Orval | 服务端状态管理 + 从 OpenAPI 生成类型安全客户端 |
| UI | shadcn/ui + Tailwind | 可定制、不引入重组件库 |
| 媒体存储 | 待定（PRD 开放问题 Q-03）→ 由 MinIO PRD 补充确认 | — |

### 3.2 业务模块与核心流程

- 模块：视频列表（分页）、视频详情、播放量自增。明确不做：搜索、分类、推荐、弹幕、评论、用户体系。
- 播放量口径（PRD 7.2）：**弱幂等**——前端同一会话对同一视频只上报一次，服务端不做去重；接受刷新/多标签页带来的误差。这是当时明确记录的取舍，不是遗漏。
- UP 主展示（PRD 第 5 章）：MVP 无账号体系，`video.up_name` 是**纯展示字符串**，不关联用户表。

### 3.3 数据库设计（PRD 第 6 章）

`video` 表：`id`、`title`、`cover_url`、`video_url`、`duration_sec`、`play_count`、`up_name`、`description`、`created_at`、`is_deleted`。种子数据 12 条。

### 3.4 API 设计（PRD 第 7 章）

- `GET /api/videos?page&size`（page≥1，size 1–50，默认 8）
- `GET /api/videos/{id}`
- `POST /api/videos/{id}/play`（公开，返回自增后 playCount）
- 统一 `{code,message,data}`，ID 序列化为字符串，`PageResult{list,page,size,total,hasMore}`。

### 3.5 原始迭代计划（PRD 第 9 章）——后来大部分被放弃

| 原计划 | 内容 |
|---|---|
| P1 | 账号体系 + **Redis**（会话管理、播放量去重） |
| P2 | 点赞/投币/收藏/关注，**Redis 计数器** + 定时回写 |
| P3 | 上传 + 转码 |
| 弹幕 | **WebSocket** 实时推送 |

实际演进：账号用无状态 JWT（无 Redis 会话）；点赞/收藏/关注用 MySQL 原子 SQL 计数（无 Redis）；弹幕用 REST 分段加载（无 WebSocket）。`docs/roadmap.md` 明确"不引入 WebSocket/Redis/Kafka"。**这是原始规划与最终架构最大的一处系统性差异**，详见[阶段二](./phase-02-account-profile.md)、[阶段三](./phase-03-interaction.md)、[阶段七](./phase-07-danmaku.md)。

### 3.6 MinIO 媒体存储设计（MinIO PRD v1.0，已确认）

- 动机：种子数据封面/视频指向外链（picsum.photos 等），不可控、可能失效；改为本地对象存储自托管。
- 方案：Docker Compose 起 MinIO；单 bucket `bilibili-media`，**匿名只读**（public download policy），写操作仅后端持凭证；对象键约定 `videos/{id}/cover.jpg`、`videos/{id}/source.mp4`。
- 启动时一次性迁移：`MediaMigrationRunner` 下载外链媒体 → 上传 MinIO → 回写 `video.cover_url/video_url`（V3 迁移先把 URL 改写为 MinIO 键）。
- 明确不做：预签名 URL、CDN、防盗链、转码、多码率、HLS。（其中"预签名/转码"后来由 F-10/F-11 实现，属于范围演进而非推翻。）
- 配置：`MINIO_ENDPOINT/ACCESS_KEY/SECRET_KEY/BUCKET/PUBLIC_ENDPOINT/MAX_ATTEMPTS` 等环境变量。

## 4. 实际技术实现【实际实现】

### 4.1 后端

| 组件 | 路径 | 职责 |
|---|---|---|
| `VideoController` | `backend/src/main/java/com/example/backend/controller/VideoController.java` | 列表/详情/播放量/处理状态四个端点（处理状态为 F-11 追加） |
| `VideoServiceImpl` | `service/impl/VideoServiceImpl.java` | `pageVideos(VideoPageQuery)`、`getVideoDetail(id)`、`incrementPlayCount(id)`（`@Transactional`）、`getProcessingStatus(id)`（F-11 追加） |
| `VideoMapper.xml` | `resources/mapper/VideoMapper.xml` | `searchVideos`（F-09 扩展的动态 SQL）、`incrementPlayCount`（原子 UPDATE，F-11 追加 `processing_status='COMPLETED'` 条件）；F-15 追加 `countPublishedByUserId`/`selectPublishedByUserId` |
| `StorageService` / `MinioStorageService` | `storage/StorageService.java`、`storage/impl/MinioStorageService.java` | 存储抽象；`ensureReady()`（建桶+设公开读策略）、`upload`、`delete`、`exists`、`publicUrl`、`stat`、`presignedPutUrl`（F-10 追加） |
| `StorageInitializer` | `storage/StorageInitializer.java` | `ApplicationRunner`，启动即 `ensureReady()`，MinIO 不可达则启动失败 |
| `MediaMigrationRunner` | `storage/migration/MediaMigrationRunner.java` | `ApplicationRunner`，把仍为外链的封面/视频下载并上传 MinIO 后回写 DB；幂等（已是 MinIO URL 则跳过） |

调用关系：`VideoController → VideoServiceImpl → VideoMapper`；媒体 URL 由 `MinioStorageService.publicUrl(objectKey)` 拼 `MINIO_PUBLIC_ENDPOINT`（默认 `http://localhost:9000`）生成，浏览器直连 MinIO 取媒体，**不经过后端转发**。

事务边界：仅 `incrementPlayCount` 有 `@Transactional`（单条原子 UPDATE）；列表/详情为只读无事务。

### 4.2 前端（初始形态）

- 路由：`/`（HomePage）、`/video/:id`（VideoDetailPage）、`*`（NotFoundPage），见 `frontend/src/router/index.tsx`。
- `HomePage.tsx`：分页列表 + `VideoCard`；`VideoDetailPage.tsx`：详情 + 播放器 + 播放量上报。
- `lib/play-count.ts`：`createOnceGuard()` 会话级去重守卫（弱幂等的前端实现）。
- `lib/axios.ts`：统一实例，解包 `{code,message,data}`，业务码非 0 抛错。
- `lib/query-client.ts`：TanStack Query 全局配置。
- 播放器初始为原生 `<video controls>`（F-12 才替换为自定义控制栏）。

### 4.3 数据库

- `video` 表（V1）：`id BIGINT PK AUTO_INCREMENT`、`title VARCHAR(120)`、`cover_url VARCHAR(500)`、`video_url VARCHAR(500)`、`duration_sec INT`、`play_count BIGINT DEFAULT 0`、`up_name VARCHAR(60)`、`description TEXT NULL`、`created_at DATETIME`、`is_deleted TINYINT DEFAULT 0`；索引 `idx_video_list(is_deleted,created_at DESC,id DESC)`。无外键。
- V2：12 条种子数据。
- V3：把种子媒体 URL 改写为 MinIO 对象键形式，配合 `MediaMigrationRunner` 完成实际搬迁。
- 后续叠加字段：`category_id`（V9）、`user_id`（V14）、`processing_status/processing_attempts/processed_video_key/cover_key/processing_error/processed_at`（V11）。完整演进见[数据库设计文档](../database-design.md)。

## 5. 核心业务流程

### 5.1 播放与播放量上报（实际代码）

```mermaid
sequenceDiagram
    participant U as 浏览器
    participant FE as VideoDetailPage
    participant BE as VideoController/VideoServiceImpl
    participant DB as MySQL(video)
    participant M as MinIO

    U->>FE: 打开 /video/:id
    FE->>BE: GET /api/videos/{id}
    BE->>DB: selectById (is_deleted=0)
    DB-->>BE: Video
    BE-->>FE: VideoDetailVO(含 videoUrl=MinIO 公开 URL)
    FE->>M: <video src> 直接拉流（Range 请求）
    FE->>FE: createOnceGuard 判断本会话是否已上报
    alt 首次
        FE->>BE: POST /api/videos/{id}/play
        BE->>DB: UPDATE play_count=play_count+1（原子）
        BE-->>FE: 新 playCount
    end
```

### 5.2 启动期媒体迁移（MediaMigrationRunner）

```mermaid
flowchart TD
    A[Spring 启动] --> B[StorageInitializer.ensureReady<br/>建桶+公开读策略]
    B -->|MinIO 不可达| X[启动失败]
    B --> C[MediaMigrationRunner.run]
    C --> D{video URL 仍为外链?}
    D -->|否| E[跳过]
    D -->|是| F[下载外链媒体到临时文件]
    F --> G[upload 到 MinIO<br/>videos/id/cover.jpg 或 source.mp4]
    G --> H[回写 cover_url/video_url]
    H --> I[删除临时文件]
```

## 6. 关键设计决策与技术选型

| 决策 | 依据 | 性质 |
|---|---|---|
| 前后端分离 + Spring Boot + React 全家桶 | 主 PRD 第 2 章锁定 | 【原始设计】已确认 |
| MinIO 自托管 + 匿名只读 bucket | MinIO PRD：本地开发免云费用、媒体可控；公开读简化播放链路 | 【原始设计】已确认 |
| 播放量弱幂等（前端会话去重，服务端不去重） | 主 PRD 7.2 明确接受误差，避免 MVP 引入 Redis | 【原始设计】已确认 |
| `up_name` 纯展示字段不关联用户 | 主 PRD：MVP 无账号体系 | 【原始设计】已确认；F-15 补 `user_id` 后成为历史包袱（见 §8） |
| 媒体直连 MinIO 不经后端 | MinIO PRD：后端只做元数据与鉴权，媒体走对象存储 | 【原始设计】已确认 |
| 放弃 Redis/WebSocket 迭代计划 | 无当时决策记录；roadmap 明确不引入 | 【事后分析】推测为控制 MVP 复杂度，各阶段用 DB 原子操作替代 |

替代方案（PRD 中提及或可推断）：云 OSS（成本/网络依赖）、本地磁盘静态目录（无对象语义、难迁移）、预签名 URL（MVP 播放无需鉴权故未用，F-10 上传才引入）。

## 7. 原始设计与实际实现的差异

| 对比项目 | 原始设计 | 实际实现 | 差异原因 |
|---|---|---|---|
| 会话/播放去重 | P1 引入 Redis | 无 Redis；JWT 无状态 + 前端 onceGuard | 后续阶段决定不引入 Redis（roadmap 明确）；无当时变更记录，【事后分析】 |
| 互动计数 | P2 Redis 计数器+回写 | MySQL 原子 UPDATE/COUNT | 同上 |
| 弹幕 | WebSocket 实时 | REST 30s 窗口分段加载（F-13） | F-13 PRD 明确"不做 WebSocket/SSE" |
| 列表 API 参数 | 仅 page/size | 追加 keyword/categoryId/sort（F-09） | 功能演进，非推翻 |
| 播放器 | 原生 controls | 自定义控制栏（F-12） | 功能演进 |
| 媒体范围 | 不做预签名/转码 | F-10 预签名上传、F-11 FFmpeg 转码 | 范围演进；F-02 边界本身未变 |
| MinIO 重试配置名 | PRD 写 `MINIO_MAX_RETRIES` | 实际 `MINIO_MAX_ATTEMPTS`（application.yaml） | 命名落地差异，已确认 |
| 种子封面外链 | V3 迁移消除 | F-10 上传发布时又写入 picsum 占位封面（待 F-11 覆盖） | 新引入的临时方案，见[阶段五](./phase-05-discovery-upload.md) §8 |

## 8. 当前架构限制与技术债务

**已确认（代码可证）：**

1. 播放量无服务端去重：`incrementPlayCount` 无条件 +1，刷新/脚本可刷量。PRD 明确接受，属"已知取舍"而非缺陷，但升级统计口径时必须先改这里。
2. `up_name` 冗余：上传视频在发布时复制 `user.nickname`（`VideoUploadTaskServiceImpl.completeUpload`），用户改昵称后历史视频 `up_name` 不更新；搜索（F-09）匹配的也是这个冗余字段而非实时昵称。
3. `video` 表无外键：`category_id`、`user_id` 均无 FK，一致性靠业务层。这是全库统一约定（见[数据库设计](../database-design.md)），不是本阶段独有。
4. MinIO bucket 匿名可读：无防盗链/签名，仅适合本地开发；生产化必须改私有+签名 URL（roadmap 已列）。
5. 单 `video_url` 字段：无多码率/HLS 结构，F-11 转码是"覆盖原对象"而非多版本。

**潜在风险（未验证）：**

- `MediaMigrationRunner` 每次启动扫描全表 URL，视频量大后启动变慢（当前 12+N 条无感）。
- 种子数据与迁移耦合：V2 的 12 条数据是测试与演示的隐式依赖，清理种子需同步评估测试。

## 9. 后续升级与改造指南

**修改本阶段功能先读：**

1. `backend/.../controller/VideoController.java` + `service/impl/VideoServiceImpl.java`（全部视频读路径的入口）
2. `backend/.../resources/mapper/VideoMapper.xml`（搜索/播放量/投稿/处理状态 SQL 都在这一个文件）
3. `backend/.../storage/impl/MinioStorageService.java`（所有媒体读写的唯一通道）
4. `frontend/src/pages/VideoDetailPage.tsx`（全站集成枢纽，改动影响面最大）
5. `frontend/src/lib/play-count.ts`、`lib/axios.ts`、`lib/query-client.ts`

**影响面：**

- 改 `VideoDetailVO`/`VideoListItemVO` 字段 → 首页、搜索页、收藏页、历史页、关注动态无关但投稿列表/空间页、Orval 生成类型全部受影响；必须 `npm run api:generate` 重新生成。
- 改播放量口径 → 影响 `POST /play`、详情页展示、`VideoServiceImplTest`/`VideoControllerTest`、`play-count.test.ts`。
- 改存储（如换私有桶+签名）→ 影响 `publicUrl` 所有调用方（详情、列表封面、头像、弹幕无关）、`MediaMigrationRunner`、F-10 预签名上传、F-11 转码产物 URL。
- 改 `video` 表结构 → 新增 V15+ 迁移（禁止改 V1–V14），跑 `generator/CodeGenerator.java` 重新生成 Entity/Mapper（不覆盖已有业务代码），再 Orval。

**不允许直接修改的约束：** 已应用的 Flyway 迁移；`frontend/src/api/generated/`（只能 Orval 重生成）。

**升级前重点验证：** 列表分页/搜索、详情播放、播放量自增、上传→转码→播放全链路、收藏/历史/投稿列表的卡片渲染。

## 10. 关联关系

- 前置依赖：无（项目起点）。
- 为后续提供基础：全部阶段。`video` 表是 F-04/F-07/F-08/F-13/F-14 互动数据的锚点；`StorageService` 是 F-06 头像、F-10 上传、F-11 转码的存储底座；`ApiResponse/ErrorCode/PageResult` 是全部 API 的契约。
- 直接耦合模块：F-09（searchVideos 同一 SQL）、F-10（completeUpload 写 video 行）、F-11（处理字段与 incrementPlayCount 条件）、F-15（user_id 归属与投稿查询）。
- 修改时必须同步考虑：任何动 `VideoMapper.xml` 的改动都要回归搜索、投稿列表、播放量三条路径。

## 11. 验证与测试情况

| 测试 | 覆盖 |
|---|---|
| `backend/.../service/impl/VideoServiceImplTest.java` | 分页/详情/播放量/404 |
| `backend/.../controller/VideoControllerTest.java` | standalone MockMvc，参数校验 400、404 |
| `backend/.../storage/impl/MinioStorageServiceTest.java` | 上传/删除/公开 URL/重试 |
| `frontend/src/lib/play-count.test.ts`、`format.test.ts` | 会话去重守卫、时长/计数格式化 |

- 历史记录结果（来源 implemented-features.md §3.4/§7.4，非本次重新执行）：F-01 基线后端 34 / 前端 13 通过；F-02 基线后端 48 / 前端 13 通过。
- 原始验收文档（Git 历史）列出 BE-01～BE-06 后端验收项与前端验收项，验收结论栏为"待验收"，由用户人工执行。
- 未覆盖：媒体迁移的断点续传/失败重试集成场景、MinIO 真实容器集成测试（单元测试为 mock）。
- 人工验收：种子视频封面/播放是否全部走本地 MinIO（无外链请求）。