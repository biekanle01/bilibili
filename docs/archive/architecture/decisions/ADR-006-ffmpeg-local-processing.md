# ADR-006：进程内 FFmpeg 转码 + 数据库状态机轮询（无 MQ）

- 状态：已采纳（生效中）
- 日期：2026-11-29（F-11 实现，`3c8f076`）
- 性质：**【事后整理】**——无原始选型文档；方案从 `processing/` 代码与 `VideoMapper.xml` 确认，动机为推断。

## 背景

用户上传视频格式不可控，需标准化为浏览器兼容 MP4 并提取封面/元信息。MVP 不引入 Kafka/Redis（roadmap 约束）。

## 采用的方案

- 后端进程内 `FfmpegRunner`（ProcessBuilder + 超时）调用 FFmpeg/FFprobe。
- DB 状态机：`PENDING→PROCESSING→COMPLETED/FAILED`；`VideoProcessingWorker` `@Scheduled` 5s 轮询。
- 原子 `claimProcessing` UPDATE 抢占；`resetStaleProcessing`（>600s）重启恢复；`maxAttempts=3` + `retryDelaySeconds=60` 有限重试。
- 固定线程池 `maxConcurrent=2`；转码 `libx264 veryfast crf23 yuv420p + aac 128k + faststart`，封面取帧 `scale=640:-2`。
- COMPLETED 门槛贯穿播放/搜索/播放量/投稿/弹幕。

## 考虑过的替代方案

无记录。【事后分析】替代：独立转码微服务 + MQ（水平扩展好但 MVP 过重）、云转码服务（成本/依赖）、上传时同步转码（阻塞请求）。选进程内 + DB 轮询因单机最简、无新中间件、原子 SQL 即可保证并发安全。

## 采用原因（推断）

控制 MVP 复杂度；DB 已是事实源，状态机复用事务与索引；FFmpeg 本地免费。

## 影响和代价

- 单机处理，FFmpeg 容量无法跨实例调度（claim 原子但无全局队列）。
- 临时文件占本地磁盘；崩溃可能残留。
- 单码率覆盖式，无多分辨率/HLS。
- 失败终态无告警/人工入口；封面可能留 picsum 外链。
- staleTimeout=timeout=600s 边界可能误判超长视频（潜在竞态）。
- 部署需宿主机 FFmpeg。

## 当前状态

生效中。详见[阶段六](../phases/phase-06-processing-player.md)。未来引入 MQ/独立服务需新 ADR 替换本决策。