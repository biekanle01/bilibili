# 阶段八：观看历史与继续观看（F-14）

> 信息源标注：【原始设计】= Git 历史可证；【实际实现】= 当前代码；【事后分析】= 推断。
> **F-14 原始设计资料缺失，根据当前代码反向还原。**

## 1. 阶段基本信息

| 项目 | 内容 |
|---|---|
| 阶段编号 | 阶段八 |
| 阶段名称 | 观看历史与继续观看 |
| 涉及功能 | F-14（服务端观看历史、跨设备续播、历史页管理；匿名本地续播） |
| 开发时间 | 2026-11-29 04:36（`cbe4979`）；合并 04:46（`70e3879`） |
| 当前状态 | 已实现 |
| 关联 Git Commit | `cbe4979`（36 文件 +2665）；`70e3879`（merge） |
| 关联数据库迁移 | `V13__create_video_watch_history_table.sql` |
| 关联技术文档 | [implemented-features.md](../../../implemented-features.md) §20 |

## 2. 阶段目标与业务背景

- 登录用户换设备/换浏览器后仍能"继续观看"，并管理观看历史（查看/删除/清空）。
- 与 F-12 进度记忆的分工：F-12 `player-progress.ts` 是**本机**续播（匿名也生效）；F-14 是**服务端跨设备**历史。两者叠加而非替代。
- 依赖：阶段二鉴权、阶段六播放器进度事件与 COMPLETED 门槛、阶段三 upsert 幂等范式。
- 为后续提供：用户行为数据基础（未来推荐/统计的输入）。

## 3. 原始设计方案【原始设计资料缺失，根据当前代码反向还原】

无 PRD。还原的设计意图（推断）：

- 每用户每视频一条记录（唯一键），upsert 更新进度——复用点赞/收藏范式。
- 登录用户服务端为准；**匿名不做独立历史存储**，直接沿用 F-12 本地进度记忆；登录时**不迁移**匿名本地记录到服务端（implemented-features §20 明确非目标）。
- 续播来源优先级：登录→服务端历史；服务端失败→降级本地；服务端明确无记录→从 0 开始（不用本地旧进度覆盖）。
- 上报节流（12s）+ 暂停/卸载 flush，避免高频写。

## 4. 实际技术实现【实际实现】

### 4.1 后端

| 组件 | 职责 |
|---|---|
| `WatchHistoryController` | `POST /api/videos/{videoId}/history`（登录，`UpdateWatchHistoryRequest{progressSeconds,durationSeconds}`）；`GET /api/users/me/history`（分页）；`GET /api/users/me/history/{videoId}`（单条续播查询）；`DELETE /api/users/me/history/{videoId}`；`DELETE /api/users/me/history`（清空） |
| `VideoWatchHistoryServiceImpl` | `saveProgress`（`@Transactional`，upsert）、`pageHistory`、`getHistory`、`deleteHistory`、`clearHistory`（均 `@Transactional` 写） |
| `VideoWatchHistoryMapper.xml` | `upsertProgress`（INSERT ON DUPLICATE KEY UPDATE 进度/时长/last_watched_at/复活）、`softDeleteOne`、`softDeleteAll`、`selectHistoryDetail`/`selectHistoryPage`（JOIN video 取卡片字段） |

### 4.2 前端

| 组件 | 职责 |
|---|---|
| `hooks/useWatchHistorySync.ts` | 仅 `status==='AUTHENTICATED'` 启用；查询单条历史→`resolveResumePlan`；`reportProgress` 节流上报；暂停/卸载 `flush()` |
| `lib/watch-history-sync.ts` | `WATCH_HISTORY_SYNC_INTERVAL_MS=12_000`、`WATCH_HISTORY_MIN_PROGRESS_SECONDS=1`；节流同步器工厂 |
| `lib/watch-history-resume.ts` | `resolveResumePlan`（anonymous/loading/success/error 四态决策）、`resolveServerProgressPosition`（进度收敛到时长 + `getResumePosition` 阈值判断）、`ANONYMOUS_RESUME`（fallbackToLocal=true） |
| `lib/watch-history-state.ts` | `HISTORY_PAGE_SIZE=10`、`historyLoginPath`、`removeHistoryItemFromPage`/`clearHistoryPage`（删除/清空后本地缓存即时更新） |
| `pages/HistoryPage.tsx`（`/history`） | 登录才可访问（匿名 `navigate(historyLoginPath)` 回跳）；分页、删除、清空 |
| `VideoDetailPage.tsx` / `VideoPlayer.tsx` | 续播提示与应用；进度事件接入上报 |

### 4.3 数据库（V13）`video_watch_history`

`user_id`、`video_id`、`progress_seconds INT`、`duration_seconds INT`、`last_watched_at DATETIME`、`is_deleted`；`uk_watch_history_user_video(user_id,video_id)`、`idx_watch_history_user_last(user_id,is_deleted,last_watched_at DESC,id DESC)`。

## 5. 核心业务流程

### 5.1 续播来源决策（实际代码）

```mermaid
flowchart TD
    A[打开详情页] --> B{已登录?}
    B -->|否| C[ANONYMOUS_RESUME<br/>用 F-12 本地进度记忆]
    B -->|是| D[GET /users/me/history/videoId]
    D -->|loading| E[等待,不恢复]
    D -->|error| F[降级本地进度]
    D -->|success 无记录| G[从 0 开始,不用本地]
    D -->|success 有记录| H[resolveServerProgressPosition<br/>收敛到时长+阈值判断]
    H --> I[应用续播位置]
```

### 5.2 进度上报

```mermaid
sequenceDiagram
    participant P as VideoPlayer 事件
    participant S as useWatchHistorySync
    participant BE as POST /videos/{id}/history
    participant DB as video_watch_history
    P->>S: timeupdate(节流 12s, ≥1s)
    S->>BE: {progressSeconds,durationSeconds}
    BE->>DB: upsertProgress(唯一键复活)
    P->>S: pause/unmount
    S->>BE: flush() 立即上报
```

## 6. 关键设计决策与技术选型

| 决策 | 依据 | 性质 |
|---|---|---|
| 服务端历史 + 本地进度双轨 | resume 代码注释明确 | 无 PRD，【事后分析】还原；分工清晰 |
| 匿名不迁移到服务端 | implemented-features §20 非目标 | 【实际实现】文档确认 |
| upsert 唯一键幂等 | V13 + Mapper | 复用阶段三范式 |
| 12s 节流 + flush | watch-history-sync.ts | 【事后分析】平衡实时性与写压力 |
| 服务端无记录不回填本地 | resolveResumePlan | 【事后分析】防止跨设备进度污染 |
| 历史页登录门槛 | HistoryPage 重定向 | 【实际实现】 |

## 7. 原始设计与实际实现的差异

| 对比项目 | 原始设计 | 实际实现 | 差异原因 |
|---|---|---|---|
| 全部细节 | 无原始资料 | 以代码为准 | 原始设计资料缺失 |
| "匿名本地记录"表述 | implemented-features §20 概述 | 匿名续播实际复用 F-12 player-progress，无独立匿名历史表/存储 | 表述需精确化：匿名只有续播记忆，没有可管理的历史列表 |

## 8. 当前架构限制与技术债务

**已确认：**

1. 匿名无历史列表：未登录无法查看/管理历史（产品取舍）。
2. 登录不合并匿名进度：登录前看的进度不会进服务端（明确非目标，未来做合并需冲突策略）。
3. 历史上报 401 不在前端清理白名单（同弹幕）。
4. 无观看完成/时长统计：只存最后进度，不做累计观看时长（未来推荐需扩展）。
5. 历史 JOIN video：视频删除后历史记录展示依赖 SQL 过滤（selectHistoryPage 含 video 可见性条件）。

**潜在风险（未验证）：**

- 12s 节流 + 多标签页同视频：upsert  last_watched_at 互相覆盖，进度可能回退（无版本号/单调约束）。
- 高频 flush（频繁暂停）下写放大。

## 9. 后续升级与改造指南

**先读文件：**

1. `hooks/useWatchHistorySync.ts` + `lib/watch-history-resume.ts` —— 续播决策核心。
2. `lib/watch-history-sync.ts`、`lib/watch-history-state.ts`。
3. `service/impl/VideoWatchHistoryServiceImpl.java` + `resources/mapper/VideoWatchHistoryMapper.xml`。
4. `pages/HistoryPage.tsx`、`VideoDetailPage.tsx` 集成点。

**影响面：**

- 改进度上报频率/字段 → 播放器事件接入、服务端校验、V13 表结构（新迁移）。
- 做匿名→登录合并 → 需定义冲突策略（取最大进度/最近时间），改 resume 决策与登录流程。
- 加累计观看时长 → 新字段/新表 + 统计算法。
- 历史推荐 → 消费本表，注意 last_watched_at 索引方向。

**升级前重点验证：** 登录续播跨设备、匿名本地续播、服务端失败降级、删除/清空缓存即时更新、多标签页进度、未登录历史页回跳。

## 10. 关联关系

- 前置：阶段二（鉴权）、阶段六（播放器/进度记忆）、阶段三（upsert 范式）。
- 为后续提供：用户行为数据。
- 直接耦合：F-12 player-progress（匿名轨）、VideoPlayer 事件、`auth-state.ts` 白名单（待补）。
- 修改必须同步考虑：动 resume 决策必须回归匿名/登录/失败/无记录四态。

## 11. 验证与测试情况

| 测试 | 覆盖 |
|---|---|
| `VideoWatchHistoryServiceImplTest`、`WatchHistoryControllerTest` | upsert/分页/删除/清空/401/404 |
| 前端 `watch-history-resume.test.ts`、`watch-history-state.test.ts`、`watch-history-sync.test.ts` | 四态决策、进度收敛、缓存更新、节流 |

- 历史结果见 implemented-features §20.4（本次未重新执行）。
- 未覆盖：多标签页竞态、真实跨设备集成。
- 人工验收：换浏览器登录续播、匿名续播、历史删除/清空、进度提示 UI。