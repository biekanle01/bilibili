# 阶段七：弹幕系统（F-13）

> 信息源标注：【原始设计】= 现存 PRD/计划可证；【实际实现】= 当前代码；【事后分析】= 推断。
> F-13 是**唯一在工作区保留完整 PRD 的后期功能**：`docs/prd/F-13-danmaku.md` + `docs/development-plan/next-iteration.md`（F-13 任务分解）。但 PRD 正文与最终实现存在多处差异（PRD 顶部"实现说明"已部分追认），本文档逐项记录。

## 1. 阶段基本信息

| 项目 | 内容 |
|---|---|
| 阶段编号 | 阶段七 |
| 阶段名称 | 弹幕系统 MVP |
| 涉及功能 | F-13（弹幕展示/发送/设置/删除/举报后端）；F-18（举报审核与最小角色，后补） |
| 开发时间 | 规划 2026-11-29 03:33（`e1d8abe`）；实现 04:06（`9df8f0d`）；合并 04:22（`b047627`）；F-18 实现 `fe3790c`、合并 `2506d18` |
| 当前状态 | 已实现（MVP）；举报审核由 F-18 补齐（MVP），完整运营后台未实现 |
| 关联 Git Commit | `e1d8abe`（roadmap + PRD + 计划）；`9df8f0d`（58 文件 +3648）；`414d872`（实现说明更新）；`2e676a5`（统一端口）；`613e67d`（弹幕开关图标/悬停修复）；`b047627`（合并）；`fe3790c`（F-18）；`2506d18`（F-18 合并） |
| 关联数据库迁移 | `V12__create_video_danmaku_tables.sql`；F-18 追加 `V17__add_danmaku_report_moderation.sql` |
| 关联技术文档 | [F-13 PRD](../../prd/F-13-danmaku.md)、[next-iteration.md](../../development-plan/next-iteration.md)、[implemented-features.md](../../../implemented-features.md) §19/§24、[F-18 实现说明](../../features/F-18-danmaku-moderation.md)、[F-18 架构补充](../F-18-admin-danmaku-moderation.md) |

## 2. 阶段目标与业务背景

- B 站类产品的核心实时互动：弹幕与播放时间绑定，营造"共同观看"感。
- 依赖阶段六：F-12 播放器集中了时间/状态/全屏容器，F-13 做加法扩展（children/controlSlot/onVideoReady），不重写播放器；F-11 COMPLETED 门槛决定弹幕可用性。
- 为后续提供：举报数据模型为 P1 审核后台预留；敏感词/频控模式可复用于评论审核。

## 3. 原始设计方案【原始设计】

### 3.1 PRD 核心决策（已确认）

- **不做 WebSocket/SSE/Redis/Kafka**：REST + 30s 时间窗分段加载（PRD §1.3、§4.4）。
- 时间模型：`time_offset_ms` 相对视频时间；左闭右开窗口；`video.currentTime` 为唯一时钟；seek 清空重加载、不补播（PRD §4）。
- 数据模型：`video_danmaku`（NORMAL/REJECTED 状态、8 色白名单、SCROLL/TOP/BOTTOM、SMALL/MEDIUM/LARGE）+ `video_danmaku_report`（唯一举报）（PRD §5）。
- 发送限制：1–100 码点、敏感词、最小间隔 1s、5 分钟 20 条、30s 重复内容拒绝（PRD §6.2）。
- 播放器最小加法扩展（PRD §7.2）：`children`（弹幕层）、`controlSlot`（开关/设置）、`onVideoReady`。
- 设置 localStorage `bilibili:danmaku-settings:v1`，损坏回退默认（PRD §7.4）。
- P1 清单：举报 UI、本人删除 UI、管理员角色/后台、类型过滤、精简模式（PRD §3.2）。落地情况：本人删除 UI 与类型过滤 MVP 已实现；管理员角色/后台由 F-18 实现 MVP；普通用户举报 UI 仍未实现。

### 3.2 早期计划（next-iteration.md，F-13-06）

规划**自研 rAF 渲染引擎** `lib/danmaku-engine.ts`（轨道分配、同屏上限、shownIds 去重）。PRD §7.3 也描述了自研引擎细节。

## 4. 实际技术实现【实际实现】

### 4.1 后端

| 组件 | 职责 |
|---|---|
| `DanmakuController` | `GET /api/videos/{videoId}/danmaku`（公开，fromMs/toMs/limit）、`POST`（登录）、`DELETE /api/danmaku/{danmakuId}`（本人）、`POST /api/danmaku/{danmakuId}/report`（登录） |
| `VideoDanmakuServiceImpl` | `pageDanmaku`（窗口≤60s、limit≤500、NORMAL+未删除、time ASC,id ASC、hasMore）；`createDanmaku`（`@Transactional`）；`deleteDanmaku`（`@Transactional`，非本人 40301）；`reportDanmaku`（`@Transactional`，重复 40904） |
| `VideoDanmakuMapper.xml` | `selectByTimeRange`、`selectLatestCreatedAt`（最小间隔）、`countByUserSince`（窗口总量）、`countDuplicate`（重复内容） |
| `app.danmaku` 配置 | max-content-length=100、min-interval-ms=1000、rate-window-seconds=300、max-per-window=20、duplicate-window-seconds=30、default-query-window-ms=30000、max-query-window-ms=60000、max-query-limit=500 |

发送校验链（`createDanmaku`）：视频可播（COMPLETED）→ content trim 1–100 码点 → 敏感词（40003）→ type/color/fontSize 枚举白名单 → `timeOffsetMs ∈ [0, durationSec*1000+1000]` → `enforceRateLimit`（间隔/窗口/重复，42901）→ insert（status=NORMAL）。

### 4.2 前端

| 组件 | 职责 |
|---|---|
| `lib/danmaku-renderer.ts` | **danmu.js@1.2.1 适配器**（`import DanmuModule from 'danmu.js'`）：封装初始化/emit/清空/模式开关；`applyMode('scroll'/'top'/'bottom')` 按设置与精简模式控制 |
| `components/video/DanmakuLayer.tsx` | 渲染在 VideoPlayer `children`（绝对定位、pointer-events-none）；seek/暂停/倍速由 danmu.js 与 video 时钟同步 |
| `components/video/DanmakuControls.tsx` | 渲染在 `controlSlot`：开关（`613e67d` 补图标/悬停）、设置入口、**我的弹幕列表+删除入口（MVP 已实现，PRD 原列 P1）** |
| `components/video/DanmakuSettingsPopover.tsx` | 设置面板（shadcn Popover + Switch/Slider）：开关/透明度/字号/区域/类型开关/精简模式 |
| `components/video/DanmakuComposer.tsx` | 播放器下方发送器：内容/颜色/类型/字号，未登录跳登录回跳 |
| `contexts/DanmakuSettingsContext.tsx` + `lib/danmaku-settings.ts` | 设置共享与持久化；字段 `enabled/opacity/area/fontSize/showScroll/showTop/showBottom/simplifiedMode`；`DANMAKU_WINDOW_MS=30_000`；`normalizeDanmakuSettings` 损坏回退 |
| `hooks/useDanmakuData.ts` | 当前窗口+预取下一窗口；发送成功写入对应窗口缓存；seek 切换窗口 |
| `lib/danmaku-convert.ts` | `toRenderableComment`（VO→DanmuComment，fontSize 枚举→18/25/36px）、`sortDanmaku`、`mergeDanmakuSegments`、`isOwnDanmaku` |
| shadcn 新增 | `switch`、`slider`、`popover`（CLI 安装） |

### 4.3 数据库（V12）

- `video_danmaku`：content VARCHAR(100)、time_offset_ms **BIGINT**、type/color/font_size/status VARCHAR、is_deleted；`idx_danmaku_video_time(video_id,status,is_deleted,time_offset_ms,id)`、`idx_danmaku_user_created(user_id,created_at)`。
- `video_danmaku_report`（V12 原始结构）：reason VARCHAR(100)、description VARCHAR(500)、status(PENDING/ACCEPTED/REJECTED)；`uk_danmaku_report_user(danmaku_id,reporter_user_id)`、`idx_danmaku_report_status(status,created_at,id)`、`idx_danmaku_report_danmaku(danmaku_id,status)`。

### 4.4 后端（F-18 增量）【实际实现】

| 组件 | 职责 |
|---|---|
| `app_user.role`（V17） | `USER`/`ADMIN`，默认 `USER`；注册固定写入 `USER`，不接受角色参数 |
| `JwtAuthenticationFilter` | 每次请求按 JWT `userId` 读库：授予 `ROLE_USER`，`ADMIN` 额外授予 `ROLE_ADMIN`；角色变更即时生效 |
| `SecurityConfig` | `/api/admin/**` 使用 `hasRole("ADMIN")`；`RestAccessDeniedHandler` 输出 40301 JSON |
| `AdminDanmakuReportController` | `GET /api/admin/danmaku-reports`、`GET /{id}`、`PUT /{id}/review` |
| `AdminDanmakuReportServiceImpl` | 校验 `result`/`note`；`status != PENDING` 或条件更新影响 0 行返回 `40905`；`APPROVED` 同事务逻辑删除弹幕 |
| `VideoDanmakuReportMapper.xml` | `selectReportPage`/`countReports` 一次 `LEFT JOIN` 弹幕、视频、举报人、审核人；`reviewReport` 带 `status='PENDING'` 条件 |
| `db/admin/grant-admin.sql` | 非 Flyway、应用不自动执行；按 `username_normalized` 提权，不建号、不含密码 |

> 说明：`video_danmaku_report` 的 `status` 注释由 V17 改为 `PENDING/APPROVED/REJECTED`；V12 原注释的 `ACCEPTED` 未被任何代码写入（`VideoDanmakuServiceImpl.reportDanmaku` 固定写 `PENDING`）。

### 4.5 前端（F-18 增量）【实际实现】

| 组件 | 职责 |
|---|---|
| `router/index.tsx` | `/admin/danmaku-reports`、`/admin/danmaku-reports/:id` 挂在 `AdminRouteGuard` 下 |
| `components/admin/AdminRouteGuard.tsx` | 未登录跳登录并回跳；非 `ADMIN` 显示"无权访问"；仅隐藏入口，最终以后端为准 |
| `pages/admin/AdminDanmakuReportsPage.tsx` | 状态筛选 + 关键词搜索 + 分页 + URL 状态同步；桌面 `Table`、移动卡片 |
| `pages/admin/AdminDanmakuReportDetailPage.tsx` | 举报/弹幕/视频/审核信息；`PENDING` 时填写 ≤500 字备注、`AlertDialog` 二次确认后提交 |
| `lib/admin-report-state.ts` | 角色识别、状态标签/徽标、分页与状态解析、查询参数、审核请求组装 |
| `layouts/RootLayout.tsx` | 用户菜单"举报审核"入口仅 `isAdminUser(user)` 时显示 |

新增 shadcn 组件：`alert-dialog`、`badge`、`field`、`label`、`separator`、`table`、`textarea`（CLI 安装）。

## 5. 核心业务流程

### 5.1 弹幕加载与渲染

```mermaid
sequenceDiagram
    participant V as video.currentTime
    participant H as useDanmakuData
    participant Q as TanStack Query
    participant BE as GET /videos/{id}/danmaku
    participant R as danmaku-renderer(danmu.js)
    V->>H: 播放时间推进
    H->>H: windowStart=floor(ms/30000)*30000
    H->>Q: 当前窗口+下一窗口(预取)
    Q->>BE: fromMs/toMs/limit=500
    BE-->>Q: DanmakuSegmentVO(list,hasMore)
    Q-->>H: 缓存(5min)
    H->>R: toRenderableComment → emit
    Note over R: seek→清空+加载目标窗口<br/>暂停→冻结；倍速→随时钟
```

### 5.2 发送与频控

```mermaid
flowchart TD
    A[DanmakuComposer 提交] --> B[POST /videos/id/danmaku Bearer]
    B --> C{视频 COMPLETED?}
    C -->|否| E404[40401]
    C --> D{content 1-100 码点?}
    D -->|否| E400[40001]
    D --> E{敏感词?}
    E -->|是| E40003[40003]
    E --> F{type/color/fontSize 白名单?}
    F -->|否| E400
    F --> G{timeOffsetMs ≤ duration+1s?}
    G -->|否| E400
    G --> H{间隔≥1s 且 窗口<20 且 30s无重复?}
    H -->|否| E429[42901]
    H --> I[INSERT NORMAL → 返回 VO]
    I --> J[前端写入对应窗口缓存]
```

### 5.3 举报审核（F-18）

```mermaid
flowchart TD
    A[管理员打开 /admin/danmaku-reports] --> B[GET /api/admin/danmaku-reports<br/>status/reason/keyword]
    B --> C{选择举报记录}
    C --> D[GET /api/admin/danmaku-reports/{id}]
    D --> E[填写备注 → 二次确认]
    E --> F[PUT /api/admin/danmaku-reports/{id}/review]
    F --> G{status = PENDING?}
    G -->|否| C409[40905]
    G -->|是| H[条件 UPDATE<br/>status/reviewer/reviewedAt/note]
    H -->|影响 0 行| C409
    H -->|APPROVED| I[同事务逻辑删除弹幕]
    H -->|REJECTED| J[保留弹幕]
    I --> K[返回刷新后的详情]
    J --> K
```

- 审核人 ID 来自 JWT，不在请求体中。
- 同一弹幕可有多条举报，各自独立审核；审核只更新当前举报记录，不删除历史举报。
- 弹幕删除复用 `VideoDanmakuMapper.deleteById`；已删除时幂等。

## 6. 关键设计决策与技术选型

| 决策 | 依据 | 性质 |
|---|---|---|
| REST 分段加载替代 WebSocket | PRD §1.3 明确 | 【原始设计】；推翻主 PRD 早期 WebSocket 设想 |
| **danmu.js 替代自研 rAF 引擎** | PRD 顶部实现说明 + danmaku-renderer.ts | **已确认的设计变更**：计划/PRD §7.3 为自研，落地用 MIT 库；变更动机无记录，【事后分析】推测为降低渲染引擎开发/维护成本 |
| 播放器最小加法扩展 | PRD §7.2 + VideoPlayer props | 【原始设计】已确认 |
| 8 色白名单/字号枚举 | PRD + 代码 | 【原始设计】 |
| 设置本地不同步 | PRD §7.4 | 【原始设计】 |
| 举报唯一约束+40904 | V12 + 代码 | PRD 原写"幂等"，实现为显式冲突码（差异） |
| 最小 RBAC（单列 role） | V17 + SecurityConfig + JwtAuthenticationFilter | 【事后整理】F-18 选择 `app_user.role` 单值而非角色表；角色每次请求读库，换取"撤权即时生效"，代价是每请求一次用户查询（已有） |
| 审核并发用条件 UPDATE | `reviewReport` SQL | 【事后整理】不引入版本字段/分布式锁；以 `status='PENDING'` 条件更新保证只审一次 |

## 7. 原始设计与实际实现的差异

| 对比项目 | 原始设计（PRD/计划） | 实际实现 | 差异原因 |
|---|---|---|---|
| 渲染引擎 | 自研 rAF（next-iteration F-13-06、PRD §7.3、文件 danmaku-engine.ts） | danmu.js@1.2.1 适配器（danmaku-renderer.ts） | PRD 顶部已追认；无变更过程记录 |
| 举报原因长度 | PRD §6.4：1–200 | 1–100（V12 VARCHAR(100)+校验） | 落地收紧，PRD 正文未改 |
| 重复举报 | PRD §6.4：幂等不新增 | 40904 DUPLICATE_REPORT | 语义改为显式冲突 |
| fontSize 响应 | PRD 示例数值 25 | 字符串枚举 SMALL/MEDIUM/LARGE，前端映射 px | 示例与实现不一致 |
| 类型过滤/精简模式 | PRD §3.2 列 P1 | MVP 已实现（showScroll/showTop/showBottom/simplifiedMode） | 范围扩大 |
| 本人删除 UI | PRD §3.2 列 P1 | MVP 已实现（DanmakuControls 列表+删除） | 范围扩大 |
| 举报 UI | P1 | 普通用户提交仍无 UI（仅接口与 hook）；管理员审核页由 F-18 补齐 | 用户侧与 PRD 一致，管理侧范围扩大 |
| time_offset_ms 类型 | PRD §4.1 写 INT | V12 BIGINT（PRD §5.2 DDL 也是 BIGINT） | PRD 内部不一致 |
| 状态命名 | next-iteration 计划 VISIBLE/HIDDEN | NORMAL/REJECTED | 计划→落地命名变化 |
| 管理员审核 | P1（需 app_user.role） | F-18 已实现（MVP）：`role` + `/api/admin/**` + 审核接口与页面 | P1 提前落地；状态枚举改为 `PENDING/APPROVED/REJECTED` |

## 8. 当前架构限制与技术债务

**已确认：**

1. ~~无管理员角色，举报只进不出~~ **已由 F-18 解决（MVP）**：`app_user.role` + `/api/admin/**` + 审核接口与后台页；仍无审计日志与完整运营后台。
2. ~~举报无 UI~~ **部分解决**：管理员审核页已提供；普通用户举报提交仍无入口（`useDanmakuData` 暴露 `reportDanmaku`，无组件调用）。
3. 弹幕发送 401 不在前端清理白名单：token 过期发送失败但登录态不刷新（阶段二已述）。
4. 单窗口 500 条截断（hasMore=true 不翻页）：高密度弹幕丢失展示（PRD 明确 MVP 取舍）。
5. 频控查 DB（selectLatestCreatedAt/countByUserSince/countDuplicate）：每次发送 3 次查询，无 Redis；高并发发送下 DB 压力（当前量级无问题）。
6. danmu.js 为第三方渲染黑盒：轨道/碰撞策略不可深度定制（换来自研成本降低）。
7. 管理员授权依赖手工 SQL（`grant-admin.sql`），无审计、无后台授权流程；角色为单值字段，扩展多角色需新表。
8. 举报审核列表 `reason` 精确匹配、`keyword` LIKE 多字段，数据量大后需评估索引与查询成本。

**潜在风险（未验证）：**

- 弹幕与播放器进度记忆/历史上报共享 video 事件，极端 seek 频率下窗口请求可能抖动（有缓存缓解）。
- 敏感词库为静态内置，无热更新。

## 9. 后续升级与改造指南

**先读文件：**

1. `service/impl/VideoDanmakuServiceImpl.java` + `resources/mapper/VideoDanmakuMapper.xml` —— 校验/频控/查询。
2. `frontend/src/lib/danmaku-renderer.ts` —— danmu.js 唯一集成点，换引擎只改这里。
3. `hooks/useDanmakuData.ts`、`lib/danmaku-settings.ts`、`lib/danmaku-convert.ts`。
4. `components/video/DanmakuLayer/Controls/Composer.tsx`、`VideoPlayer.tsx` 扩展点。
5. `docs/prd/F-13-danmaku.md`（注意正文与实现的差异以代码为准）。

**影响面：**

- 加管理员审核 → **已由 F-18 落地（V17）**：`app_user.role` + `SecurityConfig` `/api/admin/**` + 审核 API + 后台前端；影响阶段二鉴权，可作为后续治理扩展的模板。
- 加实时推送 → 推翻 REST 分段架构，需新 ADR；影响 useDanmakuData 与缓存策略。
- 改频控参数 → application.yaml `app.danmaku` 即可，无需迁移。
- 改弹幕表结构 → V18+ 迁移 + CodeGenerator + Orval（V1–V17 迁移脚本已定稿）。
- 关键词/用户屏蔽 → 新表 + 设置扩展 + renderer 过滤。

**升级前重点验证：** 播放/暂停/seek/倍速同步、开关/透明度/字号/区域/精简模式、发送频控与敏感词、本人删除、全屏与移动端、未登录回跳。

## 10. 关联关系

- 前置：阶段六（播放器扩展点/COMPLETED）、阶段二（鉴权/敏感词）、阶段四（shadcn/Orval）。
- 为后续提供：举报模型与审核闭环（F-18 已用）、最小角色模型、频控/敏感词范式。
- 直接耦合：VideoPlayer props；`SensitiveWordChecker`；`auth-state.ts`（待补白名单）；`SecurityConfig` 与 `JwtAuthenticationFilter`（F-18 起）。
- 修改必须同步考虑：动 VideoPlayer 扩展点必须回归弹幕层/控制槽/发送器；动角色过滤器必须回归 `/api/admin/**` 401/403 与普通接口。

## 11. 验证与测试情况

| 测试 | 覆盖 |
|---|---|
| `VideoDanmakuServiceImplTest`、`DanmakuControllerTest` | 窗口/校验/频控/敏感词/权限/401/403/404/429 |
| `AdminDanmakuReportServiceImplTest`（8）、`AdminDanmakuReportControllerTest`（6）、`AdminDanmakuReportSecurityTest`（5） | 参数校验、分页映射、404、40905、条件更新 0 行、APPROVED 删除弹幕、REJECTED 保留、401/403、非法结果 |
| `JwtAuthenticationFilterTest`、`AuthServiceImplTest` | 角色授予（USER/ADMIN）、注册固定 USER、登录携带角色 |
| 前端 `danmaku-convert.test.ts`、`danmaku-settings.test.ts`、`admin-report-state.test.ts`（6） | 转换/排序/合并/归属判断、设置规范化与损坏回退、管理员角色/状态/分页/查询参数/审核请求 |

- `master` 本轮实测：后端 358 用例 0 失败（BUILD SUCCESS）；前端 202 用例通过；`npm run build` 通过；`npm run lint` 0 error / 12 warning。
- 未覆盖：danmu.js DOM 渲染（Vitest node 环境，PRD §10.2 明确浏览器联调代替）；高并发频控竞态；管理员页面浏览器点击验收。
- 人工验收（PRD §10.3/implemented-features）：时间同步±200ms、seek 不堆积、倍速不错位、全屏/移动端布局、设置持久化；F-18 管理员入口/筛选/审核弹窗待补验收记录。