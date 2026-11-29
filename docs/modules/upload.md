# 投稿与媒体模块

## 1. 模块职责

本模块覆盖内容生产链路：

- 登录用户通过预签名 URL 直传视频到 MinIO。
- 上传任务创建、确认发布、取消与过期清理。
- 视频对象存储与公开访问地址。
- FFprobe 探测、FFmpeg 转码、封面生成、处理状态机与自动重试。
- 我的投稿列表、投稿编辑与删除、媒体清理。
- 头像等其他对象存储操作的公共存储抽象。

不包含：视频浏览与播放器（见[视频模块](./video.md)）、弹幕/评论/互动。

## 2. 技术选型

| 技术 | 用途 |
|---|---|
| MinIO Java SDK 8.6.0 | 对象上传、删除、存在性校验、元信息、预签名 PUT |
| OkHttp 4.12.0 | MinIO SDK 运行时依赖 |
| FFmpeg / FFprobe | 转码、探测、封面截帧 |
| Spring `@Scheduled` | 处理轮询、上传任务清理 |
| 固定线程池 | 限制并发处理数 |
| MyBatis-Plus | 上传任务与视频记录读写 |
| React + XHR | 前端直传与真实进度 |

## 3. 实现机制

### 3.1 预签名直传

1. 前端 `POST /api/videos/upload/init` 提交文件名、MIME、大小。
2. 后端生成 `uploadId` 和对象 Key（`videos/uploads/{userId}/{uploadId}.*`），写入 `video_upload_task`（`PENDING`），返回预签名 PUT URL、必要请求头与过期时间。
3. 前端直接 `PUT` 文件到 MinIO，不经后端。
4. 前端 `POST /api/videos/upload/complete` 提交 `uploadId`、标题、简介、分类。
5. 后端校验任务归属、状态、对象存在、实际大小、MIME、分类，创建 `video`（`PENDING`），任务置 `COMPLETED` 并记录 `video_id`。
6. 失败时事务回滚，任务保持 `PENDING`，对象保留，可重试发布。

关键约束：

- 仅支持 MP4：扩展名 `.mp4`、声明 `video/mp4`、MinIO 实际 `Content-Type` 以 `video/mp4` 开头。
- 大小上限默认 100MB（`VIDEO_UPLOAD_MAX_SIZE_BYTES`），后端二次校验。
- 预签名有效期默认 900 秒；任务有效期默认 3600 秒。
- 对象 Key 由后端生成，前端不能指定。
- 任务表使用行锁 + 状态判断，避免并发/重复确认产生多条视频。

### 3.2 取消与清理

- `DELETE /api/videos/upload/{uploadId}`：仅取消本人 `PENDING` 任务，置 `CANCELLED`，尽力删除未发布对象；已完成任务拒绝取消。
- `UploadTaskCleanupScheduler` 定时调用 `cleanupExpiredTasks()`：删除过期 `PENDING` 任务对象后标记 `EXPIRED`；删除失败保留任务供下次重试。
- 默认启动后延迟 60 秒、每 1 小时执行一次，可通过配置覆盖。

### 3.3 视频处理

状态机：`PENDING → PROCESSING → COMPLETED / FAILED`，失败可按配置重试。

1. `VideoProcessingWorker` 轮询并原子领取任务（`PENDING` 或可重试 `FAILED` → `PROCESSING`，尝试次数 +1）。
2. 从 MinIO 下载原始对象到临时目录。
3. FFprobe 读取时长、宽高、编码、大小。
4. FFmpeg 转码为 H.264 + AAC、`faststart` 的标准 MP4；生成 640 宽 JPEG 封面。
5. 上传转码视频与封面到新对象 Key，更新 `video_url`、`cover_url`、`duration_sec`、宽高、编码、文件大小，状态置 `COMPLETED`。
6. 任意步骤失败：清理本次产物，记录 `processing_error`，状态置 `FAILED`；未超过最大尝试次数时按间隔重试。
7. 服务重启后，超过 stale timeout 的 `PROCESSING` 任务回到 `PENDING`。
8. 处理成功后清理临时目录；重新处理成功时删除该视频旧的转码/封面对象。

配置项见 `app.processing.*`（`application.yaml`）：`enabled`、`ffmpeg-path`、`ffprobe-path`、`timeout-seconds`、`max-concurrent`、`max-attempts`、`retry-delay-seconds`、`stale-timeout-seconds`、`poll-interval-ms`、`work-dir`。

### 3.4 我的投稿管理

- `GET /api/users/me/submissions`：按 JWT 当前用户查询，支持状态筛选、标题关键词、分页；包含处理中/失败投稿，已删除不出现；点赞量通过子查询返回。
- `PUT /api/videos/{videoId}`：仅允许投稿人修改标题、简介、分类；`PROCESSING` 状态拒绝编辑；敏感词校验；分类必须存在。
- `DELETE /api/videos/{videoId}`：先逻辑删除视频，再尽力删除独占媒体对象（原始上传、转码视频、生成封面）；对象删除失败只记日志，不回滚数据库删除。
- 删除处理中视频时，处理任务的领取与结果回写均带 `is_deleted = 0` 条件。

### 3.5 对象存储

- `StorageService` 抽象：上传、公开地址、删除（幂等）、存在性、`stat`、预签名 PUT。
- `MinioStorageService` 实现，带超时与瞬时错误重试（最多 3 次）。
- 桶 `bilibili-media` 匿名只读；写操作使用后端凭据。
- 公开 URL：`{MINIO_PUBLIC_BASE_URL}/bilibili-media/{objectKey}`。
- 启动时 `StorageInitializer` 确保桶与公开读策略存在。
- `MediaMigrationRunner` 可将本地素材迁移到 MinIO（默认关闭）。

## 4. 前后端职责

| 职责 | 前端 | 后端 |
|---|---|---|
| 文件选择与校验 | MP4 类型、大小、预览 | 二次校验类型、大小、对象元信息 |
| 上传 | 通过预签名 URL 直传，展示真实进度、取消 | 生成预签名 URL、创建任务 |
| 发布 | 提交标题/简介/分类 | 校验归属与对象，创建视频记录 |
| 处理状态 | 轮询、展示状态、完成后跳转 | FFmpeg 转码、状态机、错误记录 |
| 投稿管理 | 列表、筛选、搜索、编辑 Dialog、删除确认、轮询 | 所有权校验、编辑、逻辑删除、媒体清理 |
| 媒体存储 | 直连 MinIO | 上传/删除/预签名/公开 URL |

## 5. 业务流程

```mermaid
sequenceDiagram
    participant FE as 前端
    participant UC as VideoUploadController
    participant TS as VideoUploadTaskServiceImpl
    participant MinIO
    participant DB as MySQL
    participant W as VideoProcessingWorker

    FE->>UC: POST /upload/init
    UC->>TS: 创建任务
    TS->>MinIO: 生成预签名 PUT
    TS->>DB: video_upload_task(PENDING)
    TS-->>FE: uploadUrl / objectKey / expiresAt
    FE->>MinIO: PUT 文件直传
    FE->>UC: POST /upload/complete
    UC->>TS: 校验对象与归属
    TS->>DB: 创建 video(PENDING)，任务 COMPLETED
    W->>DB: 原子领取任务
    W->>MinIO: 下载原始对象
    W->>W: FFprobe + FFmpeg + 封面
    W->>MinIO: 上传产物
    W->>DB: 回写 COMPLETED / FAILED
```

## 6. 数据结构

主要表：`video`、`video_upload_task`。完整字段见 [database.md](../database.md)。

- `video_upload_task.status`：`PENDING` / `COMPLETED` / `CANCELLED` / `EXPIRED`。
- `video_upload_task.video_id`：发布结果，用于归属回填与审计。
- `video.processing_status`：`PENDING` / `PROCESSING` / `COMPLETED` / `FAILED`。
- `video.source_object_key`：原始上传对象，不覆盖、不自动删除。
- `video.processing_*`：错误、尝试次数、开始/完成时间。
- `video.width/height/codec/file_size`：转码后元信息。

对象 Key 约定：

| 用途 | Key |
|---|---|
| 上传原始对象 | `videos/uploads/{userId}/{uploadId}.*` |
| 转码播放对象 | `videos/processed/{videoId}/{uuid}.mp4` |
| 生成封面 | `covers/generated/{videoId}/{uuid}.jpg` |
| 头像 | `avatars/{userId}/{uuid}.{ext}` |
| 种子视频/封面 | `videos/{id}.mp4`、`covers/{id}` |

## 7. API 接口

| 方法 | 路径 | 鉴权 | 说明 |
|---|---|---|---|
| POST | `/api/videos/upload/init` | JWT | 申请预签名直传 |
| POST | `/api/videos/upload/complete` | JWT | 确认上传并发布 |
| DELETE | `/api/videos/upload/{uploadId}` | JWT | 取消上传任务 |
| GET | `/api/users/me/submissions` | JWT | 我的投稿分页 |
| PUT | `/api/videos/{videoId}` | JWT | 编辑本人投稿 |
| DELETE | `/api/videos/{videoId}` | JWT | 删除本人投稿 |

完整参数见 [api.md](../api.md) §3.6、§3.10。

## 8. 代码入口

| 层 | 文件 |
|---|---|
| Controller | `backend/src/main/java/com/example/backend/controller/VideoUploadController.java`、`SubmissionController.java` |
| 上传服务 | `service/VideoUploadTaskService.java`、`service/impl/VideoUploadTaskServiceImpl.java` |
| 投稿管理 | `service/VideoManagementService.java`、`service/impl/VideoManagementServiceImpl.java` |
| 存储 | `storage/StorageService.java`、`storage/impl/MinioStorageService.java`、`storage/StoredObject.java`、`storage/StorageInitializer.java`、`storage/migration/MediaMigrationRunner.java` |
| 处理 | `processing/FfmpegRunner.java`、`FfmpegTranscoder.java`、`VideoProbe.java`、`VideoMetadata.java`、`VideoProcessingService.java`、`VideoProcessingServiceImpl.java`、`VideoProcessingWorker.java` |
| 调度 | `scheduler/UploadTaskCleanupScheduler.java` |
| 配置 | `config/UploadProperties.java`、`config/UploadConfig.java`、`config/ProcessingProperties.java`、`config/ProcessingConfig.java`、`config/MinioProperties.java`、`config/MinioConfig.java` |
| 数据 | `entity/VideoUploadTask.java`、`entity/Video.java`、`mapper/VideoUploadTaskMapper.java`、`mapper/VideoMapper.java`、`resources/mapper/VideoUploadTaskMapper.xml`、`VideoMapper.xml` |
| 前端页面 | `frontend/src/pages/UploadPage.tsx`、`MySubmissionsPage.tsx` |
| 前端组件 | `frontend/src/components/submission/SubmissionEditDialog.tsx`、`SubmissionDeleteDialog.tsx` |
| 前端逻辑 | `frontend/src/lib/upload-validation.ts`、`submission-status.ts`、`submission-cache.ts`、`submission-invalidation.ts` |

## 9. 模块依赖

- 依赖账号模块获取当前用户并校验所有权。
- 依赖视频模块的 `COMPLETED` 可见性规则。
- 被视频模块依赖：处理完成后视频才可播放。
- 头像上传复用 `StorageService`，与账号模块共享 MinIO 配置。
- 删除投稿会影响互动、弹幕、历史等模块对视频的可见性。

## 10. 当前限制

- 无断点续传、封面自定义、上传内容审核。
- 无原始视频对象自动清理、手动重试接口、批量删除、投稿审核。
- 单机 FFmpeg 与调度，无分布式处理。
- 处理失败后的自动重试有次数上限，前端没有“重新处理”入口。
- 删除媒体对象失败只记日志，需要人工排查。
- 上传任务记录保留用于审计。
- 视频处理依赖宿主机 FFmpeg/FFprobe。

## 11. 改造注意事项

- 修改对象 Key 约定会影响历史数据、公开 URL、删除逻辑与迁移脚本。
- 更换存储（S3/OSS/CDN）需实现 `StorageService`，并评估预签名、公开读策略与 Range 支持。
- 更换转码方案需保持 `video.processing_status` 状态机与 `processing-status` 接口契约。
- 修改上传大小/类型限制需同时调整后端配置、前端校验与 `application.yaml`。
- 删除视频的媒体清理只按可确认前缀删除；修改前缀规则需同步 `VideoManagementServiceImpl`。
- 不要修改已应用的 `V10`/`V11`/`V15` 迁移。
