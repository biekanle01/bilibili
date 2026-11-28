# MVP 视频浏览与播放 — 功能验收文档

| 项目 | 内容 |
|---|---|
| 文档版本 | v1.0 |
| 生成日期 | 2026-11-28 |
| 对应需求 | [prd-mvp-video-browse-play.md](./prd-mvp-video-browse-play.md) |
| 验收人 | 用户（必填） |
| 验收结论 | 待验收 |

> 本文档只提供验收清单与判定标准。Agent 不替用户下结论，功能是否通过以本清单逐项执行结果为准。

## 1. 验收范围

- 后端为主：数据库 → 后端接口 → 返回数据 完整链路。
- 前端：首页列表、详情页、播放量自增、异常与空状态、404 页面。
- 不在本次范围：用户体系、弹幕、评论、搜索、上传。

## 2. 验收环境与前置检查

| 编号 | 检查项 | 操作方式 | 预期结果 | 结果 |
|---|---|---|---|---|
| ENV-01 | MySQL 容器运行 | Docker 工具查看容器 | `bilibili-mysql` 状态为运行中，宿主端口 3306 | ☐ 通过 ☐ 不通过 |
| ENV-02 | 后端服务启动 | IDEA Run Configuration「Backend」 | 8080 端口监听，启动日志无异常 | ☐ 通过 ☐ 不通过 |
| ENV-03 | 前端服务启动 | IDEA Run Configuration「Frontend Dev」 | 5173 端口监听，浏览器可打开 | ☐ 通过 ☐ 不通过 |
| ENV-04 | 数据库连接 | IDEA Database 面板 `bilibili@localhost` | 可连接，`bilibili` schema 可展开 | ☐ 通过 ☐ 不通过 |
| ENV-05 | 接口请求入口 | 打开 `http/backend-api.http` | 第 6、9、12、15、18、21 行均出现可运行的 ▶ 图标 | ☐ 通过 ☐ 不通过 |

> 接口验证统一使用 `http/backend-api.http` + IDEA HTTP Client（点击请求行左侧 ▶）。响应内容显示在 IDE 的 Run 窗口，需人工核对。

## 3. 后端验收项（核心）

### BE-01 视频列表分页（第 1 页）

- 请求：`GET http://localhost:8080/api/videos?page=1&size=8`（.http 第 6 行）
- 预期：
  - HTTP 200；`code=0`，`message="ok"`
  - `data.page=1`、`data.size=8`、`data.total=12`、`data.hasMore=true`
  - `data.list` 长度为 8
  - 列表项字段齐全：`id`（字符串）、`title`、`coverUrl`、`durationSec`、`playCount`、`upName`、`createdAt`
- 判定：☐ 通过 ☐ 不通过

### BE-02 视频列表分页（第 2 页）

- 请求：`GET http://localhost:8080/api/videos?page=2&size=8`（.http 第 9 行）
- 预期：HTTP 200；`data.list` 长度为 4；`data.total=12`；`data.hasMore=false`
- 判定：☐ 通过 ☐ 不通过

### BE-03 视频详情

- 请求：`GET http://localhost:8080/api/videos/1`（.http 第 12 行）
- 预期：
  - HTTP 200；`code=0`
  - 与列表项相比额外包含 `videoUrl`、`description`
  - `id` 为字符串 `"1"`，`title`、`playCount` 与数据库一致
- 判定：☐ 通过 ☐ 不通过

### BE-04 播放量自增与三方一致性

1. 记录当前值：详情接口 `data.playCount`，或数据库 `SELECT play_count FROM video WHERE id = 1;`
2. 请求：`POST http://localhost:8080/api/videos/1/play`（.http 第 15 行）
3. 预期：HTTP 200；`code=0`；`data.playCount = 原值 + 1`
4. 再次请求详情接口，预期 `playCount` 为新值
5. 数据库中 `play_count` 与新值一致

- 判定：☐ 通过 ☐ 不通过

### BE-05 分页参数校验失败

- 请求：`GET http://localhost:8080/api/videos?page=0&size=8`（.http 第 18 行）
- 预期：HTTP 400；`code=40001`；`message` 包含 `page: page 最小为 1`；`data=null`
- 附加：`size=51` 预期 `message` 包含 `size: size 最大为 50`
- 判定：☐ 通过 ☐ 不通过

### BE-06 视频不存在

- 请求：`GET http://localhost:8080/api/videos/999999`（.http 第 21 行）
- 预期：HTTP 404；`code=40401`；`message="资源不存在"`；`data=null`
- 判定：☐ 通过 ☐ 不通过

### BE-07 非法路径参数

- 请求：`GET http://localhost:8080/api/videos/0`（可在 .http 中追加后执行）
- 预期：HTTP 400；`code=40001`；`message` 为参数校验提示；`data=null`
- 判定：☐ 通过 ☐ 不通过

### BE-08 统一响应结构

- 核对 BE-01 至 BE-07：
  - 成功响应固定为 `{ code, message, data }`，`code=0`，`message="ok"`
  - 失败响应 `code` 为 `40001` / `40401` / `50000` 之一，`message` 非空，`data=null`
- 判定：☐ 通过 ☐ 不通过

## 4. 数据库链路核对

使用 IDEA Database 面板对 `bilibili@localhost` 执行以下只读 SQL：

```sql
-- DB-01 有效视频总数，应与列表接口 total 一致
SELECT COUNT(*) AS total
FROM bilibili.video
WHERE is_deleted = 0;

-- DB-02 列表数据与排序（created_at DESC, id DESC），应与接口 list 顺序一致
SELECT id, title, duration_sec, play_count, up_name, is_deleted
FROM bilibili.video
WHERE is_deleted = 0
ORDER BY created_at DESC, id DESC
LIMIT 12;

-- DB-03 详情与播放量核对，应与详情接口一致
SELECT id, title, video_url, play_count
FROM bilibili.video
WHERE id = 1;
```

| 编号 | 验收项 | 预期结果 | 结果 |
|---|---|---|---|
| DB-01 | 种子数据总量 | `total = 12` | ☐ 通过 ☐ 不通过 |
| DB-02 | 列表顺序与字段 | 12 条记录，字段值与接口返回一致 | ☐ 通过 ☐ 不通过 |
| DB-03 | 详情与播放量 | `id=1` 的 `play_count` 与详情接口一致（文档生成时为 128603，验收时以实际值为准） | ☐ 通过 ☐ 不通过 |
| DB-04 | 表结构 | `video` 表包含 `id/title/cover_url/video_url/duration_sec/play_count/up_name/description/created_at/is_deleted` 字段，存在索引 `idx_video_list` | ☐ 通过 ☐ 不通过 |
| DB-05 | 逻辑删除字段 | 列表接口只返回 `is_deleted=0` 的数据（可选：临时将某条置 1 后验证，验证后还原） | ☐ 通过 ☐ 不通过 |

## 5. 前端验收项

| 编号 | 验收项 | 操作步骤 | 预期结果 | 结果 |
|---|---|---|---|---|
| FE-01 | 首页列表 | 打开 `http://localhost:5173/` | 显示 12 张视频卡片，标题右侧显示“共 12 个视频”，无控制台报错 | ☐ 通过 ☐ 不通过 |
| FE-02 | 卡片信息与样式 | 观察任意卡片 | 展示封面、标题、UP 主、播放量、时长；所有 UI 为直角，无圆角 | ☐ 通过 ☐ 不通过 |
| FE-03 | 分页行为 | 观察首页底部 | 当前总量 12、每页 12，仅 1 页，分页条不显示（属预期）；当总数大于 12 时应出现分页并可切换（可通过临时新增第 13 条数据验证，验证后删除） | ☐ 通过 ☐ 不通过 |
| FE-04 | 卡片跳转详情 | 点击第 1 张卡片 | 跳转 `/video/1`，地址与页面内容对应 | ☐ 通过 ☐ 不通过 |
| FE-05 | 详情页信息 | 打开 `/video/1` | 展示标题、UP 主、播放量、发布时间、简介、右侧时长/播放量栏，可返回首页 | ☐ 通过 ☐ 不通过 |
| FE-06 | 播放触发播放量自增 | 在详情页点击播放，等待请求完成 | 仅触发一次 `POST /api/videos/1/play`；页面播放量与数据库 `play_count` 同步 +1 | ☐ 通过 ☐ 不通过 |
| FE-07 | 视频加载失败兜底 | 观察播放器（种子源可能返回 403） | 播放器区域显示“视频加载失败，请稍后重试”，页面其余内容正常 | ☐ 通过 ☐ 不通过 |
| FE-08 | 详情不存在 | 打开 `http://localhost:5173/video/999999` | 显示“视频不存在或已删除”及“返回首页”按钮 | ☐ 通过 ☐ 不通过 |
| FE-09 | 路由不存在 | 打开 `http://localhost:5173/not-exist` | 显示 404 页面 | ☐ 通过 ☐ 不通过 |
| FE-10 | 列表加载失败与重试 | 停止后端「Backend」后刷新首页 | 显示“视频列表加载失败”与“重试”；恢复后端后点击重试可正常加载 | ☐ 通过 ☐ 不通过 |
| FE-11 | 加载骨架屏 | 刷新首页观察首屏 | 数据返回前显示骨架屏，无布局跳动 | ☐ 通过 ☐ 不通过 |
| FE-12 | 详情加载骨架屏 | 打开 `/video/1` 观察首屏 | 视频区与标题区显示骨架占位 | ☐ 通过 ☐ 不通过 |

## 6. 已知问题与验收风险

1. **种子视频源不可达**：`video_url` 指向 `storage.googleapis.com`，浏览器实测可能返回 403 并提示“视频加载失败”。FE-06 的播放量自增不受影响（`onPlay` 触发），但“视频可正常播放”该项应单独判定，需替换为可访问的 MP4 后再复验。
2. **封面依赖外网**：`picsum.photos` 在受限网络下可能加载失败，属资源问题而非功能缺陷。
3. **播放量会持续增长**：每次播放或验收调用都会 +1，属正常行为，核对时以调用前后差值为准。
4. **HTTP 响应查看**：IDEA HTTP Client 的响应只在 IDE Run 窗口展示，无法由 Agent 读取，需人工核对状态码与响应体。

## 7. 验收结论

| 项目 | 结论 |
|---|---|
| 后端（数据库 → 接口 → 返回数据） | ☐ 通过 ☐ 不通过 |
| 前端（列表/详情/异常/404） | ☐ 通过 ☐ 不通过 |
| 视频播放能力 | ☐ 通过 ☐ 不通过 ☐ 暂缓（依赖视频源替换） |

**遗留问题记录：**

```text
（由验收人填写）
```

| 角色 | 姓名 | 日期 |
|---|---|---|
| 验收人 | | |
| 开发（Agent 交接） | Trae Agent | 2026-11-28 |

## 8. 附录：验收入口速查

| 用途 | 入口 |
|---|---|
| 后端服务 | IDEA Run Configuration「Backend」 |
| 前端服务 | IDEA Run Configuration「Frontend Dev」 |
| 列表第 1 页 | `http/backend-api.http` 第 6 行 |
| 列表第 2 页 | `http/backend-api.http` 第 9 行 |
| 视频详情 | `http/backend-api.http` 第 12 行 |
| 播放量自增 | `http/backend-api.http` 第 15 行 |
| 参数校验失败 | `http/backend-api.http` 第 18 行 |
| 视频不存在 | `http/backend-api.http` 第 21 行 |
| 数据库 | IDEA Database `bilibili@localhost`（schema：`bilibili`） |
