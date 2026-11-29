# 阶段六：视频转码处理与自定义播放器（F-11、F-12）

> 信息源标注：【原始设计】= Git 历史可证；【实际实现】= 当前代码；【事后分析】= 推断。
> **F-11、F-12 原始设计资料均缺失，根据当前代码反向还原。**
> 分组依据（Git 证据）：F-12 提交 `6274d26`（03:05）**早于** F-11 提交 `3c8f076`（03:13），二者在独立 feature 分支/worktree 并行开发；F-12 分支先合并 F-11（`cba998f`，03:18，"合并 F-11 视频转码处理并接入播放器处理状态"），再一起合入 master（`58e3a7d`、`d0a2bba`，03:31）。**转码与播放器是一条连续的生产—播放链路，且实际并行开发**，故合并为一个阶段（不同于任务建议的 F-10+F-11 / F-12+F-13 划分）。

## 1. 阶段基本信息

| 项目 | 内容 |
|---|---|
| 阶段编号 | 阶段六 |
| 阶段名称 | 视频转码处理与自定义播放器 |
| 涉及功能 | F-11（视频转码与处理）、F-12（自定义播放器体验增强） |
| 开发时间 | 2026-11-29 03:05–03:31（并行分支） |
| 当前状态 | 均已实现 |
| 关联 Git Commit | `6274d26`（F-12，15 文件 +1772）；`3c8f076`（F-11，38 文件 +1403）；`cba998f`（F-11→F-12 分支合并）；`58e3a7d`/`d0a2bba`（合入 master）；`8cea42a`（合并后文档修正） |
| 关联数据库迁移 | `V11__add_video_processing_fields.sql` |
| 关联技术文档 | [implemented-features.md](../../../implemented-features.md) §17、§18；[roadmap.md](../../roadmap.md)（F-12 基线 211/141 测试记录） |

## 2. 阶段目标与业务背景

- F-11：用户上传的原始视频格式不可控（codec/分辨率/无 faststart），浏览器未必能播。需要标准化为 H.264+AAC MP4、提取真实封面与元信息，替换 F-10 的 picsum 占位封面。
- F-12：原生 `<video controls>` 无法满足产品体验（自定义控制栏、快捷键、进度记忆、处理状态展示）。
- 链路关系：F-10 上传产出 `source_object_key` 与 `processing_status=PENDING` → F-11 异步处理 → F-12 播放器轮询状态并在 COMPLETED 后播放标准 MP4。**三者构成完整视频生产—消费链**。
- 为后续提供：F-13 弹幕依赖播放器时间轴与 COMPLETED 门槛；F-14 历史依赖播放器进度事件；F-15 投稿列表只展示 COMPLETED 视频。

## 3. 原始设计方案【原始设计资料缺失，根据当前代码反向还原】

无 PRD。还原的设计意图（推断）：

- 转码在**后端进程内用 FFmpeg 子进程**完成，不引入消息队列/独立转码服务（roadmap 明确不引入 Kafka）。
- 用 DB 状态机 + 轮询代替 MQ：`PENDING→PROCESSING→COMPLETED/FAILED`，原子 UPDATE 抢占，超时重置，有限重试。【事后分析】推测为单机 MVP 最简可靠方案。
- 播放器自研控制栏而非引入 video.js/Plyr：【事后分析】推测为控制体积与定制深度（F-13 需要 children/controlSlot 扩展点）。
- 进度记忆放 localStorage 而非服务端（F-14 才做服务端历史）：两者职责不同——进度记忆是"本机续播"，历史是"跨设备记录"。

## 4. 实际技术实现【实际实现】

### 4.1 F-11 后端（`backend/src/main/java/com/example/backend/processing/`）

| 组件 | 职责 |
|---|---|
| `VideoProcessingWorker` | `@Scheduled(fixedDelay=poll-interval-ms:5000)` `poll()`：启用时先 `resetStaleProcessing`（PROCESSING 超过 staleTimeoutSeconds=600s 重置 PENDING）→ `selectProcessable`（PENDING 或 FAILED 且 attempts<max 且过了 retryDelay）→ `claimProcessing` 原子抢占 → 提交固定线程池（`maxConcurrent=2`，`inFlight` 计数）；`@PreDestroy shutdown` |
| `VideoProcessingServiceImpl.process(videoId)` | 下载源对象到临时目录 → `VideoProbe.probe` → `FfmpegTranscoder.transcode` + `generateCover` → 上传产物 → `markProcessingCompleted`（回写 video_url/cover_url/duration/width/height/codec/file_size）→ 清理临时文件；失败 `markProcessingFailed`（记录 error） |
| `VideoProbe` | ffprobe JSON：必须有视频流、duration>0、宽高>0，否则 `FfmpegException` |
| `FfmpegTranscoder` | `libx264 -preset veryfast -crf 23 -pix_fmt yuv420p`，偶数尺寸 scale，`aac 128k`，`+faststart`；封面取 `coverTimestamp`（≥10s 取 min(5, 10%)；2–10s 取中点；<2s 取 0），`scale=640:-2 -q:v 3` |
| `FfmpegRunner.run(command, timeout)` | ProcessBuilder + 超时（默认 600s，probe/封面 ≤120s） |
| `ProcessingProperties`（`config/`） | enabled/ffmpegPath/ffprobePath/timeoutSeconds/maxConcurrent=2/maxAttempts=3/retryDelaySeconds=60/staleTimeoutSeconds=600/pollIntervalMs=5000/workDir |
| `VideoServiceImpl.getProcessingStatus` | `GET /api/videos/{id}/processing-status`（公开） |

**关键 SQL（`VideoMapper.xml`）：**

- `claimProcessing`：`UPDATE ... SET status='PROCESSING', attempts=attempts+1 WHERE id=? AND attempts<max AND status IN('PENDING','FAILED')` —— 原子抢占，多 worker 安全。
- `resetStaleProcessing`：重启恢复机制。
- `incrementPlayCount` 与 `searchVideos` 均追加 `processing_status='COMPLETED'` 条件——**未处理完的视频不可播放、不可搜索、不计播放量**。

### 4.2 F-12 前端

- `components/video/VideoPlayer.tsx`：自定义控制栏（播放/暂停、进度条 seek、音量/静音、倍速、全屏、时间显示）；缓冲/错误覆盖层；**处理状态覆盖层**（PENDING/PROCESSING/FAILED 提示，FAILED 可重试触发重新处理——实际重试由后端轮询自动完成，前端展示状态）。
- `lib/player-progress.ts`：localStorage 键 `bilibili:player-progress:v1`，TTL 90 天、上限 200 条、最小保存 3s；`readPlayerProgress/writePlayerProgress/removePlayerProgress/clearPlayerProgress`。
- `lib/player-actions.ts`、`lib/player-shortcuts.ts`（`isEditableTarget` 守卫输入框）、`lib/player-status.ts`：纯逻辑，均有测试。
- `VideoDetailPage.tsx`：处理中轮询 processing-status（TanStack Query refetchInterval），COMPLETED 后渲染播放器。
- F-13 后续为 VideoPlayer 增加 `children/controlSlot/onVideoReady` 扩展点（见[阶段七](./phase-07-danmaku.md)）。

### 4.3 数据库（V11）

`video` 追加：`source_object_key VARCHAR(255)`、`processing_status VARCHAR(20) NOT NULL DEFAULT 'COMPLETED'`、`processing_error VARCHAR(1000)`、`processing_attempts INT DEFAULT 0`、`processing_started_at`、`processing_completed_at`、`width/height INT`、`codec VARCHAR(50)`、`file_size BIGINT`；索引 `idx_video_processing(processing_status,processing_attempts,id)`。历史视频回填 COMPLETED。

## 5. 核心业务流程

### 5.1 异步转码状态机（实际代码）

```mermaid
stateDiagram-v2
    [*] --> PENDING: completeUpload 创建 video
    PENDING --> PROCESSING: claimProcessing 原子抢占
    PROCESSING --> COMPLETED: probe+transcode+cover+上传成功
    PROCESSING --> FAILED: 任一环节异常(attempts<3)
    FAILED --> PROCESSING: 轮询重试(间隔≥60s)
    PROCESSING --> PENDING: resetStaleProcessing(>600s,重启恢复)
    FAILED --> [*]: attempts≥3 不再重试
```

### 5.2 处理轮询与执行

```mermaid
sequenceDiagram
    participant S as @Scheduled poll(5s)
    participant DB as video
    participant W as 线程池(2)
    participant P as ProcessingServiceImpl
    participant M as MinIO
    participant F as FFmpeg/FFprobe
    S->>DB: resetStaleProcessing
    S->>DB: selectProcessable(limit)
    loop 每个候选
        S->>DB: claimProcessing(原子)
        alt 抢占成功
            S->>W: submit process(videoId)
            W->>P: process
            P->>M: 下载 source_object_key
            P->>F: probe / transcode / cover
            P->>M: 上传标准 MP4 + 封面
            P->>DB: markProcessingCompleted(回写URL/元信息)
        end
    end
```

## 6. 关键设计决策与技术选型

| 决策 | 依据 | 性质 |
|---|---|---|
| 进程内 FFmpeg + DB 状态机轮询 | Worker/SQL 可证；roadmap 不引入 MQ | 无 PRD，【事后分析】单机最简方案 |
| 原子 UPDATE 抢占 + 超时重置 + 有限重试 | claimProcessing/resetStaleProcessing | 【事后分析】替代分布式锁 |
| H.264/AAC/faststart 单码率 | FfmpegTranscoder 参数 | 【事后分析】浏览器兼容优先；不做多码率/HLS |
| 自研播放器 | VideoPlayer.tsx | 无选型记录，【事后分析】定制与扩展点需求 |
| 进度记忆 localStorage | player-progress.ts | 【事后分析】与 F-14 服务端历史分工 |
| COMPLETED 门槛贯穿播放/搜索/计数 | VideoMapper.xml | 【实际实现】一致性约束 |

## 7. 原始设计与实际实现的差异

| 对比项目 | 原始设计 | 实际实现 | 差异原因 |
|---|---|---|---|
| 转码架构 | 主 PRD P3 仅"上传+转码"一句 | 完整状态机+重试+恢复 | 无详细原始资料，以代码为准 |
| 开发顺序 | 直觉上 F-11 先于 F-12 | F-12 提交早于 F-11，并行 worktree | Git 证据；F-12 先做播放器骨架，F-11 接入状态 |
| 封面 | F-02 目标消除外链 | F-10 占位→F-11 真实封面覆盖 | 链路闭环；处理失败时仍留外链（债） |
| F-11/F-12 其余细节 | 无原始资料 | 以代码为准 | 原始设计资料缺失 |

## 8. 当前架构限制与技术债务

**已确认：**

1. 单机处理：线程池在本 JVM，无分布式任务队列；多实例部署虽 claimProcessing 原子安全，但 FFmpeg 容量无法水平扩展调度。
2. 单码率覆盖式转码：无多分辨率/HLS，原始对象保留（source_object_key）但无回退播放策略。
3. 转码失败终态（attempts≥3）无告警/人工入口：视频永远 FAILED，封面留 picsum 外链。
4. 临时文件依赖本地磁盘：大文件转码占盘，workDir 可配但无配额清理（process 内 finally 清理，崩溃可能残留）。
5. 播放器单 chunk 体积大（roadmap 记录 >500KB）。
6. FFmpeg 需宿主机安装：部署前置条件，容器化需自带二进制（roadmap 列为后续）。

**潜在风险（未验证）：**

- staleTimeout=600s 与 timeout=600s 相等：超长视频正常处理可能被判超时重置，导致重复处理（边界竞态）。
- 轮询 selectProcessable 无分页上限外的积压保护；大量上传时队列延迟线性增长。

## 9. 后续升级与改造指南

**先读文件：**

1. `processing/VideoProcessingWorker.java` + `VideoProcessingServiceImpl.java` —— 状态机与执行链。
2. `resources/mapper/VideoMapper.xml`（claim/reset/mark/selectProcessable）—— 改并发/重试策略在这里。
3. `processing/FfmpegTranscoder.java`、`VideoProbe.java`、`FfmpegRunner.java` —— 改编码参数/校验。
4. `config/ProcessingProperties.java` + application.yaml `app.processing`。
5. 前端 `components/video/VideoPlayer.tsx`、`lib/player-progress.ts`、`lib/player-status.ts`、`VideoDetailPage.tsx` 轮询。

**影响面：**

- 改处理状态枚举/门槛 → 播放、搜索、播放量、投稿列表（F-15）、弹幕（F-13）、历史（F-14）全部受影响。
- 改播放器 props → F-13 弹幕层/控制槽、F-14 进度上报必须同步回归。
- 引入 MQ/独立转码服务 → 替换 Worker 调度，保留状态机 SQL 语义；需新 ADR。
- 多码率 → video 表结构扩展（新迁移）+ 播放器选流逻辑。

**升级前重点验证：** 上传→PENDING→COMPLETED 全链路、失败重试与超时恢复、处理中详情页展示、播放器快捷键/进度记忆/全屏、COMPLETED 门槛（搜索/播放量）。

## 10. 关联关系

- 前置：阶段五（source_object_key/PENDING）、阶段一（MinIO/video）、阶段四（SchedulingConfig）。
- 为后续提供：F-13 时间轴与门槛、F-14 进度事件、F-15 投稿过滤。
- 直接耦合：`VideoMapper.xml` 被搜索/播放量/投稿/处理四方共用；VideoPlayer 被弹幕/历史扩展。
- 修改必须同步考虑：动 processing_status 语义是全站级改动。

## 11. 验证与测试情况

| 测试 | 覆盖 |
|---|---|
| `VideoProcessingServiceImplTest` | probe/transcode/cover/失败路径（mock runner/storage） |
| `VideoServiceImplTest`（处理状态/门槛） | 状态查询、COMPLETED 过滤 |
| 前端 `player-actions/player-progress/player-shortcuts/player-status.test.ts` | 播放器纯逻辑 |

- 历史结果：roadmap F-12 基线后端 211 / 前端 141（记录值，本次未重新执行）。
- 未覆盖：真实 FFmpeg 集成、超时重置竞态、多 worker 并发抢占。
- 人工验收：真实上传不同格式视频验证转码与封面；处理中/失败 UI；进度记忆续播。