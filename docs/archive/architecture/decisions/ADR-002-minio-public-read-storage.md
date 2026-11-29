# ADR-002：MinIO 自托管对象存储与匿名只读 bucket

- 状态：已采纳（生效中；F-10 扩展预签名写）
- 日期：2026-11-28（MinIO PRD v1.0）
- 性质：【原始设计】——`git show f7db646^:docs/prd-minio-media-storage.md`。

## 背景

种子视频封面/媒体指向外链（picsum 等），不可控且可能失效（主 PRD 开放问题 Q-03）。需要本地可控的媒体存储。

## 采用的方案

- Docker Compose 部署 MinIO，单 bucket `bilibili-media`，**匿名只读**（public download policy）。
- 写操作仅后端持凭证；对象键约定 `videos/{id}/cover.jpg|source.mp4`。
- 启动时 `MediaMigrationRunner` 把外链媒体搬迁到 MinIO 并回写 DB（V3）。
- 浏览器播放/封面**直连 MinIO**，后端不转发媒体流。

## 考虑过的替代方案（PRD 记录）

- 云 OSS：成本与网络依赖，本地开发不便。
- 本地磁盘静态目录：无对象语义、难迁移与扩展。
- 预签名 URL：MVP 播放无需鉴权，列为非目标（**F-10 上传场景后来引入预签名 PUT**）。

## 采用原因

本地免云费用、媒体可控、S3 兼容便于未来迁移；公开读简化播放链路。

## 影响和代价

- 公开 bucket 无防盗链/签名，**仅适合本地开发**；生产化必须改私有+签名 URL（roadmap 已列）。
- 启动强依赖 MinIO 可达（不可达则启动失败）。
- 媒体 URL 与 `MINIO_PUBLIC_ENDPOINT` 耦合，换域名需回写历史 URL。
- 上传预签名（F-10）与播放公开读并存，权限模型分场景。

## 当前状态

生效中。F-06 头像、F-10 上传、F-11 转码产物均复用此存储。详见[阶段一](../phases/phase-01-foundation-video-media.md)、[阶段五](../phases/phase-05-discovery-upload.md)。