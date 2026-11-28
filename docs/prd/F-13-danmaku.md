# F-13 弹幕系统 PRD

> 状态：MVP 已实现（`feature/F-13-danmaku`，待合并）。
> 文档性质：产品需求与技术设计；已实现部分以实际代码为准。
> 基线：F-13 分支，包含 F-01～F-13 MVP。
> 目标迭代：下一轮。
>
> 实现说明：
>
> - 渲染引擎：`danmu.js@1.2.1`（MIT），仅使用公开 API。
> - 管理员审核、举报处理后台、举报 UI 仍为 P1；举报后端接口已实现。
> - 已通过单元测试与部分浏览器联调；完整人工验收项见 `docs/implemented-features.md`。

## 1. 背景与目标

### 1.1 背景

当前项目已经具备：

- 视频列表、详情、搜索、分类与播放量统计。
- 登录、评论、点赞、收藏、个人资料。
- 视频上传与后端转码处理。
- 自定义播放器：播放/暂停、进度、音量、全屏、倍速、进度记忆、快捷键和处理状态展示。

尚不具备 B 站类产品最核心的实时互动能力之一：弹幕。

F-12 已经把播放器的时间、播放状态和全屏容器集中在一个组件内，为弹幕时间同步提供了基础。F-13 应在此基础上增加弹幕，而不是重写播放器。

### 1.2 产品目标

- 用户在观看视频时可以实时看到与播放时间对应的弹幕。
- 登录用户可以发送弹幕，选择颜色、位置类型和字号。
- 用户可以控制弹幕开关、透明度、显示区域和字体大小，并在本机记住偏好。
- 弹幕不破坏现有播放器控制栏、全屏、快捷键和移动端体验。
- 通过长度、频率、重复内容、敏感词和纯文本渲染控制风险。
- 为后续“举报、审核、管理员处理”保留数据与接口扩展点，但不在 MVP 一次做完。

### 1.3 非目标

- 不做 WebSocket/SSE 实时推送；MVP 使用 REST + 分段加载。
- 不做 Redis、Kafka、消息队列、搜索引擎。
- 不做弹幕点赞、弹幕回复、弹幕搜索、弹幕屏蔽词、弹幕屏蔽用户。
- 不做管理员后台页面；MVP 只保留审核状态字段和举报数据模型。
- 不做跨设备同步弹幕设置；设置保存在浏览器本地。
- 不做 AI 内容审核、图片弹幕、语音弹幕、高级轨道编辑器。

## 2. 用户角色与场景

| 角色 | 场景 |
|---|---|
| 游客 | 观看视频时看到弹幕；可开关弹幕、调透明度/字号/区域；发送时跳转登录 |
| 登录用户 | 在指定播放时间发送弹幕；选择颜色和类型；发送受频率限制 |
| 视频作者/普通用户 | 删除自己的弹幕（P1 UI）；举报违规弹幕（P1） |
| 管理员（P1） | 查看举报、隐藏/删除违规弹幕 |

## 3. 功能范围

### 3.1 MVP 必须实现

| 编号 | 能力 | 说明 |
|---|---|---|
| FR-01 | 播放时展示弹幕 | 按视频时间显示滚动、顶部、底部弹幕 |
| FR-02 | 发送弹幕 | 登录用户在当前位置发送，服务端校验 |
| FR-03 | 弹幕开关 | 即时显示/隐藏，不暂停视频 |
| FR-04 | 透明度设置 | 0.2～1.0，作用于弹幕层 |
| FR-05 | 字体大小设置 | 小/中/大，映射 18/25/36 |
| FR-06 | 显示区域设置 | 25%/50%/75%/100% 高度 |
| FR-07 | 颜色选择 | 8 种预设颜色，服务端白名单校验 |
| FR-08 | 类型选择 | `SCROLL` / `TOP` / `BOTTOM` |
| FR-09 | 内容长度限制 | 1～100 个 Unicode 码点，纯文本单行 |
| FR-10 | 发送频率限制 | 用户级最小间隔 + 时间窗总量 |
| FR-11 | 重复内容限制 | 同用户同视频短时间内相同内容拒绝 |
| FR-12 | 基础屏蔽 | 复用敏感词库，命中直接拒绝；状态字段支持 `REJECTED` |
| FR-13 | 分段加载 | 按 30 秒时间窗加载，拖动后加载目标窗口 |
| FR-14 | 偏好记忆 | localStorage 保存开关/透明度/字号/区域，损坏时回退默认值 |
| FR-15 | 移动端与全屏 | 控制栏、设置面板、发送器在小屏与全屏下可用 |

### 3.2 P1 后续实现

| 能力 | 原因 |
|---|---|
| 举报弹幕 | 需要弹幕选择入口和举报管理流程 |
| 删除自己的弹幕 UI | 需要一个可操作的弹幕列表/管理入口 |
| 管理员删除/隐藏弹幕 | 当前 `app_user` 没有角色字段，需要先做管理员权限 |
| 举报处理后台 | 依赖管理员角色与后台入口 |
| 弹幕类型过滤（只看滚动/顶部） | 非核心，增加设置项 |
| 关键词屏蔽 | 需要用户自定义屏蔽词存储 |
| 弹幕密度限制/精简模式 | 大量弹幕场景优化 |

### 3.3 暂不实现

- 实时推送、房间、直播弹幕。
- 弹幕点赞/点踩、举报回复通知。
- 图片/表情弹幕、语音弹幕。
- 多语言/翻译弹幕。
- 弹幕创作者等级、颜色权限。

## 4. 弹幕时间模型

### 4.1 时间记录

- 数据库字段：`time_offset_ms INT NOT NULL`，表示相对视频开始的时间，单位毫秒。
- 发送时取值：`clamp(round(video.currentTime * 1000), 0, durationMs)`。
- 不使用服务器当前时间作为弹幕位置；服务器时间只用于 `created_at`。
- 查询窗口使用左闭右开：`time_offset_ms >= fromMs AND time_offset_ms < toMs`。
- 同一毫秒内多条弹幕按 `id ASC` 稳定排序。

### 4.2 播放、暂停、拖动、倍速

| 场景 | 处理方式 |
|---|---|
| 播放 | 启动 `requestAnimationFrame` 循环，每帧读取 `video.currentTime` 作为唯一时钟 |
| 暂停 | 停止循环，当前弹幕冻结在画面；不基于 wall clock 继续移动 |
| 继续播放 | 从暂停时的媒体时间继续，不补播暂停期间“应该出现”的弹幕 |
| 拖动进度条 | 清空当前活动弹幕、已展示 ID 集合和轨道占用；加载目标时间窗；不补播跳过的弹幕 |
| 快进/快退快捷键 | 与拖动相同处理 |
| 倍速切换 | 不改变计时器周期；位置由媒体时间计算，弹幕随视频速度同步加快/减慢 |
| 缓冲等待 | `currentTime` 停滞，弹幕自然冻结；恢复后继续 |
| 播放结束 | 清空弹幕层与已展示集合 |
| 重新播放 | 从 0 开始重新调度，允许再次显示同一批弹幕 |
| 切换视频 | 组件卸载重建，清空缓存外的一切状态 |

### 4.3 避免提前、延迟和重复

- 只有 `video.currentTime >= item.timeOffsetMs / 1000` 时才进入活动集合，不依赖 `setTimeout` 预估。
- 每帧计算 `elapsedMedia = currentTime - timeOffsetMs / 1000`，位置由 `elapsedMedia` 推导。
- 维护 `shownIds: Set<string>`，每条弹幕每轮播放最多展示一次。
- 检测到时间跳变（回退超过 0.5 秒或前进超过 2 秒）时视为 seek：
  - 清空活动项和 `shownIds`；
  - 重新加载目标窗口；
  - 跳过已经过去超过 0.5 秒的弹幕，避免“补课式”堆积。
- 切换倍速不重置 `shownIds`，避免同一弹幕重复出现。

### 4.4 分段加载

- 前端窗口大小：30 秒。
- 进入页面或播放到窗口末段时，加载当前窗口，并预取下一窗口。
- 缓存键：Orval 生成的 `['/videos/{videoId}/danmaku', params]`。
- 拖动到任意时间：立即请求目标窗口；在数据返回前该窗口不显示弹幕。
- 单窗口最多返回 500 条；超过时设置 `hasMore=true`，MVP 不继续翻页。
- TanStack Query 缓存 5 分钟；页面同一时刻只消费当前窗口与下一窗口，切换视频后不串数据。

## 5. 数据模型

### 5.1 迁移版本

- 已执行迁移版本：`V12__create_video_danmaku_tables.sql`。
- 必须遵守现有规范：`BIGINT` 主键、`snake_case`、`DATETIME`、`TINYINT` 逻辑删除、无外键、`utf8mb4`。

### 5.2 `video_danmaku`

| 字段 | 类型 | 约束/默认 | 说明 |
|---|---|---|---|
| `id` | BIGINT | PK, AUTO_INCREMENT | 弹幕 ID |
| `video_id` | BIGINT | NOT NULL | 视频 ID |
| `user_id` | BIGINT | NOT NULL | 发送用户 ID |
| `content` | VARCHAR(100) | NOT NULL | 纯文本，1～100 码点 |
| `time_offset_ms` | BIGINT | NOT NULL | 相对视频时间，毫秒 |
| `type` | VARCHAR(20) | NOT NULL DEFAULT 'SCROLL' | `SCROLL` / `TOP` / `BOTTOM` |
| `color` | VARCHAR(7) | NOT NULL DEFAULT '#FFFFFF' | `#RRGGBB`，服务端 8 色白名单 |
| `font_size` | VARCHAR(10) | NOT NULL DEFAULT 'MEDIUM' | `SMALL` / `MEDIUM` / `LARGE` |
| `status` | VARCHAR(20) | NOT NULL DEFAULT 'NORMAL' | `NORMAL` / `REJECTED` |
| `created_at` | DATETIME | NOT NULL DEFAULT CURRENT_TIMESTAMP | 发送时间 |
| `is_deleted` | TINYINT | NOT NULL DEFAULT 0 | 用户删除标记 |

索引：

```sql
PRIMARY KEY (id),
KEY idx_danmaku_video_time (video_id, status, is_deleted, time_offset_ms, id),
KEY idx_danmaku_user_created (user_id, created_at)
```

设计说明：

- `idx_danmaku_video_time` 覆盖“按视频 + 可见状态 + 时间范围”的主要查询。
- `idx_danmaku_user_created` 支持发送频率与重复内容检查。
- 不建立外键，保持与现有表一致，由业务层校验视频和用户。
- 不使用分表/分区；当前数据规模不需要。

示例 DDL（已通过 V12 执行）：

```sql
CREATE TABLE video_danmaku
(
    id             BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    video_id       BIGINT       NOT NULL COMMENT '视频 ID',
    user_id        BIGINT       NOT NULL COMMENT '发送用户 ID',
    content        VARCHAR(100) NOT NULL COMMENT '弹幕内容（纯文本）',
    time_offset_ms BIGINT       NOT NULL COMMENT '相对视频时间（毫秒）',
    type           VARCHAR(20)  NOT NULL DEFAULT 'SCROLL' COMMENT 'SCROLL/TOP/BOTTOM',
    color          VARCHAR(7)   NOT NULL DEFAULT '#FFFFFF' COMMENT '颜色 #RRGGBB',
    font_size      VARCHAR(10)  NOT NULL DEFAULT 'MEDIUM' COMMENT 'SMALL/MEDIUM/LARGE',
    status         VARCHAR(20)  NOT NULL DEFAULT 'NORMAL' COMMENT 'NORMAL/REJECTED',
    created_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    is_deleted     TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常，1 删除',
    PRIMARY KEY (id),
    KEY idx_danmaku_video_time (video_id, status, is_deleted, time_offset_ms, id),
    KEY idx_danmaku_user_created (user_id, created_at)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci COMMENT = '视频弹幕表';
```

### 5.3 `video_danmaku_report`

举报接口已实现，举报处理后台为 P1。

| 字段 | 类型 | 约束/默认 | 说明 |
|---|---|---|---|
| `id` | BIGINT | PK | 举报 ID |
| `danmaku_id` | BIGINT | NOT NULL | 被举报弹幕 |
| `reporter_user_id` | BIGINT | NOT NULL | 举报人 |
| `reason` | VARCHAR(100) | NOT NULL | 举报原因 |
| `description` | VARCHAR(500) | NULL | 补充说明 |
| `status` | VARCHAR(20) | NOT NULL DEFAULT 'PENDING' | `PENDING` / `ACCEPTED` / `REJECTED` |
| `created_at` | DATETIME | NOT NULL DEFAULT CURRENT_TIMESTAMP | 举报时间 |

索引：

```sql
UNIQUE KEY uk_danmaku_report_user (danmaku_id, reporter_user_id),
KEY idx_danmaku_report_status (status, created_at, id),
KEY idx_danmaku_report_danmaku (danmaku_id, status)
```

### 5.4 与现有表的关系

- `video_danmaku.video_id` → `video.id`，业务层校验视频存在且 `processing_status = 'COMPLETED'`。
- `video_danmaku.user_id` → `app_user.id`，不冗余昵称。
- 删除视频时不级联删除弹幕；查询弹幕前先校验视频可见性。

## 6. API 设计

### 6.1 获取时间窗口弹幕

```http
GET /api/videos/{videoId}/danmaku?fromMs=60000&toMs=90000&limit=500
```

- 鉴权：公开。
- 参数：

| 参数 | 类型 | 必填 | 约束 | 默认 |
|---|---|---|---|---|
| `fromMs` | int | 否 | ≥ 0 | 0 |
| `toMs` | int | 否 | > `fromMs`，窗口 ≤ 60000 | `fromMs + 30000` |
| `limit` | int | 否 | 1～500 | 500 |

- 行为：只返回 `status='NORMAL' AND is_deleted=0`，按 `time_offset_ms ASC, id ASC`。
- 视频不存在或未完成处理：404 / `40401`。
- 响应：

```json
{
  "code": 0,
  "message": "ok",
  "data": {
    "fromMs": 60000,
    "toMs": 90000,
    "hasMore": false,
    "list": [
      {
        "id": "1001",
        "videoId": "1",
        "userId": "2",
        "content": "前方高能",
        "timeOffsetMs": 61200,
        "type": "SCROLL",
        "color": "#FFFFFF",
        "fontSize": 25,
        "createdAt": "2026-11-29T10:00:00"
      }
    ]
  }
}
```

### 6.2 发送弹幕

```http
POST /api/videos/{videoId}/danmaku
Authorization: Bearer <JWT>
Content-Type: application/json
```

请求：

```json
{
  "content": "前方高能",
  "timeOffsetMs": 61200,
  "type": "SCROLL",
  "color": "#FFFFFF",
  "fontSize": 25
}
```

校验：

- `content`：trim 后 1～100 个 Unicode 码点；禁止换行、控制字符、纯空白；命中敏感词拒绝。
- `timeOffsetMs`：≥ 0 且 ≤ 视频时长毫秒 + 允许 1 秒误差。
- `type`：`SCROLL` / `TOP` / `BOTTOM`。
- `color`：8 种预设颜色白名单。
- `fontSize`：`SMALL` / `MEDIUM` / `LARGE`，前端映射 18 / 25 / 36 px。
- 频率：同一用户最小间隔 1 秒；5 分钟窗口最多 20 条。
- 重复：同用户同视频 30 秒内相同内容拒绝。
- 视频必须存在且 `COMPLETED`。

响应：`ApiResponse<DanmakuVO>`。

错误码：`40001` 参数错误、`40003` 内容含敏感词（规划新增）、`40101` 未登录、`40401` 视频不存在、`42901` 发送过于频繁（规划新增）、`50000` 服务器异常。

### 6.3 删除自己的弹幕（P1 UI，MVP 可先提供接口）

```http
DELETE /api/danmaku/{danmakuId}
Authorization: Bearer <JWT>
```

- 仅发送者可删除；逻辑删除。
- 不存在或已删除：404 / `40401`。
- 非本人：403 / `40301`。
- 响应 `ApiResponse<Void>`。

### 6.4 举报弹幕（P1 UI）

```http
POST /api/danmaku/{danmakuId}/report
Authorization: Bearer <JWT>
Content-Type: application/json
```

```json
{ "reason": "包含攻击性内容" }
```

- `reason`：trim 后 1～200 字符。
- 同一用户对同一弹幕重复举报幂等，不新增第二条。
- 弹幕不存在或已删除：404 / `40401`。
- 响应 `ApiResponse<Void>`。

### 6.5 管理员接口（P1）

前置：新增 `app_user.role`（`USER` / `ADMIN`），并在 Security 层限制 `/api/admin/**`。

```http
GET  /api/admin/danmaku/reports?status=PENDING&page=1&size=20
DELETE /api/admin/danmaku/{danmakuId}
POST /api/admin/danmaku/reports/{reportId}/handle
```

- 管理端删除将 `status` 置 `REJECTED` 或 `is_deleted=1`，记录操作时间/操作人（P1 可加审计表）。
- MVP 不实现后台页面。

### 6.6 错误码规划

| 业务码 | HTTP | 场景 |
|---|---|---|
| `40001` | 400 | 内容、时间、类型、颜色、字号、窗口参数非法 |
| `40003` | 400 | 弹幕内容命中敏感词（新增，需避免与昵称语义混用） |
| `40101` | 401 | 未登录发送/删除/举报 |
| `40301` | 403 | 非本人删除 |
| `40401` | 404 | 视频或弹幕不存在 |
| `42901` | 429 | 发送过于频繁（新增） |
| `50000` | 500 | 服务器异常 |

## 7. 前端设计

### 7.1 组件结构

```text
VideoDetailPage
├── DanmakuSettingsProvider（共享设置，localStorage）
├── VideoPlayer（F-12 现有组件，做加法扩展）
│   ├── <video>
│   ├── children：DanmakuLayer（绝对定位覆盖层）
│   ├── 处理中/加载中/错误覆盖层（现有）
│   ├── 控制栏（现有）
│   │   └── controlSlot：DanmakuControls（开关 + 设置入口）
│   └── 快捷键说明（现有）
├── DanmakuComposer（播放器下方输入器）
└── 评论区（现有，无关）
```

规划新增文件：

- `frontend/src/components/video/DanmakuLayer.tsx`
- `frontend/src/components/video/DanmakuComposer.tsx`
- `frontend/src/components/video/DanmakuControls.tsx`
- `frontend/src/components/video/DanmakuSettingsPopover.tsx`
- `frontend/src/contexts/DanmakuSettingsContext.tsx`
- `frontend/src/lib/danmaku-settings.ts`
- `frontend/src/lib/danmaku-engine.ts`
- `frontend/src/lib/danmaku.test.ts`（纯逻辑测试）

### 7.2 播放器扩展方式

现有 `VideoPlayer` 不向外部暴露播放时间和 video 元素。F-13 采用最小加法：

```ts
interface VideoPlayerProps {
  // 现有 props 保持不变
  onVideoReady?: (video: HTMLVideoElement | null) => void
  children?: ReactNode   // 渲染在 video 之上、控制栏之下，用于弹幕层
  controlSlot?: ReactNode // 渲染在控制栏右侧按钮区域，用于弹幕开关/设置
}
```

要求：

- 不修改现有播放、进度记忆、快捷键、全屏、音量、倍速和处理状态逻辑。
- `children` 容器使用绝对定位、`pointer-events-none`、低于控制栏的 z-index。
- `controlSlot` 只插入按钮，不改变现有控制栏顺序和布局溢出。
- `onVideoReady` 在 `<video>` 挂载/卸载时回调，供弹幕层和发送器读取 `currentTime`。
- 全屏时弹幕层随播放器容器一起全屏。

### 7.3 渲染引擎

- 使用 `requestAnimationFrame`，仅在 `video` 播放且弹幕开启时运行。
- 每帧读取 `video.currentTime`，不使用独立计时器累计时间。
- 活动集合按时间窗口维护；进入/离开活动集合时更新 React 状态。
- 位置更新直接操作 DOM 的 `transform`（通过 ref），避免每帧触发全量 React 重渲染。
- 滚动弹幕：
  - 从右向左；
  - 屏幕停留时长以媒体时间计（默认 8 秒媒体时间）；
  - 轨道数由显示区域高度、字号和行距计算；
  - 每条弹幕根据估算宽度选择最早可用的轨道。
- 顶部/底部弹幕：
  - 居中固定展示 4 秒媒体时间；
  - 各自最多 3 行，超出丢弃。
- 同屏上限：滚动 80 条、顶部 6 条、底部 6 条，超出进入丢弃队列。
- 弹幕关闭时停止 rAF 和预取，保留设置。

### 7.4 设置与偏好

```ts
interface DanmakuSettings {
  enabled: boolean
  opacity: number      // 0.2 - 1
  fontSize: 'small' | 'medium' | 'large' // 18/25/36
  displayArea: 0.25 | 0.5 | 0.75 | 1
}
```

- localStorage Key：`bilibili:danmaku-settings:v1`。
- 默认值：开启、透明度 0.8、字号 medium、显示区域 75%。
- 读取失败、字段非法、版本不匹配时回退默认值，不影响播放。
- 设置作用于当前浏览器，不做服务端同步。
- 弹幕开关即时生效，不需要重新加载视频。

### 7.5 发送器

- 位置：播放器下方、标题上方。
- 显示当前播放时间，发送时使用当前时间。
- 输入框最大 100 字符，实时计数。
- 颜色选择：8 个色块。
- 类型选择：滚动/顶部/底部。
- 未登录点击发送：跳转 `/login?redirect=当前详情页`，登录后回跳。
- 发送成功：清空输入，追加到当前时间窗缓存，让弹幕在对应时间出现。
- 发送失败：
  - `40001` / `40003`：展示服务端消息；
  - `42901`：提示“发送过于频繁，请稍后再试”；
  - 网络错误：提示重试。
- 输入框聚焦时，F-12 播放器快捷键已被现有 `isEditableTarget` 逻辑忽略，不需要额外处理。

### 7.6 UI 与响应式

- 控制栏新增“弹幕开关”和“弹幕设置”两个图标按钮。
- 设置面板：
  - 桌面端使用 shadcn `Popover`；
  - 移动端使用 `Dialog` 或底部面板；
  - 包含开关、透明度滑块、字号分段选择、显示区域选择。
- 需要新增 shadcn 组件：`switch`、`slider`、`popover`，按项目规范使用 CLI 安装。
- 移动端：
  - 控制按钮触控区域不小于 36～44 px；
  - 发送器换行布局；
  - 弹幕字号按容器宽度缩放；
  - 页面不允许横向溢出。
- 全屏：
  - 弹幕层覆盖视频区域但避开控制栏；
  - 设置面板仍可打开；
  - 退出全屏后设置和活动弹幕状态保持。

### 7.7 数据层

- Orval 生成后使用 `useListDanmaku` / `useCreateDanmaku` 等 hooks。
- Query Key 必须包含 `videoId`、`fromMs`、`toMs`。
- `staleTime` 设为窗口级短缓存（建议 5 分钟），切换视频后不串数据。
- 发送成功后更新当前窗口缓存，不无脑清空全部弹幕缓存。

## 8. 性能与安全

### 8.1 性能

| 问题 | 方案 |
|---|---|
| 大量弹幕同时展示 | 同屏上限、丢帧丢弃、活动集合而非全量渲染 |
| 高频 React 渲染 | rAF 命令式更新 transform；仅集合变化时 setState |
| 重复请求 | 30 秒窗口缓存 + 预取下一窗口 + TanStack Query |
| 拖动后补播 | seek 重置，丢弃过期条目 |
| 页面不可见 | `visibilitychange` 停止 rAF |
| 弹幕关闭 | 停止 rAF 与预取，保留缓存 |
| DOM 结构过深 | 单层绝对定位容器 + 轻量 span 节点 |

目标：

- 在 100 条同屏滚动弹幕下保持可交互，无明显卡顿。
- 不为每条弹幕创建独立定时器。
- 不在每帧进行网络请求或全量排序。

### 8.2 安全

- XSS：弹幕只作为 React 文本节点渲染，禁止 `dangerouslySetInnerHTML`，后端不接受 HTML。
- 内容：长度限制、控制字符过滤、纯空白拒绝、敏感词库复用。
- 频率：服务端最小间隔 + 时间窗总量，返回 42901。
- 重复：同用户同视频 30 秒内相同内容拒绝。
- 权限：发送/删除/举报必须登录；删除仅本人；管理员接口 P1 增加角色校验。
- 数据：公开查询不返回用户敏感字段；不记录 Token、密码、IP 到响应。
- 审核：所有新弹幕默认 `NORMAL`；管理员隐藏使用 `REJECTED`；逻辑删除保留数据。
- 举报：同一用户对同一弹幕唯一，防重复刷举报。

## 9. 兼容性

- 不影响 F-12 播放器现有控制栏、快捷键、全屏、进度记忆和错误重试。
- 不影响 F-11 处理状态：非 `COMPLETED` 视频不展示弹幕层与发送器。
- 不影响评论、点赞、收藏、搜索、上传、个人资料。
- 弹幕设置与视频播放进度记忆使用不同 localStorage Key，互不覆盖。
- 移动端与桌面端共用同一套接口和数据模型。

## 10. 测试计划

### 10.1 后端

- 查询：
  - 时间窗口边界、排序稳定；
  - 只返回 `NORMAL` 且未删除；
  - 视频不存在/未完成处理返回 404；
  - `fromMs`、`toMs`、`limit` 非法返回 400。
- 发送：
  - 未登录 401；
  - 内容为空、超长、纯空白、含换行/控制字符 400；
  - 敏感词 40003；
  - 类型、颜色、字号非法 400；
  - 时间超出视频时长 400；
  - 频率限制 42901；
  - 重复内容拒绝；
  - 正常发送返回 VO。
- 删除/举报（接口实现时）：
  - 本人删除成功，非本人 403，重复删除 404；
  - 重复举报幂等；
  - 弹幕不存在 404。
- Controller 层使用 standalone MockMvc 覆盖 401/403/404/429。

### 10.2 前端纯逻辑

- 时间窗口计算与分段边界。
- 弹幕调度：进入时间、结束时间、seek 重置、暂停冻结、倍速一致性。
- `shownIds` 去重与重新播放。
- 轨道分配、同屏上限、溢出丢弃。
- 设置读取/保存/损坏回退。
- 发送表单校验与错误映射。
- 现有播放器/进度记忆/快捷键测试保持通过。

当前 Vitest 为 node 环境，不安装 jsdom；弹幕 DOM 渲染通过浏览器联调验证，纯逻辑通过单元测试覆盖。

### 10.3 浏览器联调

- 播放视频，弹幕按时间出现，暂停冻结，继续不堆积。
- 拖动进度后只显示目标时间附近弹幕。
- 0.5x / 2x 倍速下弹幕不错位。
- 开关即时生效，透明度/字号/区域设置刷新后保持。
- 登录发送弹幕，出现在当前位置；未登录跳转登录并回跳。
- 移动端 390px 无横向溢出，控制栏和发送器可用。
- 全屏下弹幕与控制栏布局正确。

## 11. 验收标准

- MVP 功能 FR-01～FR-15 全部可用。
- 弹幕时间误差目标 ±200 ms；暂停/继续/拖动/倍速无重复和堆积。
- 发送校验、敏感词、频率、重复内容限制生效。
- 现有 F-01～F-12 回归通过。
- 桌面端和移动端无横向溢出，播放器控制栏不被遮挡。
- 不引入 WebSocket、Redis、Kafka。
- 不修改已应用的 Flyway 迁移，新增 `V12`。

## 12. 风险与开放问题

| 问题 | 决策/待定 |
|---|---|
| 弹幕是否允许匿名发送 | 不允许，必须登录；规则与评论一致 |
| 本人删除时限 | MVP 不限制，P1 可评估 2 分钟限制 |
| 举报入口 | P1 做弹幕列表/操作入口，MVP 不做不可见的举报按钮 |
| 管理员角色 | P1 新增 `app_user.role`，MVP 不伪造管理员能力 |
| 弹幕颜色是否允许任意色 | MVP 只允许 8 种预设色，避免低对比度和滥用 |
| 同屏密度 | MVP 使用固定上限，后续可做“精简模式” |
| 实时性 | 不做实时推送；刷新/拖动后按窗口加载 |
| 弹幕内容审核 | MVP 敏感词 + 长度 + 频率；P1 举报与人工审核 |

## 13. 后续增强

- 弹幕列表与本人删除入口。
- 举报与管理员处理后台。
- 类型过滤、关键词屏蔽、用户屏蔽。
- 弹幕点赞/点踩。
- 高密度场景精简模式。
- 实时弹幕（如未来引入 WebSocket，另行立项）。
