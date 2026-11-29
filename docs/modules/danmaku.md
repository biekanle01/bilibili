# 弹幕模块

## 1. 模块职责

弹幕模块负责视频播放过程中的弹幕展示与发送：

- 按视频时间窗口加载弹幕。
- 使用 danmu.js 在浏览器渲染滚动/顶部/底部弹幕。
- 发送弹幕（内容、颜色、类型、字号）。
- 弹幕显示开关、透明度、显示区域、字号、类型开关、简洁模式及持久化。
- 删除本人弹幕。
- 举报弹幕（举报审核见[内容治理模块](./moderation.md)）。

不包含：管理员审核后台（见内容治理）、视频播放器主体（见[视频模块](./video.md)）、WebSocket 实时推送。

## 2. 技术选型

| 技术 | 版本/位置 | 用途 |
|---|---|---|
| danmu.js | `^1.2.1` | 浏览器弹幕渲染引擎 |
| React 19 | `frontend/src/components/video/DanmakuLayer.tsx` | 弹幕覆盖层与生命周期 |
| TanStack Query | `frontend/src/hooks/useDanmakuData.ts` | 时间窗查询、预取、缓存、发送/删除后局部更新 |
| HTML5 `<video>` | `VideoPlayer` | 弹幕时钟来源 |
| localStorage | `frontend/src/lib/danmaku-settings.ts` | 用户弹幕设置持久化 |
| Spring MVC + MyBatis-Plus | `DanmakuController`、`VideoDanmakuServiceImpl` | 弹幕查询、发送校验、删除、举报 |

**未使用 DPlayer**。播放器是项目自定义的 `VideoPlayer`，danmu.js 以 `player: video` 方式挂接现有 `<video>` 元素，不创建第二个 video。

## 3. 前后端职责

| 职责 | 前端 | 后端 |
|---|---|---|
| 弹幕查询 | 计算时间窗口、预取下一窗口、合并去重、缓存 | 参数校验、窗口限制、只返回 `NORMAL` 且未删除弹幕 |
| 渲染 | danmu.js 适配、设置应用、播放/暂停/倍速同步、seek 重置 | — |
| 发送 | 组装请求、未登录跳登录、成功后立即渲染 | 内容/类型/颜色/字号校验、敏感词、频率与重复限制、落库 |
| 删除 | 本人弹幕删除入口、缓存移除 | 所有权校验、逻辑删除 |
| 举报 | `useDanmakuData` 暴露接口（当前无 UI 入口） | 记录举报、重复举报 409 |
| 审核 | 管理员后台 | 举报审核、成立时删除弹幕 |

## 4. 实现机制

### 4.1 数据加载：REST 分段，不是 WebSocket

- 后端只提供 REST：`GET /api/videos/{videoId}/danmaku?fromMs=&toMs=&limit=`。
- 前端以 **30 秒窗口** 查询：`DANMAKU_WINDOW_MS = 30_000`。
- 同时查询当前窗口与下一窗口，实现预取；窗口切换由 `video.currentTime` 驱动。
- 单次 `limit` 默认/上限由 `DANMAKU_QUERY_LIMIT` 控制，后端最大 500。
- TanStack Query 缓存：`staleTime` 与 `gcTime` 均为 5 分钟。
- 合并当前与下一窗口数据时按时间排序并去重。
- seek、切换视频时重置窗口与已加载集合，避免弹幕堆积或重复。

### 4.2 时间同步

- 弹幕位置字段为 `timeOffsetMs`，表示相对视频开始的毫秒数。
- 前端监听 `<video>` 的 `timeupdate`、`seeked`、`loadedmetadata`，读取 `video.currentTime` 计算当前窗口。
- danmu.js 以 `player: video` 直接读取视频时钟，不使用独立 wall clock。
- 播放/暂停调用 `engine.play()` / `engine.pause()`；倍速调用 `setPlayRate('scroll', rate)`。
- 视频结束、卸载、切换时销毁或清空引擎。

### 4.3 渲染适配

`frontend/src/lib/danmaku-renderer.ts` 封装 danmu.js：

- 兼容 danmu.js 的 UMD/CJS 导出（`default` / `DanmuJs`）。
- 初始化参数：容器、video、`area`、`channelSize`、`needResizeObserver`、`maxCommentsLength: 2000`、`dropStaleComments: true`、`interval: 1000`、`overlap: false`、`containerStyle.zIndex = '1'`。
- `sync(comments, reset)` 增量更新，`reset` 用于 seek。
- `send(comment)` 使本人新弹幕立即进入渲染队列。
- `updateSettings` 应用显示开关、透明度、显示区域、字号、滚动/顶部/底部开关、简洁模式。
- `destroy` 清理容器与引擎。

`DanmakuLayer` 将容器覆盖在视频画面上，`pointer-events-none`，层级低于播放器控制栏；全屏时随播放器进入全屏。

### 4.4 后端查询与写入

后端 `VideoDanmakuServiceImpl`：

- 查询：只返回 `status = NORMAL` 且未逻辑删除的弹幕，按 `time_offset_ms ASC, id ASC` 稳定排序；视频必须存在且 `processing_status = COMPLETED`。
- 窗口：默认 30 秒，最大 60 秒；单次最多 500 条。
- 发送：
  - 内容 trim 后 1–100 个 Unicode 码点，禁止换行、控制字符、纯空白。
  - 类型 `SCROLL` / `TOP` / `BOTTOM`；颜色仅允许预设 8 色；字号 `SMALL` / `MEDIUM` / `LARGE`。
  - 敏感词由 `SensitiveWordChecker` 校验。
  - 频率：同用户最小间隔 1 秒，5 分钟最多 20 条。
  - 重复：同用户同视频 30 秒内相同内容拒绝。
  - 失败返回 429 / `42901` 或 400 / `40003`。
- 删除：仅作者可逻辑删除。
- 举报：同一用户对同一弹幕仅一次，重复返回 409 / `40904`。

配置在 `application.yaml` 的 `app.danmaku.*`，对应 `config/DanmakuProperties.java`：

| 配置 | 默认值 |
|---|---|
| `DANMAKU_MAX_CONTENT_LENGTH` | 100 |
| `DANMAKU_MIN_INTERVAL_MS` | 1000 |
| `DANMAKU_RATE_WINDOW_SECONDS` | 300 |
| `DANMAKU_MAX_PER_WINDOW` | 20 |
| `DANMAKU_DUPLICATE_WINDOW_SECONDS` | 30 |
| `DANMAKU_DEFAULT_QUERY_WINDOW_MS` | 30000 |
| `DANMAKU_MAX_QUERY_WINDOW_MS` | 60000 |
| `DANMAKU_MAX_QUERY_LIMIT` | 500 |

### 4.5 设置持久化

- `frontend/src/lib/danmaku-settings.ts` 管理默认值与校验。
- 保存到 `localStorage`，Key 为 `bilibili:danmaku-settings:v1`。
- 数据损坏、字段非法或 localStorage 不可用时回退默认值。
- 设置通过 `DanmakuSettingsContext` 提供给弹幕层、控制栏与发送器。

### 4.6 举报入口（F-19）

- 入口在 `DanmakuControls` 的弹幕列表 Popover 中，每条其他人的弹幕右侧显示一个简洁的旗帜图标；自己的弹幕仍只显示删除按钮。
- 匿名用户点击举报时跳转登录页，`redirect` 指向当前视频路径；登录后回到原视频。
- 举报 Dialog 提供六类原因（色情低俗、暴力血腥、人身攻击、广告 spam、违法违规、其他）和可选补充说明（≤500 字）。
- 校验与错误映射在 `frontend/src/lib/danmaku-report.ts`：
  - 原因必选，原因 ≤100 字，补充说明 ≤500 字，空补充说明不提交。
  - `40101` 引导登录，`40301`/`40401`/`40904`/`42901` 分别给出明确提示。
- 提交期间禁用按钮并阻止关闭 Dialog，避免重复请求；成功后关闭 Dialog、显示短暂成功提示，并将该弹幕行标记为“已举报”。
- 举报成功不重新加载弹幕、不删除弹幕，不影响播放器与弹幕渲染。
- 复用 `useDanmakuData.reportDanmaku`（内部为 Orval 生成的 `useReportDanmaku`），举报人身份由 JWT 决定。

## 5. 业务流程

```mermaid
sequenceDiagram
    participant V as VideoPlayer
    participant H as useDanmakuData
    participant API as DanmakuController
    participant R as DanmakuRenderer
    participant D as danmu.js

    V->>H: timeupdate / seeked
    H->>H: 计算 30s 窗口
    H->>API: GET /danmaku?fromMs&toMs&limit
    API-->>H: DanmakuSegmentVO
    H->>R: sync(合并去重后的列表)
    R->>D: updateComments
    D->>V: 读取 currentTime 渲染

    Note over V,H: 用户发送
    H->>API: POST /danmaku
    API-->>H: DanmakuVO
    H->>R: send(DanmakuVO)
    R->>D: sendComment(realTime)
```

## 6. 数据结构

主要表：`video_danmaku`、`video_danmaku_report`。完整字段见 [database.md](../database.md)。

`video_danmaku` 关键字段：

- `video_id`、`user_id`
- `content VARCHAR(100)`
- `time_offset_ms BIGINT`
- `type`：`SCROLL` / `TOP` / `BOTTOM`
- `color`：`#RRGGBB`
- `font_size`：`SMALL` / `MEDIUM` / `LARGE`
- `status`：`NORMAL` / `REJECTED`
- `is_deleted`

`video_danmaku_report` 关键字段：

- `danmaku_id`、`reporter_user_id`
- `reason`、`description`
- `status`：`PENDING` / `APPROVED` / `REJECTED`
- `reviewer_user_id`、`reviewed_at`、`review_note`
- 唯一键 `(danmaku_id, reporter_user_id)`，无逻辑删除。

## 7. API 接口

| 方法 | 路径 | 鉴权 | 说明 |
|---|---|---|---|
| GET | `/api/videos/{videoId}/danmaku` | 公开 | 时间窗查询 |
| POST | `/api/videos/{videoId}/danmaku` | JWT | 发送弹幕 |
| DELETE | `/api/danmaku/{danmakuId}` | JWT | 删除本人弹幕 |
| POST | `/api/danmaku/{danmakuId}/report` | JWT | 举报弹幕 |

完整参数与错误码见 [api.md](../api.md) §3.7；管理员审核接口见 §3.12。

## 8. 代码入口

| 层 | 文件 |
|---|---|
| Controller | `backend/src/main/java/com/example/backend/controller/DanmakuController.java` |
| Service | `service/VideoDanmakuService.java`、`service/impl/VideoDanmakuServiceImpl.java`、`service/VideoDanmakuReportService.java`、`service/impl/VideoDanmakuReportServiceImpl.java` |
| 配置 | `config/DanmakuProperties.java`、`config/DanmakuConfig.java` |
| 数据 | `entity/VideoDanmaku.java`、`entity/VideoDanmakuReport.java`、`mapper/VideoDanmakuMapper.java`、`mapper/VideoDanmakuReportMapper.java`、`resources/mapper/VideoDanmakuMapper.xml`、`VideoDanmakuReportMapper.xml` |
| 枚举 | `common/DanmakuType.java`、`DanmakuStatus.java`、`DanmakuFontSize.java`、`DanmakuReportStatus.java` |
| 前端组件 | `frontend/src/components/video/DanmakuLayer.tsx`、`DanmakuControls.tsx`、`DanmakuComposer.tsx`、`DanmakuSettingsPopover.tsx`、`DanmakuReportDialog.tsx` |
| 前端数据 | `frontend/src/hooks/useDanmakuData.ts` |
| 前端渲染 | `frontend/src/lib/danmaku-renderer.ts`、`danmaku-convert.ts`、`danmaku-types.ts` |
| 前端设置 | `frontend/src/lib/danmaku-settings.ts`、`frontend/src/contexts/DanmakuSettingsContext.tsx` |
| 前端举报 | `frontend/src/lib/danmaku-report.ts` |
| 播放器集成 | `frontend/src/components/video/VideoPlayer.tsx` |

## 9. 模块依赖

- 依赖账号模块：发送、删除、举报需要 JWT；匿名只能查看。
- 依赖视频模块：只有 `COMPLETED` 视频可加载/发送弹幕；时间同步依赖 `VideoPlayer` 的 `<video>` 时钟与扩展点。
- 依赖播放器：`DanmakuLayer` 作为 `VideoPlayer` 的 children 覆盖层，全屏时随播放器。
- 被内容治理模块依赖：举报数据由管理员审核，成立时逻辑删除弹幕。
- 通知模块不参与弹幕业务。

## 10. 当前限制

- 使用 REST 窗口查询，没有 WebSocket/SSE 实时推送；新弹幕需要窗口刷新或发送者本地插入。
- 普通用户举报入口已由 F-19 补齐；举报成功只会在当前会话标记“已举报”，刷新后由后端 `40904` 兜底提示。
- 无弹幕点赞、搜索、图片/语音、屏蔽词、智能过滤。
- 无完整运营后台（全局检索、统计、审计）。
- `video_danmaku_report.status` 存在历史注释差异（`ACCEPTED` → `APPROVED`），历史数据是否含 `ACCEPTED` 待核实。
- 尚未完成 seek、倍速、全屏内弹幕、390px 移动端的全部浏览器点击验收。
- danmu.js 的 UMD/CJS 导出需要兼容层，升级库版本时需重新验证构造器解析。

## 11. 改造注意事项

- **更换弹幕库**：只需替换 `lib/danmaku-renderer.ts` 的适配层，但需保持 `sync`、`send`、`remove`、`clear`、`pause`、`play`、`setPlayRate`、`updateSettings`、`destroy` 接口，否则 `DanmakuLayer` 与 `VideoPlayer` 集成需同步修改。
- **改为 WebSocket**：需要新增后端推送通道、前端连接管理、断线重连、窗口与推送去重；现有 REST 查询仍可作为历史弹幕回填。会影响 `useDanmakuData`、`danmaku-renderer`、后端 `DanmakuController/Service`。
- 修改窗口大小需同步 `DANMAKU_WINDOW_MS`、后端 `default/max-query-window` 与缓存策略。
- 修改频率/重复/长度限制需同步 `DanmakuProperties`、`application.yaml` 与前端提示。
- 修改弹幕数据字段会影响 `danmaku-convert.ts`、`DanmakuVO`、数据库迁移与 OpenAPI 生成。
- 修改 `VideoPlayer` 的 `onVideoReady`、`children`、`controlSlot` 扩展点会破坏弹幕层。
- 不要直接修改已应用的 `V12`/`V17` 迁移；举报状态扩展需新增迁移。
