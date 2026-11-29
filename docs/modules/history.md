# 观看历史模块

## 1. 模块职责

观看历史模块负责“继续观看”与历史管理：

- 登录用户观看进度的服务端记录与更新。
- 历史列表分页展示、单条删除、全部清空。
- 播放器续播位置恢复。
- 匿名用户沿用浏览器本地进度记忆。
- 登录/服务端失败时降级到本地进度，不阻塞播放。

不包含：推荐算法、观看统计、多设备实时同步、稍后再看。

## 2. 技术选型

| 技术 | 用途 |
|---|---|
| MyBatis-Plus + upsert | `video_watch_history` 幂等写入 |
| Spring 事务 | 单次进度更新 |
| TanStack Query | 历史查询与列表缓存 |
| localStorage | 匿名进度记忆（`bilibili:video-progress:`） |
| React Hook | `useWatchHistorySync` 数据层 |

## 3. 实现机制

### 3.1 双轨制

- **登录用户**：使用服务端 `video_watch_history`，跨设备恢复。
- **匿名用户**：不请求服务端历史接口，使用 `localStorage` 本地进度。
- **续播决策**：登录用户优先服务端；服务端请求失败降级本地；服务端明确无记录时从头播放，不把本地旧进度写回服务端。

### 3.2 服务端写入

- `POST /api/videos/{videoId}/history`，body `{progressSeconds,durationSeconds}`。
- `userId` 只从 JWT 获取，不接受客户端传入。
- 使用 `INSERT ... ON DUPLICATE KEY UPDATE`：
  - 首次创建保留 `created_at`。
  - 重复观看更新进度、时长与 `last_watched_at`。
  - 逻辑删除后再次观看恢复原记录。
- 视频必须存在且 `COMPLETED`，否则 404。
- `progressSeconds >= 0`、`durationSeconds > 0`；进度超过服务端视频时长时收敛到总时长。

### 3.3 前端同步

`useWatchHistorySync(videoId)`：

- 登录后才启用服务端查询与同步。
- 查询单条历史使用 `staleTime: Infinity`、`gcTime: 0`、失败不重试，避免阻塞播放。
- `watch-history-resume.ts` 的 `resolveResumePlan` 根据登录态、查询状态与历史记录决定续播位置。
- `watch-history-sync.ts` 负责节流、单飞与乱序保护：
  - 播放中每 12 秒同步一次。
  - 暂停、seek、播放结束、页面隐藏/离开时立即提交。
  - 同一时刻最多一个请求在途，在途期间只保留最新进度。
  - 请求失败静默忽略，不影响播放。
- 进度在视频元数据加载后按实际时长修正：小于 3 秒或距结尾不足 3 秒不恢复。
- 组件按 `videoId` 隔离状态，快速切换视频时旧请求只写旧视频。

### 3.4 历史页

- `/history` 仅登录可用；未登录跳登录并回跳。
- 展示封面、标题、UP 主、最后观看时间、进度条与继续观看入口。
- 支持分页、骨架屏、空态、错误重试。
- 单条删除与清空均需二次确认；成功后更新或失效 TanStack Query 缓存，清空后回到第 1 页。

### 3.5 隐私与隔离

- 所有查询、删除、清空都按 JWT 当前用户 `user_id` 隔离。
- 历史列表通过 `video` 联表过滤已删除、不可见或未完成视频。
- 响应不返回数据库实体，`id` 与 `videoId` 统一字符串。

## 4. 前后端职责

| 职责 | 前端 | 后端 |
|---|---|---|
| 进度恢复 | 登录态判断、续播决策、本地降级 | 提供单条历史 |
| 进度上报 | 节流、单飞、乱序保护、页面生命周期提交 | 参数校验、upsert、用户隔离 |
| 历史列表 | 分页、进度展示、删除/清空、缓存更新 | 分页查询、可见性过滤 |
| 匿名进度 | localStorage 读写与异常降级 | 不参与 |

## 5. 数据流

```mermaid
flowchart TD
    A[进入视频详情] --> B{已登录?}
    B -->|否| C[读取 localStorage 进度]
    B -->|是| D[GET /users/me/history/{videoId}]
    D -->|成功且有记录| E[服务端续播]
    D -->|成功无记录| F[从头播放]
    D -->|失败| C
    E --> G[播放]
    F --> G
    C --> G
    G -->|播放中每 12s / 暂停 / seek / 结束| H[POST /videos/{id}/history]
```

## 6. 数据结构

主要表：`video_watch_history`。

- `user_id`、`video_id`
- `progress_seconds`、`duration_seconds`
- `last_watched_at`、`created_at`、`updated_at`
- `is_deleted`
- UNIQUE `(user_id, video_id)`
- INDEX `(user_id, is_deleted, last_watched_at DESC, id DESC)`

完整定义见 [database.md](../database.md)。

## 7. API 接口

| 方法 | 路径 | 鉴权 | 说明 |
|---|---|---|---|
| POST | `/api/videos/{videoId}/history` | JWT | 上报/更新进度 |
| GET | `/api/users/me/history` | JWT | 历史分页 |
| GET | `/api/users/me/history/{videoId}` | JWT | 单条续播查询 |
| DELETE | `/api/users/me/history/{videoId}` | JWT | 删除单条 |
| DELETE | `/api/users/me/history` | JWT | 清空历史 |

完整参数见 [api.md](../api.md) §3.8。

## 8. 代码入口

| 层 | 文件 |
|---|---|
| Controller | `backend/src/main/java/com/example/backend/controller/WatchHistoryController.java` |
| Service | `service/VideoWatchHistoryService.java`、`service/impl/VideoWatchHistoryServiceImpl.java` |
| 数据 | `entity/VideoWatchHistory.java`、`mapper/VideoWatchHistoryMapper.java`、`resources/mapper/VideoWatchHistoryMapper.xml` |
| DTO/VO | `dto/UpdateWatchHistoryRequest.java`、`dto/WatchHistoryPageQuery.java`、`dto/WatchHistoryRow.java`、`vo/WatchHistoryItemVO.java` |
| 前端页面 | `frontend/src/pages/HistoryPage.tsx` |
| 前端 Hook | `frontend/src/hooks/useWatchHistorySync.ts` |
| 前端逻辑 | `frontend/src/lib/watch-history-resume.ts`、`watch-history-sync.ts`、`player-progress.ts` |

## 9. 模块依赖

- 依赖账号模块：登录态与 JWT 用户身份。
- 依赖视频模块：只有 `COMPLETED` 视频可记录与展示。
- 依赖播放器：播放时间、暂停/seek/结束事件与进度恢复。
- 与本地进度记忆共享 `player-progress`，但登录用户以服务端为准。

## 10. 当前限制

- 无批量删除、历史搜索、观看统计图表。
- 无推荐、多设备实时同步、未登录历史迁移。
- 匿名进度只存在当前浏览器。
- 历史上报 401 不在前端登录态清理白名单，可能出现登录态不一致。
- 多标签页同时观看同一视频时，本地进度可能互相覆盖。

## 11. 改造注意事项

- 修改续播规则需同步 `watch-history-resume.ts` 与 `player-progress.ts` 的边界条件（3 秒、结尾、超出时长）。
- 修改同步频率或触发时机需同步 `watch-history-sync.ts` 与播放器事件。
- 更换历史存储结构会影响 `video_watch_history` 唯一键、列表索引、upsert 与 API。
- 增加“稍后再看”可复用用户-视频关系范式，但不要直接改变现有历史语义。
- 不要修改已应用的 `V13` 迁移。
