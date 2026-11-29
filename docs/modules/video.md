# 视频模块

## 1. 模块职责

视频模块负责内容消费侧：

- 首页视频列表与分页。
- 关键词搜索、分类筛选、排序。
- 视频详情与播放地址返回。
- 播放量自增与展示。
- 视频处理状态查询（供投稿后轮询）。
- 自定义播放器：播放/暂停、进度、音量、全屏、倍速、快捷键、进度记忆、错误与处理中状态。

不包含：视频上传与转码（见[投稿与媒体模块](./upload.md)）、弹幕（见[弹幕模块](./danmaku.md)）、评论/点赞/收藏（见[互动模块](./interaction.md)）。

## 2. 技术选型

| 技术 | 用途 |
|---|---|
| Spring Boot MVC | REST 接口 |
| MyBatis-Plus + 手写 XML | 动态搜索、分类筛选、排序、分页 |
| HTML5 `<video>` | 播放内核 |
| React 19 | 播放器与页面 |
| TanStack Query | 列表、详情、处理状态轮询缓存 |
| Tailwind / shadcn | 页面与播放器样式 |

## 3. 实现机制

### 3.1 列表与搜索

- `GET /api/videos` 支持 `keyword`、`categoryId`、`sort`、`page`、`size`。
- 搜索范围：标题、简介、`up_name`。
- `sort`：`recommend`（默认，按发布时间倒序）、`latest`（发布时间倒序）、`most_played`（播放量倒序）；均以视频 ID 倒序作为稳定次级排序。
- 仅返回未逻辑删除且 `processing_status = COMPLETED` 的视频。
- 分类筛选前校验分类存在且未删除，否则 400 / `40001`。
- 关键词做 `/`、`%`、`_` 转义并使用 `ESCAPE '/'`，SQL 通过 MyBatis 参数绑定。
- 列表与 count 使用相同过滤条件，避免总数不一致。

### 3.2 详情与播放

- `GET /api/videos/{id}` 返回标题、封面、播放地址、时长、UP 主、简介、分类、播放量等。
- 非 `COMPLETED` 或已删除视频按 404 处理，避免把处理中的视频当作可播放。
- 播放地址为 MinIO 公开 URL，浏览器直连并支持 Range。
- 前端 `VideoPlayer` 只播放 `COMPLETED` 且存在 `videoUrl` 的视频。

### 3.3 播放量

- `POST /api/videos/{id}/play` 使用原子 SQL 自增，返回最新 `playCount`。
- 前端在首次 `play` 事件后调用一次，使用一次性守卫避免重复统计。
- 计数失败不阻断播放。
- 当前没有服务端去重或防刷。

### 3.4 处理状态

- `GET /api/videos/{id}/processing-status` 返回 `{status,error}`。
- 状态：`PENDING` / `PROCESSING` / `COMPLETED` / `FAILED`。
- 详情 404 时，前端继续查询处理状态；处理中每 3 秒轮询；完成后刷新详情并切换到播放器。
- 失败时展示友好提示，不展示后端 `processing_error` 原文。

### 3.5 自定义播放器

- `VideoPlayer` 维护 `currentTime`、播放状态、缓冲、音量、倍速、全屏。
- 快捷键：空格播放/暂停，`←/→` 快退/快进 5 秒，`↑/↓` 音量 ±10%，`M` 静音，`F` 全屏；输入控件聚焦时禁用。
- 播放进度按视频 ID 保存到 `localStorage`（`bilibili:video-progress:` 前缀），匿名用户同样可用。
- 播放器向弹幕层暴露 `onVideoReady`、`children` 与 `controlSlot` 扩展点。
- 播放器不直接处理弹幕/历史业务，由页面或自定义 Hook 组合。

## 4. 前后端职责

| 职责 | 前端 | 后端 |
|---|---|---|
| 列表/搜索 | URL 状态同步、分页、骨架屏、空态、错误重试 | 动态 SQL 查询、分类校验、分页 |
| 详情 | 展示、404/错误态、播放器渲染 | 可见性校验、详情聚合 |
| 播放量 | 首次播放后上报一次 | 原子自增 |
| 处理状态 | 轮询、完成刷新、失败提示 | 状态查询 |
| 播放器 | 全部交互、进度记忆、快捷键、全屏 | 不参与 |
| 媒体传输 | 直连 MinIO | 不转发媒体流 |

## 5. 业务流程

```mermaid
flowchart TD
    A[首页/搜索页] -->|GET /api/videos| B[VideoController]
    B --> C[VideoServiceImpl.pageVideos]
    C --> D[VideoMapper.searchVideos]
    D --> E[(video / video_category)]

    A -->|点击视频| F[VideoDetailPage]
    F -->|GET /api/videos/{id}| G[VideoServiceImpl.getVideoDetail]
    G -->|COMPLETED| H[VideoPlayer 播放]
    G -->|404| I[查询 processing-status]
    I -->|PENDING/PROCESSING| J[3s 轮询]
    I -->|FAILED| K[失败提示]
    I -->|COMPLETED| H
    H -->|首次 play| L[POST /play 播放量 +1]
```

## 6. 数据结构

主要表：`video`、`video_category`。完整字段与索引见 [database.md](../database.md)。

- `video.processing_status` 决定是否可见与可播放。
- `video.category_id` 关联 `video_category.id`。
- `video.play_count` 冗余计数，原子自增。
- `video.user_id` 为投稿归属，个人主页投稿列表依赖该字段。
- `video.up_name` 为发布时复制的展示名，属于冗余字段，修改昵称不会自动回写。

## 7. API 接口

| 方法 | 路径 | 鉴权 | 说明 |
|---|---|---|---|
| GET | `/api/videos` | 公开 | 列表/搜索/分类/排序 |
| GET | `/api/videos/{id}` | 公开 | 详情 |
| POST | `/api/videos/{id}/play` | 公开 | 播放量 +1 |
| GET | `/api/videos/{id}/processing-status` | 公开 | 处理状态 |
| GET | `/api/video-categories` | 公开 | 分类字典 |

完整参数与响应见 [api.md](../api.md) §3.3。

## 8. 代码入口

| 层 | 文件 |
|---|---|
| Controller | `backend/src/main/java/com/example/backend/controller/VideoController.java`、`VideoCategoryController.java` |
| Service | `service/VideoService.java`、`service/impl/VideoServiceImpl.java`、`service/impl/VideoCategoryServiceImpl.java` |
| 数据 | `mapper/VideoMapper.java`、`mapper/VideoCategoryMapper.java`、`resources/mapper/VideoMapper.xml`、`VideoCategoryMapper.xml` |
| VO | `vo/VideoListItemVO.java`、`VideoDetailVO.java`、`VideoProcessingStatusVO.java`、`PlayCountVO.java`、`VideoCategoryVO.java` |
| 前端页面 | `frontend/src/pages/HomePage.tsx`、`SearchPage.tsx`、`VideoDetailPage.tsx` |
| 前端组件 | `frontend/src/components/video/VideoCard.tsx`、`VideoGridSkeleton.tsx`、`CategoryNav.tsx`、`VideoPlayer.tsx`、`components/layout/SearchBar.tsx` |
| 前端逻辑 | `frontend/src/lib/player-actions.ts`、`player-progress.ts`、`player-shortcuts.ts`、`player-status.ts`、`play-count.ts`、`search-state.ts`、`format.ts` |

## 9. 模块依赖

- 依赖账号模块：无（浏览公开），但个人主页投稿列表依赖 `video.user_id`。
- 依赖投稿与媒体模块：只有处理完成的视频才可播放。
- 被互动、弹幕、历史、通知模块依赖：这些模块都以 `video` 存在且 `COMPLETED` 为前提。
- 搜索结果的 UP 主入口依赖个人主页。

## 10. 当前限制

- 无热门视频、推荐算法、热门搜索、搜索历史；`recommend` 是时间排序占位。
- LIKE 搜索在大数据量下是性能瓶颈，无全文检索、拼音搜索。
- 播放量无服务端去重，可被刷量。
- 播放器没有通用播放时间订阅 API，只有弹幕层使用的扩展点。
- 单 chunk 体积较大，构建有 `>500 kB` 提示。
- 无视频分享、视频举报、稍后再看、播放列表。

## 11. 改造注意事项

- 修改视频可见性规则（`COMPLETED`）必须同步列表、详情、搜索、收藏、历史、弹幕、投稿列表与播放量接口。
- 修改播放器需同时检查弹幕层、历史同步、播放量守卫与移动端布局。
- 更换视频地址结构（多码率/HLS）会影响 `video.video_url`、处理产物、播放器与搜索/投稿展示。
- 修改搜索排序或关键词范围需同步索引评估与 `VideoMapper.xml`。
- 删除或改名 `VideoPlayer` 的扩展点（`onVideoReady`、`children`、`controlSlot`）会破坏弹幕与历史集成。
