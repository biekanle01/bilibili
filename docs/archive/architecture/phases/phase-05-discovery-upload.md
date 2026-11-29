# 阶段五：内容发现与视频上传（F-09、F-10）

> 信息源标注：【原始设计】= Git 历史可证；【实际实现】= 当前代码；【事后分析】= 推断。
> **F-09、F-10 原始设计资料均缺失，根据当前代码反向还原。**
> 分组依据：Git 证据显示搜索页、分类表（V9）与上传任务表（V10）、上传页在**同一提交 `cf96825`**（"feat: 实现视频上传与分类管理功能"）交付——内容发现与内容生产入口是同一轮迭代，故合并为一个阶段（不同于任务建议的 F-05+F-09 / F-10+F-11 划分）。

## 1. 阶段基本信息

| 项目 | 内容 |
|---|---|
| 阶段编号 | 阶段五 |
| 阶段名称 | 内容发现与视频上传 |
| 涉及功能 | F-09（视频搜索与分类筛选）、F-10（视频上传与分类管理） |
| 开发时间 | 2026-11-29 02:53（单提交） |
| 当前状态 | 均已实现 |
| 关联 Git Commit | `cf96825`（72 文件 +3885 行；新增 SearchPage.tsx、UploadPage.tsx、V9、V10、VideoCategoryController、VideoUploadController 等） |
| 关联数据库迁移 | `V9__create_video_category_and_video_category_id.sql`、`V10__create_video_upload_task_table.sql` |
| 关联技术文档 | [implemented-features.md](../../../implemented-features.md) §15、§16 |

## 2. 阶段目标与业务背景

- F-09：视频数量增长后需要"找内容"——关键词搜索、分类筛选、排序；URL 可分享。
- F-10：从"只看种子数据"到"用户生产内容"——预签名直传 MinIO，后端不承接大文件流量；发布即创建 `video` 行。
- 与前置关系：搜索扩展阶段一的列表 SQL；上传复用阶段二的鉴权与阶段一的 MinIO；分类是两者的共同维度。
- 为后续提供：F-11 转码消费上传产物（`source_object_key`）；F-12 播放器展示处理状态；F-15 投稿列表/归属建立在"上传创建 video 行"之上；F-15 的过期清理调度器清理本阶段的 `video_upload_task`。

## 3. 原始设计方案【原始设计资料缺失，根据当前代码反向还原】

无 PRD。从迁移与代码还原的设计意图（推断）：

- 搜索用 SQL LIKE 而非搜索引擎：MVP 量级够用，避免引入 ES（roadmap 明确不引入）。
- 分类是固定小字典（5 个种子分类），多对一挂 `video.category_id`，不做多级分类。
- 上传采用**预签名 PUT 直传**：大文件不经后端，后端只管任务状态与发布事务；任务有 TTL，过期清理。
- 上传元数据（标题/简介/分类）在 complete 时提交，任务表只存文件信息——【事后分析】推测为允许用户先传文件后填表。

## 4. 实际技术实现【实际实现】

### 4.1 F-09 搜索与分类

**后端：**

- `VideoController` 列表端点接收 `VideoPageQuery`（`dto/VideoPageQuery.java`：page/size/keyword/categoryId/sort）。
- `VideoServiceImpl.pageVideos` → `VideoMapper.searchVideos`（`resources/mapper/VideoMapper.xml`）：
  - 固定条件 `is_deleted=0 AND processing_status='COMPLETED'`（后者为 F-11 追加）；
  - keyword 对 `title/description/up_name` 三列 `LIKE '%kw%' ESCAPE '/'`；
  - categoryId 精确过滤；
  - sort：`most_played`→`play_count DESC,id DESC`；`recommend` 与默认→`created_at DESC,id DESC`（**recommend 与最新实际同序**）。
- `VideoCategoryController`：`GET /api/video-categories`（公开）→ `VideoCategoryServiceImpl.listCategories`。

**前端：**

- `pages/SearchPage.tsx`（`/search`）：关键词+分类+排序组合查询，URL 查询参数同步（`lib/search-state.ts` 纯逻辑）。
- `RootLayout` Header 搜索框；`HomePage` 分类导航。
- TanStack Query 缓存键含全部查询参数。

**数据库（V9）：**

- `video_category`：`name VARCHAR(50) UNIQUE`、`sort_order`、`is_deleted`；索引 `idx_category_sort(is_deleted,sort_order,id)`；种子 5 类（动画/影视/汽车/生活/科技）。
- `video.category_id BIGINT NULL`；索引 `idx_video_category_list(category_id,is_deleted,created_at DESC,id DESC)`、`idx_video_play_sort(is_deleted,play_count DESC,id DESC)`；种子视频回填分类。

### 4.2 F-10 上传

**后端：**

| 组件 | 职责 |
|---|---|
| `VideoUploadController`（`/api/videos/upload`） | `POST /init`、`POST /complete`、`DELETE /{uploadId}`（全部受保护） |
| `VideoUploadTaskServiceImpl` | `initUpload`（`@Transactional`）、`completeUpload`（`@Transactional`）、`cancelUpload`（`@Transactional`）、`cleanupExpiredTasks` |
| `MinioStorageService.presignedPutUrl` | 生成 900s 有效的预签名 PUT URL |
| `VideoUploadTaskMapper.xml` | `selectByUploadIdForUpdate`（行锁）、`markExpired`、`selectExpiredPending` |

关键逻辑：

1. **init**：校验 `UploadInitRequest{filename,contentType,fileSize}`（大小上限 `VIDEO_UPLOAD_MAX_SIZE_BYTES` 默认 100MB）→ 建 `video_upload_task`（PENDING，`expires_at=now+3600s`，`object_key=uploads/{userId}/{uploadId}/source.*`）→ 返回 `{uploadId, uploadUrl, objectKey, expiresAt}`。
2. **前端直传**：`UploadPage.tsx` 用 XHR PUT 到预签名 URL（带进度），**不经后端**。
3. **complete**：`UploadCompleteRequest{uploadId,title(≤120),description(≤2000),categoryId}` → `selectByUploadIdForUpdate` 行锁 + 归属/状态校验 → `MinioStorageService.stat` 核实对象存在与大小 → 创建 `video` 行：`user_id=当前用户`（F-15 追加）、`up_name=user.nickname`（冗余）、`source_object_key=任务对象键`、`processing_status=PENDING`（**无条件**，第 161 行）、**`cover_url=https://picsum.photos/seed/{uploadId}/640/360` 占位** → 任务置 COMPLETED 并记 `video_id`。
4. **cancel**：仅本人 PENDING 任务可取消，删对象+置 CANCELLED。
5. **cleanupExpiredTasks**：批量取过期 PENDING（≤100）→ 删 MinIO 对象 → `markExpired`。F-10 时只有服务方法，**F-15 才加 `UploadTaskCleanupScheduler` 定时调度**（见[阶段九](./phase-09-space-follow.md)）。

**前端：**

- `pages/UploadPage.tsx`（`/upload`，受保护路由）：选文件→`lib/upload-validation.ts` 校验（标题≤120、简介≤2000、大小默认 100MB 可经 `VITE_VIDEO_UPLOAD_MAX_SIZE_BYTES` 配置）→init→PUT 进度→complete→跳详情页。
- 分类选择消费 `GET /video-categories`。

**数据库（V10）`video_upload_task`：**

`upload_id VARCHAR(64) UNIQUE`、`object_key VARCHAR(255) UNIQUE`、`user_id`、`original_filename`、`content_type`、`declared_size`、`status(PENDING/COMPLETED/CANCELLED/EXPIRED)`、`video_id NULL`、`expires_at`、`created_at/updated_at`；索引 `idx_upload_task_user(user_id,status)`、`idx_upload_task_cleanup(status,expires_at)`。**任务表不存标题/简介/分类**（complete 时提交）。

## 5. 核心业务流程

### 5.1 预签名直传与发布

```mermaid
sequenceDiagram
    participant FE as UploadPage
    participant BE as VideoUploadController/ServiceImpl
    participant DB as video_upload_task / video
    participant M as MinIO
    FE->>BE: POST /upload/init {filename,contentType,fileSize}
    BE->>DB: INSERT task(PENDING, expires_at)
    BE->>M: presignedPutUrl(objectKey, 900s)
    BE-->>FE: {uploadId, uploadUrl}
    FE->>M: PUT 文件（XHR 进度，直传）
    FE->>BE: POST /upload/complete {uploadId,title,description,categoryId}
    BE->>DB: SELECT ... FOR UPDATE（归属/状态校验）
    BE->>M: stat(objectKey) 核实存在/大小
    BE->>DB: INSERT video(processing_status=PENDING, up_name=昵称, cover=picsum占位)
    BE->>DB: task→COMPLETED, video_id
    BE-->>FE: {videoId}
    FE->>FE: 跳转 /video/{id}（处理中状态由 F-11/F-12 接管）
```

### 5.2 搜索组合查询

```mermaid
flowchart LR
    A[SearchPage URL 参数] --> B[search-state 解析]
    B --> C[useQuery 键含 keyword/categoryId/sort/page]
    C --> D[GET /api/videos]
    D --> E[searchVideos 动态 SQL<br/>LIKE 三列 + 分类 + 排序]
    E --> F[PageResult → 卡片列表]
```

## 6. 关键设计决策与技术选型

| 决策 | 依据 | 性质 |
|---|---|---|
| LIKE 搜索不引入 ES | roadmap 明确；SQL 可证 | 【事后分析】MVP 取舍 |
| 预签名直传 | V10 + presignedPutUrl | 无 PRD，【事后分析】避免后端带宽瓶颈；MinIO PRD 曾把预签名列为非目标，F-10 因上传场景引入（播放仍公开读） |
| 任务 TTL + 过期清理 | V10 expires_at + cleanup | 【事后分析】防孤儿对象 |
| complete 行锁 | selectByUploadIdForUpdate | 【事后分析】防重复发布竞态 |
| 元数据 complete 时提交 | DTO 结构 | 【事后分析】先传后填表 |
| recommend 排序=最新 | searchVideos SQL | 【实际实现】占位语义，未实现真推荐 |

## 7. 原始设计与实际实现的差异

| 对比项目 | 原始设计 | 实际实现 | 差异原因 |
|---|---|---|---|
| 预签名 URL | MinIO PRD（F-02）列为非目标 | F-10 上传使用预签名 PUT | 场景演进：上传需要鉴权写，播放仍公开读 |
| 搜索范围表述 | implemented-features §15.2 "标题/简介/UP 主昵称" | SQL 匹配 `video.up_name` 冗余列，非实时昵称 | 表述与实现的细微差异：改昵称后旧视频搜不到新昵称 |
| 上传大小 env 名 | implemented-features §16.2 写 `APP_UPLOAD_MAX_SIZE_BYTES` | 实际 `VIDEO_UPLOAD_MAX_SIZE_BYTES`（后端）/`VITE_VIDEO_UPLOAD_MAX_SIZE_BYTES`（前端） | **文档与代码不一致（已确认）** |
| 过期清理调度 | §16.2 描述自动调度 | F-10 仅服务方法；调度器 F-15 才加 | 功能分阶段落地，文档按最终态描述 |
| F-09/F-10 其余细节 | 无原始资料 | 以代码为准 | 原始设计资料缺失 |

## 8. 当前架构限制与技术债务

**已确认：**

1. **picsum 占位封面**：`completeUpload` 写外链占位封面，依赖 F-11 转码覆盖。若 `VIDEO_PROCESSING_ENABLED=false` 或转码持续失败，封面永远是外链——与 F-02"消除外链"的目标相悖。
2. **处理关闭时上传视频永久 PENDING**：`completeUpload` 无条件设 PENDING，Worker 在 `enabled=false` 时不轮询，视频将一直不可播放/不可搜索（无降级直接 COMPLETED 路径）。
3. LIKE '%kw%' 无法走索引：数据量大后全表扫描；`idx_video_play_sort` 只优化排序不优化关键词。
4. `up_name` 冗余在发布时固化：昵称变更不回写（阶段一已述，此处是写入点）。
5. recommend 排序是占位：与最新同序，无推荐算法。
6. 上传无秒传/分片/断点续传：单 PUT，大文件失败需整传重来（100MB 上限内可接受）。
7. 任务表无标题/简介：init 后complete 前崩溃，文件已传但元数据丢失，只能过期清理。

**潜在风险（未验证）：**

- 预签名 URL 900s 内可被第三方截获重放上传（本地开发场景风险低）。
- `stat` 校验大小与 declared_size 的容差策略需看代码细节；极端不一致可能发布空视频。
- 多实例部署时 cleanup 无分布式锁（F-15 调度器同样问题）。

## 9. 后续升级与改造指南

**先读文件：**

1. `service/impl/VideoUploadTaskServiceImpl.java` —— 上传全链路核心（init/complete/cancel/cleanup）。
2. `resources/mapper/VideoMapper.xml` `searchVideos` —— 搜索任何改动都在这里。
3. `resources/mapper/VideoUploadTaskMapper.xml`、`storage/impl/MinioStorageService.java`（presignedPutUrl/stat）。
4. 前端 `pages/UploadPage.tsx`、`pages/SearchPage.tsx`、`lib/upload-validation.ts`、`lib/search-state.ts`。

**影响面：**

- 改上传流程 → F-11 转码（source_object_key 约定）、F-12 处理状态展示、F-15 投稿列表与清理调度。
- 改搜索 → 首页/搜索页/分类导航；加全文索引需新迁移；改排序语义需同步前端选项。
- 改分类 → 上传表单、搜索筛选、首页导航三处消费方。
- 消除 picsum 占位 → 改 `completeUpload`（如默认本地占位图对象），需评估历史数据。
- 上传大小限制 → 前后端两个 env 必须同步改。

**是否需要迁移/生成：** 改 `video_upload_task`/`video_category`/`video` 结构 → V15+ 迁移 + CodeGenerator + Orval。仅改 SQL/业务逻辑不需要。

**升级前重点验证：** 上传→处理→播放全链路、取消/过期清理、搜索组合与 URL 分享、分类筛选、未登录上传 401。

## 10. 关联关系

- 前置：阶段一（video/MinIO）、阶段二（鉴权）、阶段四（生成/Orval）。
- 为后续提供：F-11 处理输入、F-12 状态展示、F-15 归属与清理。
- 直接耦合：`searchVideos` 同时服务列表/搜索；`completeUpload` 是 `video.user_id`（F-15 回填依赖）与 `up_name` 的写入点。
- 修改必须同步考虑：动上传对象键约定必须同步 F-11 下载逻辑与清理逻辑。

## 11. 验证与测试情况

| 测试 | 覆盖 |
|---|---|
| `VideoUploadTaskServiceImplTest`、`VideoUploadControllerTest` | init/complete/cancel/过期/权限/401 |
| `VideoCategoryServiceImplTest`、`VideoCategoryControllerTest` | 分类列表 |
| `VideoServiceImplTest`（搜索部分） | 组合查询/排序 |
| 前端 `upload-validation.test.ts`、`search-state.test.ts` | 校验与 URL 状态纯逻辑 |

- 历史结果见 implemented-features §15.4/§16.4（本次未重新执行）。
- 未覆盖：真实 MinIO 直传集成、预签名过期边界、大文件进度。
- 人工验收：上传进度/重试、处理中封面占位表现、搜索 URL 分享还原。