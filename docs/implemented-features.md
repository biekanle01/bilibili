# 已实现功能清单

| 项目 | 内容 |
|---|---|
| 项目 | 哔哩哔哩（Bilibili，前后端分离） |
| 文档类型 | 已实现功能清单（唯一项目文档） |
| 更新日期 | 2026-11-29 |
| 技术栈 | Spring Boot 4.2 + MyBatis-Plus + MySQL 8 + Flyway / React 19 + Vite 8 + TypeScript + TanStack Query + Orval |

> 本文档只记录“已经实现并验证”的能力，不再保留需求 PRD。新增功能后直接更新本文件。

---

## 1. 功能总览

| 编号 | 模块 | 状态 | 核心能力 |
|---|---|---|---|
| F-01 | 视频浏览与播放 | 已完成 | 首页分页列表、详情页、MP4 播放、播放量自增、骨架屏/空态/错误重试/404 |
| F-02 | MinIO 媒体存储 | 已完成 | 本地 MinIO、公开只读桶、视频与封面迁移、存储客户端（上传/删除/存在性/重试） |
| F-03 | 账号体系 | 已完成 | 注册、登录、当前用户、BCrypt、JWT 无状态鉴权、前端登录态与刷新恢复 |
| F-04 | 视频评论 | 已完成 | 评论分页列表、登录后发表、作者删除、未登录登录回跳 |
| F-05 | 工程基建 | 已完成 | 统一响应、全局异常、错误码、CORS、OpenAPI、Orval 生成、Flyway 迁移、单元测试 |
| F-06 | 个人资料管理 | 已完成 | 资料页、头像裁剪上传（JPG/PNG/WebP、5MB、进度/重试）、昵称 2–16 唯一校验与防抖自动保存、响应式布局 |
| F-07 | 视频点赞 | 已完成 | 登录后点赞/取消点赞（幂等）、点赞数展示、当前用户点赞状态查询、匿名只读状态、视频不存在拦截 |
| F-08 | 视频收藏 | 已完成 | 登录后收藏/取消收藏（幂等、恢复原记录）、收藏数展示、匿名只读状态、我的收藏分页列表、Header 入口 |
| F-09 | 视频搜索与分类筛选 | 已完成 | 关键词搜索（标题/简介/UP 主）、分类筛选、组合查询、三种排序、URL 状态同步、Header 搜索框、首页分类导航 |
| F-10 | 视频上传 | 已完成 | 登录投稿、MP4 校验、MinIO 预签名直传、真实进度、确认发布、取消与过期清理、发布后跳转详情 |
| F-11 | 视频转码与处理 | 已完成 | FFprobe 元信息、H.264/AAC 标准 MP4 转码、封面生成、处理状态与失败原因、自动重试、中断恢复、转码后播放 |
| F-12 | 视频播放器体验增强 | 已完成 | 自定义控制栏、播放/暂停、进度拖动、时间显示、音量/静音、全屏、倍速、进度记忆、键盘快捷键、加载/错误/处理状态（集成 F-11）、移动端适配 |
| F-13 | 弹幕系统 | 已完成（MVP） | danmu.js 渲染、滚动/顶部/底部弹幕、时间分段加载、发送/颜色/字号、开关/透明度/显示区域、设置持久化、本人删除、举报接口、频率与敏感词限制 |
| F-14 | 观看历史 | 已完成 | 登录用户自动记录/更新观看进度、服务端历史跨设备恢复、观看历史分页页、继续观看、删除单条与清空、匿名用户沿用本地进度记忆 |
| F-15 | UP 主主页与关注系统 | 已完成 | 公开个人主页、UP 主投稿分页、关注/取消关注、我的关注、我的粉丝、视频与评论入口、上传任务自动清理调度 |
| F-16 | 个人投稿管理 | 已完成 | 我的投稿分页/状态筛选/标题搜索、投稿标题/简介/分类编辑、投稿删除与媒体清理、处理状态展示与自动刷新 |
| F-17 | 站内通知 | 已完成 | 点赞/评论/回复/关注四类通知、事务提交后创建通知（afterCommit 回调内同步执行，失败仅记日志不影响主流程）、未读徽标与 60 秒轮询、通知分页、单条与全部已读、评论回复与评论定位 |
| F-18 | 弹幕举报审核 | 已完成（MVP） | `app_user.role` 最小角色体系、管理员举报分页/筛选/详情、审核成立/驳回、成立后逻辑删除弹幕、条件更新防并发、`/admin` 管理页与入口 |
| F-19 | 弹幕举报前端入口 | 已完成 | 弹幕列表举报入口、六类举报原因、可选补充说明、登录回跳、重复举报/频控/权限错误提示、提交成功提示、举报后不删除弹幕、提交防重 |
| F-20 | 个人资料完善 | 已完成 | 个人简介展示与编辑、200 字上限前后端一致校验、显式保存/取消、保存中状态与失败保留输入、乐观锁冲突处理 |
| F-21 | 收藏夹分组 | 已完成 | 默认收藏夹与多收藏夹管理、名称校验与去重、收藏时选择/移动收藏夹、删除普通收藏夹迁移到默认夹、收藏总数语义不变、历史收藏自动回填 |
| F-22 | 评论 @ 用户 | 已完成 | 评论输入 @ 搜索用户、多用户提及、提及关系表与后端校验、评论提及通知、评论编辑更新提及、列表 @ 用户可点击跳转 |
| F-23 | 视频封面自定义与替换 | 已完成 | 投稿时上传/预览/替换自定义封面、已投稿视频更换封面、从视频截取指定时间点画面、自动封面与自定义封面优先级、旧封面安全清理、全站封面缓存刷新 |
| F-24 | 用户拉黑与屏蔽 | 已完成 | 拉黑/解除拉黑、屏蔽/取消屏蔽、我的黑名单与我的屏蔽列表、拉黑限制关注/评论/弹幕/通知、屏蔽过滤视频/评论/弹幕、独立状态与二次确认 |
| F-25 | 通知实时推送（SSE） | 已完成 | 登录用户 SSE 长连接、JWT 换一次性票据认证、多标签页连接、心跳与失效清理、新通知与未读数量实时推送、断线重连与 REST 补齐、通知列表去重，无新增数据库迁移 |
| F-26 | 视频多清晰度播放 | 已完成 | 按原始分辨率生成 360P/480P/720P/1080P 多版本、横竖屏自适应、单版本失败隔离、MinIO 独立存储、清晰度列表接口、播放器清晰度切换与偏好记忆、历史视频单文件兼容 |
| F-27 | 管理员后台基础框架 | 已完成（基础框架） | `USER/ADMIN/SUPER_ADMIN` 角色、独立 `/admin` 布局与菜单、管理首页真实统计与最近动态、管理员只读列表（SUPER_ADMIN）、后端 401/403 权限校验；各业务管理页面由 F-28/F-29/F-30 分别补齐 |
| F-28 | 管理员后台用户管理 | 已完成 | 用户分页列表、UID/昵称搜索、账号状态筛选、注册时间排序、用户详情与现有统计、最近投稿、封禁/解封二次确认与原因、操作记录、JWT 每次请求校验封禁状态 |
| F-29 | 管理员评论管理与弹幕管理整合 | 已完成 | 管理员评论分页/精确搜索/关键词搜索/时间排序、评论详情与父评论/回复上下文、带原因的逻辑删除、操作记录表、`/admin/comments` 页面；复用 F-18 弹幕举报审核接口与页面并纳入后台内容管理菜单 |
| F-30 | 管理员后台视频管理 | 已完成 | 视频分页列表、标题/视频 ID/投稿 UID 搜索、审核与可见状态筛选、投稿时间排序、视频详情与现有统计、违规下架与恢复（二次确认、原因、管理员与时间记录）、操作记录、公开接口全面过滤已下架视频 |
| F-31 | 账号认证安全与个人资料增强 | 已完成 | Access + Refresh 双 Token、Refresh 轮换与重放撤销、多设备会话管理、服务端登出与 jti 黑名单、修改密码、一次性摘要凭证密码找回（可配置通知渠道）、头像历史/CDN/审核、图片解码与去元数据、XSS 渲染入口加固、昵称 NFKC 规范化扩容与回填 |

---

## 2. 视频浏览与播放（F-01）

### 2.1 页面

| 路由 | 能力 |
|---|---|
| `/` | 视频卡片网格、分页、加载骨架、空态、错误与重试 |
| `/video/:id` | 播放器、标题、UP 主、播放量、时长、发布时间、简介、404 态 |
| `/login` | 登录 / 注册（见 F-03） |
| 其他任意路径 | 404 页面 |

### 2.2 接口

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/videos?page=1&size=12&keyword=&categoryId=&sort=` | 分页列表；支持关键词搜索、分类筛选与排序；`size` 范围 1–50 |
| GET | `/api/videos/{id}` | 视频详情；不存在或已删除返回 404 / `40401` |
| POST | `/api/videos/{id}/play` | 播放量原子 +1，返回最新值 |
| GET | `/api/videos/{id}/processing-status` | 查询处理状态 `{status, error}`，供投稿后轮询 |

### 2.3 规则

- `id` 为 `BIGINT`，JSON 中统一返回字符串。
- 逻辑删除：`is_deleted = 1` 的视频在列表与详情均不可见。
- 播放量使用原子 SQL 自增；同一页面会话只调用一次，计数失败不阻断播放。
- 播放量展示 ≥ 10000 时格式化为“1.2万”，时长格式 `mm:ss` / `HH:mm:ss`。

---

## 3. MinIO 媒体存储（F-02）

### 3.1 能力

- 本地 Docker 容器 `bilibili-minio`：API `9000`，控制台 `9001`。
- 桶 `bilibili-media`：匿名只读（GetObject），写入/删除/列举需凭据。
- 视频对象键 `videos/{id}.mp4`，封面对象键 `covers/{id}`（类型由 `Content-Type` 决定）。
- 公开直链：`{MINIO_PUBLIC_BASE_URL}/bilibili-media/{objectKey}`，永久有效，支持 Range 请求。
- 存储客户端封装：上传、公开地址、删除（幂等）、存在性校验、对象元信息读取（`stat`）、预签名 PUT 地址生成、超时与瞬时错误重试（最多 3 次）。
- 投稿视频对象键 `videos/uploads/{userId}/{uploadId}.mp4`，由后端生成，前端无法指定；与既有 `videos/{id}.mp4` 公开访问方式兼容。
- 转码播放对象 `videos/processed/{videoId}/{uuid}.mp4`，封面对象 `covers/generated/{videoId}/{uuid}.jpg`；原始上传对象不覆盖、不删除。
- 迁移任务：本地素材 → MinIO → `V3` 更新数据库 URL；24 个对象全部校验通过后才更新数据库。

### 3.2 配置项

| 配置 | 默认值 |
|---|---|
| `MINIO_ENDPOINT` | `http://localhost:9000` |
| `MINIO_ACCESS_KEY` / `MINIO_SECRET_KEY` | 本地容器凭据 |
| `MINIO_BUCKET` | `bilibili-media` |
| `MINIO_PUBLIC_BASE_URL` | `http://localhost:9000` |
| `MINIO_CONNECT_TIMEOUT_MS` / `MINIO_READ_TIMEOUT_MS` / `MINIO_WRITE_TIMEOUT_MS` | 5000 / 30000 / 120000 |
| `MEDIA_MIGRATION_ENABLED` | `false` |

### 3.3 边界

- 不提供前台/后台上传页面。
- 不做转码、多清晰度、HLS、预签名 URL、CDN、防盗链。
- MinIO 不可用不阻止后端启动；存储操作失败统一返回 `50000`。

---

## 4. 账号体系（F-03）

### 4.1 接口

| 方法 | 路径 | 鉴权 | 说明 |
|---|---|---|---|
| POST | `/api/auth/register` | 无 | 注册并自动登录，返回 Token + 用户信息 |
| POST | `/api/auth/login` | 无 | 登录，返回 Token + 用户信息 |
| GET | `/api/users/me` | Bearer JWT | 当前用户信息 |

### 4.2 规则

- 用户名：4–20 位，字母开头，仅字母/数字/下划线；`trim` 后转小写存入 `username_normalized`，唯一索引保证大小写不敏感唯一。
- 密码：8–32 个可见 ASCII 字符，至少包含字母和数字；BCrypt 存储（默认成本因子 10，可配置）。
- 重复用户名返回 409 / `40901`；用户名不存在与密码错误统一 401 / `40101`。
- JWT：HS256、24 小时、`sub = userId`、`iss = bilibili-backend`；无状态，无刷新 Token、无黑名单。
- `JWT_SECRET` 必须通过环境变量注入，缺失或强度不足时应用启动失败。
- 用户逻辑删除或不存在时，当前用户接口返回 401。
- 响应不返回 `passwordHash`、`usernameNormalized`、`isDeleted`、`updatedAt`。

### 4.3 前端登录态

- 三态：`ANONYMOUS` / `RESTORING` / `AUTHENTICATED`。
- Token 存 `localStorage`，Key 为 `bilibili_token`；刷新页面调用 `/api/users/me` 恢复。
- Header：恢复中显示固定占位；未登录显示“登录 / 注册”；已登录显示昵称与退出登录。
- 401 清理白名单：`/users/**`、`/notifications/**`，以及评论 POST/DELETE、视频上传、点赞、收藏写方法（F-17 补充通知；弹幕发送与历史上报 POST 仍不在白名单）；登录、注册、视频 GET 的 401 不清登录态。
- 登录成功后按 `redirect` 参数安全回跳，拦截 `//host`、`javascript:` 等开放重定向。

---

## 5. 视频评论（F-04）

### 5.1 接口

| 方法 | 路径 | 鉴权 | 说明 |
|---|---|---|---|
| GET | `/api/videos/{videoId}/comments?page=1&size=10` | 无 | 评论分页，最新在前，`size` 1–50 |
| POST | `/api/videos/{videoId}/comments` | Bearer JWT | 发表评论，body `{ "content": "...", "parentId": 可选 }`；`parentId` 由 F-17 新增 |
| DELETE | `/api/comments/{commentId}` | Bearer JWT | 仅作者可删除，逻辑删除 |

### 5.2 规则

- 内容 `trim` 后 1–500 字符，纯文本，禁止纯空白。
- 评论不冗余昵称，列表按 `user_id` 批量查询作者；作者缺失显示“已注销用户”。
- 回复：`parentId` 必须是同一视频下未删除的评论，否则 400 / `40001`；`CommentVO` 新增 `parentId`、`parentNickname`，列表平铺展示“回复 @昵称”。
- 视频不存在或已删除：404 / `40401`。
- 非作者删除：403 / `40301`。
- 未登录写操作：401 / `40101`（公开视频接口不受影响）。
- 前端详情页评论区支持列表、分页、发表、本人删除、加载/空/错误态；未登录发表跳转登录并回跳原详情页。

---

## 6. 数据库

| 版本 | 内容 |
|---|---|
| `V1__create_video_table.sql` | 视频表与列表索引 |
| `V2__insert_video_data.sql` | 12 条种子视频 |
| `V3__migrate_media_to_minio.sql` | 视频与封面 URL 迁移到 MinIO |
| `V4__create_user_table.sql` | `app_user` 表、`username_normalized` 唯一索引 |
| `V5__create_video_comment_table.sql` | `video_comment` 表与列表索引 |
| `V6__add_user_profile_fields.sql` | `nickname_normalized` 唯一索引、乐观锁 `version`、历史重名兜底 |
| `V7__create_video_like_table.sql` | `video_like` 表、`(video_id, user_id)` 唯一索引、点赞数索引 |
| `V8__create_video_favorite_table.sql` | `video_favorite` 表、`(user_id, video_id)` 唯一索引、收藏列表与收藏数索引 |
| `V9__create_video_category_and_video_category_id.sql` | `video_category` 表、`video.category_id`、分类/播放量排序索引、初始分类数据 |
| `V10__create_video_upload_task_table.sql` | `video_upload_task` 表、上传任务状态与清理索引 |
| `V11__add_video_processing_fields.sql` | `video` 处理状态、错误、尝试次数、时间、原始对象 Key、宽高/编码/文件大小与处理索引 |
| `V12__create_video_danmaku_tables.sql` | `video_danmaku`、`video_danmaku_report` 表与时间窗口/用户维度索引 |
| `V13__create_video_watch_history_table.sql` | `video_watch_history` 表、`(user_id, video_id)` 唯一索引、用户最后观看时间联合索引 |
| `V14__add_video_owner_and_user_follow.sql` | `video.user_id` 与投稿归属回填、`app_user.bio`、用户投稿索引、`user_follow` 表与关注/粉丝索引 |
| `V15__add_video_management_index.sql` | 我的投稿列表 `(user_id, is_deleted, created_at DESC, id DESC)` 索引 |
| `V16__create_user_notification_and_comment_reply.sql` | `user_notification` 通知表与接收者分页/未读索引、`video_comment.parent_comment_id` 回复关系 |
| `V17__add_danmaku_report_moderation.sql` | `app_user.role`、`video_danmaku_report` 的 `reviewer_user_id`/`reviewed_at`/`review_note`、状态注释改为 `PENDING/APPROVED/REJECTED`、`reason` 索引 |

数据表：

- `video`：视频内容、播放量、分类 ID、处理状态与元信息、原始对象 Key、逻辑删除。
- `app_user`：用户名、规范化用户名、BCrypt 哈希、昵称、头像、时间、逻辑删除。
- `video_comment`：视频 ID、作者 ID、内容、创建时间、逻辑删除。
- `video_like`：视频 ID、用户 ID、首次点赞时间；`(video_id, user_id)` 唯一，取消点赞置 `is_deleted = 1`。
- `video_favorite`：用户 ID、视频 ID、收藏时间；`(user_id, video_id)` 唯一，取消收藏置 `is_deleted = 1`，再次收藏恢复原记录并刷新收藏时间。
- `video_category`：分类名称（唯一）、排序权重、时间、逻辑删除；视频通过 `video.category_id` 归属分类。
- `video_upload_task`：上传 ID（唯一）、用户、对象 Key（唯一）、文件名、MIME、声明大小、状态、视频 ID、过期时间。
- `video_danmaku`：视频 ID、用户 ID、内容、相对视频毫秒位置、类型、颜色、字号、状态、创建时间、逻辑删除。
- `video_danmaku_report`：弹幕 ID、举报人、原因、补充说明、处理状态、创建时间；`(danmaku_id, reporter_user_id)` 唯一。
- `video_watch_history`：用户 ID、视频 ID、最后观看进度、视频总时长、最后观看时间、首次观看时间、更新时间、逻辑删除；`(user_id, video_id)` 唯一。
- `user_follow`：关注者 ID、被关注者 ID、关注时间、更新时间、逻辑删除；`(follower_id, following_id)` 唯一，CHECK 禁止自关注。
- `video.user_id`：投稿用户 ID；可确认归属的历史上传视频按 `video_upload_task.video_id` 回填，种子视频保留 NULL。
- `app_user.bio`：个人简介，个人主页展示，资料页可编辑（F-20，最多 200 字符）。
- `video`：投稿归属 `user_id`；F-16 新增 `(user_id, is_deleted, created_at DESC, id DESC)` 管理列表索引。
- `app_user.role`（V17）：`VARCHAR(20) NOT NULL DEFAULT 'USER'`，取值 `USER` / `ADMIN` / `SUPER_ADMIN`；注册固定写入 `USER`，管理员与超级管理员由非 Flyway 脚本手动提升。F-27 仅扩展角色取值，无新增迁移。
- `video_comment.parent_comment_id`（V16）：可空；顶层评论为 `NULL`，回复评论指向被回复评论主键；未新增索引，父评论按主键批量读取。
- `user_notification`（V16）：接收者、触发用户、通知类型、关联对象类型与 ID、关联视频 ID、内容摘要、已读标记、时间、逻辑删除；按 `(recipient_id, is_deleted, created_at DESC, id DESC)` 分页，按 `(recipient_id, is_deleted, is_read)` 统计未读。
- `video_danmaku_report`（V17 扩展）：`reviewer_user_id`（审核管理员，可空）、`reviewed_at`（审核时间，可空）、`review_note`（审核备注 ≤500，可空）；`status` 取值由 `PENDING/ACCEPTED/REJECTED` 调整为 `PENDING/APPROVED/REJECTED`；新增 `idx_danmaku_report_reason(reason)` 支撑原因筛选。

统一约定：

- `BIGINT` 主键，JSON 返回字符串。
- `DATETIME` 对应 Java `LocalDateTime`，时区 `Asia/Shanghai`。
- 逻辑删除字段 `is_deleted`，由 MyBatis-Plus `@TableLogic` 自动过滤。
- 已执行的迁移文件禁止修改，结构变更追加新版本。

---

## 7. 统一响应与错误码

响应结构：`{ "code": number, "message": string, "data": T | null }`，`code = 0` 表示成功。

| HTTP | 业务码 | 含义 |
|---|---|---|
| 200 | `0` | 成功 |
| 400 | `40001` | 参数错误 |
| 400 | `40002` | 昵称包含敏感词 |
| 400 | `40003` | 内容包含敏感词（弹幕） |
| 401 | `40101` | 未登录 / 登录过期 / 凭据错误 |
| 403 | `40301` | 无权操作 |
| 404 | `40401` | 资源不存在 |
| 409 | `40901` | 数据已存在（用户名冲突） |
| 409 | `40902` | 昵称已被占用 |
| 409 | `40903` | 资料版本冲突（并发修改） |
| 409 | `40904` | 重复举报弹幕 |
| 409 | `40905` | 举报已完成审核（重复审核 / 并发审核失败） |
| 413 | `41301` | 头像超过 5 MB |
| 415 | `41501` | 头像格式不支持 |
| 429 | `42901` | 弹幕发送过于频繁 |
| 500 | `50000` | 服务器异常 |

- 全局异常处理统一转换，响应不返回堆栈与数据库错误。
- Spring Security 认证异常由 `AuthenticationEntryPoint` 输出统一 JSON。
- 密码、密钥、Token 不进入日志与响应。

---

## 8. 安全与配置

| 项 | 要求 |
|---|---|
| `JWT_SECRET` | 必填，至少 32 字节高熵随机值；本地需在 IDEA「Backend」运行配置中设置 |
| `JWT_EXPIRE_SECONDS` | 默认 `86400` |
| `JWT_ISSUER` | 默认 `bilibili-backend` |
| `BCRYPT_STRENGTH` | 默认 `10`，范围 4–31 |
| CORS | 允许 `http://localhost:5173`，`Authorization` 头已放行 |
| 公开接口 | 登录、注册、视频 GET（含搜索/筛选）、分类 GET、播放量 POST、评论 GET、点赞/收藏状态 GET、个人主页 GET、用户投稿 GET、OpenAPI |
| 受保护接口 | 当前用户、评论 POST/DELETE、点赞 POST/DELETE、收藏 POST/DELETE、我的收藏 GET、视频上传 init/complete/cancel、观看历史、我的关注/粉丝、我的投稿、视频 PUT/DELETE、站内通知全部接口 |
| 管理员接口 | `/api/admin/**` 由 `hasAnyRole("ADMIN","SUPER_ADMIN")` 保护；`/api/admin/administrators/**` 仅 `SUPER_ADMIN`；未登录 401 / `40101`，已登录无权限 403 / `40301` |
| 角色来源 | JWT 只保存 `userId`；`JwtAuthenticationFilter` 每次请求按 `app_user.role` 授予 `ROLE_USER`；`ADMIN` 额外授予 `ROLE_ADMIN`；`SUPER_ADMIN` 同时授予 `ROLE_ADMIN` 与 `ROLE_SUPER_ADMIN`，角色变更即时生效 |
| Token 存储 | `localStorage`，存在 XSS 窃取风险；已约束不使用 `dangerouslySetInnerHTML` |

---

## 9. 工程与代码生成

- 后端分层：`controller` / `service` / `mapper` / `entity` / `dto` / `vo` / `common` / `config` / `security`。
- 前端：`pages` / `components` / `contexts` / `lib` / `api/generated`。
- OpenAPI：`/v3/api-docs`、`/swagger-ui.html`，声明 `bearerAuth`。
- Orval：`npm run api:generate` 从运行中的后端生成 `auth`、`user`、`video`、`comment`、`profile`、`like`、`favorite`、`category`、`upload`、`danmaku`、`history`、`space`、`follow`、`submission`、`notification`、`admin-danmaku-report` 请求函数、类型与 Query/Mutation Hooks；`src/api/generated/` 禁止手改。
- F-27 管理首页与管理员列表接口暂由手写 `frontend/src/api/admin-dashboard.ts` 调用统一 Axios 实例；未修改生成目录，后续可运行 Orval 生成等价 Hooks。
- Axios：统一实例，请求自动携带 Bearer Token，响应统一解包 `data`。

---

## 10. 本地运行

前置：

- MySQL 8：容器 `bilibili-mysql`，端口 3306。
- MinIO：容器 `bilibili-minio`，端口 9000/9001。
- JDK 17、Node.js。

```powershell
# 后端（需设置 JWT_SECRET）
cd backend
$env:JWT_SECRET = "<至少 32 字节随机值>"
mvn spring-boot:run          # http://localhost:8080

# 前端
cd frontend
npm install
npm run dev                  # http://localhost:5173

# 后端接口变化后重新生成前端 API
npm run api:generate
```

说明：

- Flyway 启动时自动执行 V1–V17（当前最新为 V17，下一个可用版本 V18）。
- 接口验证使用 `http/backend-api.http`（IDEA HTTP Client），包含视频、账号、评论请求。
- 数据库可用 IDEA Database 面板 `bilibili@localhost` 查看。

---

## 11. 测试与验证

| 范围 | 命令 | 当前结果 |
|---|---|---|
| 后端单元测试 | `mvn test`（后端目录） | 606 个用例，Failures 0、Errors 0，BUILD SUCCESS（2026-11-29 F-31 后实测） |
| 前端单元测试 | `npm run test`（前端目录） | 38 个测试文件、281 个用例通过（2026-11-29 合并后实测） |
| 前端构建 | `npm run build` | 通过；仍有单 chunk 972.36 kB 的 `>500 kB` 提示（合并后实测） |
| 前端 Lint | `npm run lint` | 0 error、12 warning（合并后实测，warning 为既有 `set-state-in-effect` 等规则提示） |
| 浏览器联调 | 投稿上传、处理状态轮询、转码后详情播放；首页分类、搜索、点赞/收藏、评论、资料；播放器播放/倍速/进度恢复/快捷键/移动端布局；处理中/处理失败页面（Mock 接口验证）；F-13 弹幕显示、开关、透明度持久化、发送与本人删除 | 已通过（F-13 部分人工验收待补；F-17/F-18 浏览器验收本次未执行，见对应章节） |

后端测试覆盖：视频分页/详情/播放量、搜索与分类、MinIO、账号/JWT、评论、资料、点赞、收藏、上传、处理成功/失败/中断恢复/产物清理、未完成视频不可见、观看历史新增/更新幂等/分页排序/用户隔离/删除与清空/非法进度、个人主页匿名访问/投稿归属/分页、关注/取关/自关注/粉丝列表方向/统计与状态、上传任务清理调度、我的投稿列表/编辑/删除/所有权/媒体清理失败降级；F-17 通知创建字段落库/自我通知跳过/分页映射/未读统计/单条已读越权与不存在/全部已读/事务提交后创建与回滚不创建/失败不传播，以及点赞、评论、回复、关注的触发与去重；F-18 管理员列表/详情/审核、请求校验、已审核与条件更新冲突、成立删除弹幕/驳回保留弹幕、真实 SecurityFilterChain 下匿名 401 与普通用户 403、审核人取自 JWT、注册默认 USER；F-20 简介更新/清空/200 码点边界/超长拒绝/昵称修改时保留简介/无变更短路/乐观锁冲突/身份取自认证上下文；F-21 默认收藏夹创建与幂等、收藏夹列表计数、创建/重命名/删除校验、默认夹不可删除/重命名、删除迁移收藏、跨用户越权、指定/默认收藏、移动收藏不改变收藏数、同夹移动幂等、默认夹分页与历史数据回填；F-22 单/多用户提及、重复提及去重、普通 @ 文本不建立关系、不存在用户拒绝、提及内容与正文一致性、自提及过滤、评论编辑替换提及且仅通知新增用户、删除评论清理关系、作者越权拦截、用户搜索关键词规范化与通配符处理；F-26 清晰度档位裁剪与低分辨率不放大；F-27 管理首页统计/最近动态/管理员只读列表与 SUPER_ADMIN 权限；F-28 管理员用户列表分页/搜索/筛选/排序、LIKE 通配符转义、详情统计与最近投稿、封禁写入状态与操作记录、重复封禁与并发冲突、管理员账号保护、解封状态校验、操作记录分页、真实 SecurityFilterChain 下匿名 401/普通用户 403/封禁用户旧 Token 401、登录拒绝封禁账号；F-29 管理员评论分页/搜索参数校验/关键词转义/时间排序、详情父评论与回复上下文、逻辑删除与操作记录字段、重复删除冲突、不存在评论、匿名 401 与普通用户 403、删除操作人取自 JWT；F-30 管理员视频分页与筛选参数/标题通配符转义、详情字段与统计映射、下架写入操作记录与原因必填、重复下架与并发冲突、下架不删除视频记录、恢复只切换可见状态并写入记录、重复恢复冲突、操作记录分页、匿名 401/普通用户 403/操作人取自 JWT、公开详情与清晰度/处理状态对 HIDDEN 或 REJECTED 返回 404。
前端测试覆盖：格式化、Token/登录态、401 判定、回跳、表单校验、昵称、上传与重试、收藏、搜索、视频文件与投稿表单校验、播放器动作/进度记忆/快捷键/状态解析/播放量幂等、弹幕数据转换与设置持久化、观看历史同步节流/乱序保护/恢复优先级/失败降级/列表缓存更新、关注状态乐观更新与分页参数、投稿状态映射与列表缓存更新、通知跳转/动作文案/未读徽标/已读状态纯函数、管理员角色识别/举报状态与分页参数/审核请求组装、简介校验/变更判断/错误文案映射、收藏夹名称校验/ID 解析/选中夹回退/可移动夹过滤、@ 触发检测/插入与裁剪/正文分段渲染、视频清晰度偏好命中与回退、用户状态/排序/UID 解析/查询组装/封禁与解封原因校验、评论管理页码/状态/排序解析、精确 ID 校验、查询参数组装与删除原因校验、视频管理查询参数组装与枚举校验、下架/恢复状态与原因校验。

---

## 12. 个人资料管理（F-06）

### 12.1 接口

| 方法 | 路径 | 鉴权 | 说明 |
|---|---|---|---|
| GET | `/api/users/me/profile` | Bearer JWT | 返回 id、username、nickname、avatarUrl、bio、createdAt、updatedAt、version、editableFields |
| PATCH | `/api/users/me/profile` | Bearer JWT | body `{nickname, version, bio?}`；乐观锁更新昵称与个人简介，`bio` 缺省表示不修改、空字符串表示清空 |
| GET | `/api/users/me/nickname-availability?nickname=` | Bearer JWT | 返回 `{available, reason}`，reason 为 TAKEN/SENSITIVE/INVALID_FORMAT |
| POST | `/api/users/me/avatar?version=` | Bearer JWT | multipart `file`，支持 JPG/PNG/WebP，≤5 MB |

### 12.2 规则

- 昵称 2–16 个 Unicode 码点，NFKC + 小写 + 空白折叠后唯一；敏感词库 `sensitive-words.txt`。
- 昵称与头像均使用 `version` 乐观锁；并发修改返回 409 / `40903`，前端自动刷新。
- 头像按魔数校验类型，对象键 `avatars/{userId}/{UUID}.{ext}`，成功后删除旧头像（尽力而为）。
- 头像上传失败原头像不变；上传后版本冲突会删除新对象。
- 前端 `/profile`：未登录跳登录并回跳；资料只读字段 + `editableFields` 可编辑区；375/768/1280 响应式。
- 头像裁剪：1:1/4:3/3:4、拖拽缩放、Canvas 导出 WebP/JPEG（≤1024px）、上传进度、自动重试 2 次与手动重试。
- 昵称：400ms 防抖可用性检测、800ms 防抖自动保存、单飞 + trailing、40903 自动刷新。

### 12.3 个人简介（F-20）

个人简介的展示与编辑由 F-20 补齐，复用本节 `PATCH /api/users/me/profile`，完整说明见 §26。

## 13. 视频点赞（F-07）

### 13.1 接口

| 方法 | 路径 | 鉴权 | 说明 |
|---|---|---|---|
| GET | `/api/videos/{videoId}/like` | 无（可选 Bearer） | 返回 `{liked, likeCount}`；未登录 `liked` 恒为 `false` |
| POST | `/api/videos/{videoId}/like` | Bearer JWT | 点赞，返回 `{liked:true, likeCount}` |
| DELETE | `/api/videos/{videoId}/like` | Bearer JWT | 取消点赞，返回 `{liked:false, likeCount}` |

### 13.2 规则

- `video_like` 使用 `(video_id, user_id)` 唯一索引，一个用户对同一视频最多一条记录。
- 点赞使用 `INSERT ... ON DUPLICATE KEY UPDATE is_deleted = 0`，重复点赞幂等且不新增记录。
- 取消点赞将 `is_deleted` 置 1，重复取消不报错；再次点赞恢复同一记录。
- `likeCount` 只统计 `is_deleted = 0` 的记录；每次写操作后返回最新计数。
- 视频不存在或已删除：404 / `40401`；未登录点赞/取消：401 / `40101`。
- 前端详情页提供点赞按钮：未登录点击跳转登录并回跳当前详情页；成功后即时更新状态与数量。
- 点赞写接口的 401 会清理本地登录态（GET 状态查询不清理）。

## 14. 视频收藏（F-08）

### 14.1 接口

| 方法 | 路径 | 鉴权 | 说明 |
|---|---|---|---|
| GET | `/api/videos/{videoId}/favorite` | 无（可选 Bearer） | 返回 `{favorited, favoriteCount, folderId}`；未登录 `favorited=false`、`folderId=null` |
| POST | `/api/videos/{videoId}/favorite?folderId=` | Bearer JWT | 收藏，可选指定收藏夹；缺省进入默认收藏夹 |
| PATCH | `/api/videos/{videoId}/favorite` | Bearer JWT | body `{folderId}`，移动已有收藏到其他收藏夹 |
| DELETE | `/api/videos/{videoId}/favorite` | Bearer JWT | 取消收藏，返回 `{favorited:false, favoriteCount}` |
| GET | `/api/users/me/favorites?page=1&size=12` | Bearer JWT | 默认收藏夹分页列表，只返回有效且未删除的视频 |
| GET | `/api/users/me/favorite-folders` | Bearer JWT | 收藏夹列表与视频数量，详见 §27 |

### 14.2 规则

- `video_favorite` 使用 `(user_id, video_id)` 唯一索引，一个用户对同一视频最多一条记录。
- 收藏使用 `INSERT ... ON DUPLICATE KEY UPDATE is_deleted = 0, created_at = NOW()`，重复收藏幂等；取消后再次收藏恢复原记录并按最新收藏时间排序。
- 取消收藏将 `is_deleted` 置 1，重复取消不报错。
- `favoriteCount` 只统计 `is_deleted = 0` 的记录；写操作返回最新状态与数量。
- 视频不存在或已删除：404 / `40401`；未登录收藏/取消：401 / `40101`。
- 我的收藏使用 `video_favorite` 与 `video` 单次 JOIN 分页查询，按收藏时间倒序、收藏记录 ID 倒序，避免 N+1，并过滤已删除视频。
- 前端详情页收藏按钮与点赞按钮并列展示，未登录点击跳转登录并回跳；使用乐观更新、失败回滚与防重复提交。
- Header 用户菜单新增「我的收藏」入口；`/favorites` 未登录跳转登录并回跳，支持分页、骨架屏、空态、错误重试和取消收藏。
- 收藏状态、收藏数量与我的收藏列表通过 TanStack Query 失效策略保持一致。
- F-21 起 `video_favorite` 增加 `folder_id`，一个用户对同一视频仍只有一条有效记录；移动收藏夹只更新 `folder_id`，不改变收藏总数。

## 15. 视频搜索与分类筛选（F-09）

### 15.1 接口

| 方法 | 路径 | 鉴权 | 说明 |
|---|---|---|---|
| GET | `/api/videos?keyword=&categoryId=&sort=&page=1&size=12` | 无 | 关键词搜索 + 分类筛选 + 排序 + 分页，返回现有分页结构 |
| GET | `/api/video-categories` | 无 | 返回未删除分类，按 `sort_order ASC, id ASC` |

排序参数：`recommend`（默认，发布时间倒序）、`latest`（发布时间倒序）、`most_played`（播放量倒序），均以视频 ID 倒序作为稳定次级排序。

### 15.2 规则

- 搜索范围：视频标题、简介、UP 主昵称；关键词 trim 后为空按普通列表处理，最长 100 字符。
- LIKE 查询将用户输入中的 `/`、`%`、`_` 转义，并统一使用 `ESCAPE '/'`，避免通配符注入；通过 MyBatis 参数绑定防止 SQL 注入。
- `categoryId` 必须对应未删除分类，否则返回 400 / `40001`；`sort` 仅接受三种枚举值，由参数校验拦截。
- 搜索、筛选、排序、分页全部在数据库执行，复用单条动态 SQL；分页 count 与列表使用相同过滤条件，已删除视频与分类不参与结果。
- 数据库索引：`(is_deleted, created_at DESC, id DESC)`、`(is_deleted, play_count DESC, id DESC)`、`(category_id, is_deleted, created_at DESC, id DESC)`。
- 前端 Header 搜索框输入状态与已提交条件分离，按 Enter 或搜索按钮才写入 URL；清空按钮可重置输入。
- `/search` 页面以 URL 为唯一状态源，支持关键词、分类、排序、分页的组合与浏览器前进后退恢复；条件变化自动重置页码，分页切换保留其余条件。
- 首页分类导航与搜索结果页分类筛选均来自 `GET /api/video-categories`，前端不硬编码分类。
- 搜索使用 TanStack Query，Query Key 包含完整查询条件；分页切换使用 `placeholderData` 防止闪烁。
- 空结果显示空态，加载显示骨架屏，失败显示错误与重试。

## 16. 视频上传（F-10）

### 16.1 接口

| 方法 | 路径 | 鉴权 | 说明 |
|---|---|---|---|
| POST | `/api/videos/upload/init` | Bearer JWT | body `{filename, contentType, fileSize}`；返回 uploadId、预签名 PUT URL、有效期、必要请求头 |
| POST | `/api/videos/upload/complete` | Bearer JWT | body `{uploadId, title, description, categoryId}`；校验对象后发布，返回 `{videoId, videoUrl}` |
| DELETE | `/api/videos/upload/{uploadId}` | Bearer JWT | 取消本人上传任务，尽力删除未发布对象，幂等 |

### 16.2 流程与规则

- 仅支持 MP4：扩展名 `.mp4`、声明 MIME `video/mp4`、后端 `stat` 实际 `Content-Type` 以 `video/mp4` 开头。
- 大小上限由 `APP_UPLOAD_MAX_SIZE_BYTES`（默认 100 MB）统一配置；前端通过 `VITE_VIDEO_UPLOAD_MAX_SIZE_BYTES` 对齐，后端始终二次校验。
- 预签名 URL 有效期 `VIDEO_UPLOAD_URL_EXPIRE_SECONDS`（默认 900 秒），任务有效期 `VIDEO_UPLOAD_TASK_EXPIRE_SECONDS`（默认 3600 秒），二者独立。
- 对象 Key 由后端生成并关联用户与上传任务；不返回任何 MinIO 永久凭据，前端只拿到有时效的预签名 URL。
- 确认发布时校验：任务存在、归属当前用户、未取消/未过期、对象存在、实际大小与声明一致、分类有效；随后创建视频记录并标记任务 COMPLETED。
- 任务表使用行锁 + 状态判断保证并发/重复确认只创建一条视频；重复确认返回已有视频 ID。
- 视频记录创建失败时事务回滚，任务保持 PENDING、对象保留，可重试发布；不会产生重复视频。
- 取消上传将任务置 CANCELLED，仅删除该任务自身对象；已完成任务拒绝取消，不误删视频。
- 清理服务 `cleanupExpiredTasks()`：删除过期 PENDING 任务的所属对象后再标记 EXPIRED，删除失败保留任务供下次重试。F-15 起由 Spring `@Scheduled` 自动调度，默认启动后延迟 60 秒、此后每 1 小时执行一次；可通过 `VIDEO_UPLOAD_CLEANUP_INITIAL_DELAY_MS` / `VIDEO_UPLOAD_CLEANUP_INTERVAL_MS` 调整，单次调度失败只记录日志，不影响后续调度。
- 前端 `/upload` 未登录跳转登录并回跳；本地预览使用对象 URL 并在替换/卸载时释放；上传使用真实 `onUploadProgress`；支持取消、失败提示、确认失败后“重试发布”和离开页面提醒。
- 发布成功后跳转 `/video/{id}`，新视频参与首页、搜索、分类筛选与播放。

## 17. 视频播放器体验增强（F-12）

### 17.1 播放器能力

- 自定义播放器替代浏览器原生控制栏，保持 16:9 宽高比，桌面端与移动端可用。
- 播放/暂停（按钮、点击视频、空格键）、进度条拖动跳转、当前时间/总时长展示。
- 音量滑块与静音切换，静音状态下提高音量会自动恢复声音。
- 全屏切换，支持标准 Fullscreen API 与 Safari 的 `webkit` 降级；全屏时控制栏保持可用。
- 倍速：0.5x / 0.75x / 1.0x / 1.25x / 1.5x / 2.0x；切换倍速不改变播放位置，切换视频恢复 1.0x。
- 缓冲/加载中显示加载指示，播放资源错误显示友好提示与“重试”入口；重试后回到原播放位置。
- 播放中 3 秒无操作自动隐藏控制栏，暂停、移动指针或聚焦控件时重新显示。
- 键盘快捷键：
  - 空格：播放 / 暂停
  - ← / →：快退 / 快进 5 秒
  - ↑ / ↓：音量 + / - 10%
  - M：静音切换
  - F：全屏切换
- 输入框、文本域、下拉框及 `contenteditable` 聚焦时不触发播放器快捷键；组件卸载时移除监听。
- 控制栏内提供快捷键说明面板。

### 17.2 播放进度记忆

- 按视频 ID 独立保存在 `localStorage`，Key 前缀 `bilibili:video-progress:`。
- 再次进入同一视频时恢复上次位置；首次播放（无记录或位置 < 3 秒）不跳转。
- 距结尾不足 3 秒不恢复；播放结束或接近结尾时清除记录。
- 保存按 5 秒节流，组件卸载与页面隐藏时写入最后位置。
- 存储数据损坏、字段非法或 `localStorage` 不可用时安全降级，不影响播放。
- 不依赖登录态，匿名用户同样可用。

### 17.3 视频处理状态（集成 F-11）

- F-11 的详情接口只返回 `COMPLETED` 视频；详情 404 时播放器页继续查询 `GET /api/videos/{id}/processing-status`。
- `PENDING` / `PROCESSING`：展示“视频处理中”等待态，每 3 秒轮询，不当作播放失败。
- `FAILED`：展示友好失败提示与“重新查询”，保留自动重试期间的轮询，不展示后端 `processing_error` 原文。
- `COMPLETED`：自动刷新详情并切换到正常播放器，无需手动刷新页面。
- 处理状态接口自身 404 才判定为视频不存在；网络错误显示错误提示与重试。
- `VideoPlayer` 支持 `PENDING/PROCESSING/FAILED/COMPLETED(READY)` 映射，同时保留无状态字段时按 `videoUrl` 推导的兜底。
- 处理中/失败/资源错误分支已通过单元测试；`COMPLETED` 播放与不存在视频通过 F-11 真实接口验证，`PROCESSING` / `FAILED` 页面通过本地 Mock 接口验证。

### 17.4 播放量与兼容

- 播放量上报仍在首次 `play` 事件后调用一次，使用一次性守卫，避免重复播放和播放器重构导致重复统计。
- 评论、点赞、收藏、搜索、上传等现有功能不受播放器替换影响；未完成处理视频沿用 F-11 的不可见规则。
- 浏览器实测：桌面端播放/暂停、倍速切换、刷新后进度恢复、方向键快进；移动端 390px 宽度无横向溢出、控制栏完整、点击播放正常。
- 前端默认端口由 `VITE_DEV_PORT` / `VITE_API_TARGET` 配置，当前开发配置为 `5173`，代理目标 `http://localhost:8080`。

## 18. 视频转码与处理（F-11）

### 18.1 流程

1. F-10 确认发布创建视频记录，状态为 `PENDING`，保存原始对象 Key。
2. 后台调度器原子领取任务（`PENDING`/可重试 `FAILED` → `PROCESSING`，尝试次数 +1）。
3. 从 MinIO 下载原始对象到独立临时目录。
4. FFprobe 读取时长、宽高、编码、大小；FFmpeg 转码为 H.264 + AAC、`faststart` 的标准 MP4，并生成 640 宽 JPEG 封面。
5. 上传转码视频与封面到新对象 Key，更新 `video_url`、`cover_url`、`duration_sec`、宽高、编码、文件大小，状态置 `COMPLETED`。
6. 任意步骤失败：清理本次已生成的转码/封面对象，记录 `processing_error`，状态置 `FAILED`；未超过最大尝试次数时按间隔自动重试。
7. 处理成功后清理临时目录；重新处理成功时删除该视频旧的转码/封面对象（按 `videoId` 前缀精确匹配）。

### 18.2 状态与可见性

- 状态：`PENDING / PROCESSING / COMPLETED / FAILED`，记录开始/完成时间、尝试次数与失败原因。
- 仅 `COMPLETED` 视频出现在列表、搜索、收藏列表、详情与播放中；`PENDING/PROCESSING/FAILED` 视频详情返回 404，避免误认为可播放。
- `GET /api/videos/{id}/processing-status` 返回 `{status, error}`，投稿页据此轮询；完成后自动跳转详情。
- 处理任务与 F-10 上传任务状态相互独立。

### 18.3 FFmpeg 与配置

| 配置 | 默认值 |
|---|---|
| `VIDEO_PROCESSING_ENABLED` | `true` |
| `VIDEO_FFMPEG_PATH` / `VIDEO_FFPROBE_PATH` | `ffmpeg` / `ffprobe` |
| `VIDEO_PROCESSING_TIMEOUT_SECONDS` | `600` |
| `VIDEO_PROCESSING_MAX_CONCURRENT` | `2` |
| `VIDEO_PROCESSING_MAX_ATTEMPTS` | `3` |
| `VIDEO_PROCESSING_RETRY_DELAY_SECONDS` | `60` |
| `VIDEO_PROCESSING_STALE_TIMEOUT_SECONDS` | `600` |
| `VIDEO_PROCESSING_POLL_INTERVAL_MS` | `5000` |
| `VIDEO_PROCESSING_WORK_DIR` | 系统临时目录 `bilibili-processing` |

- 进程通过参数列表执行，不使用 shell 拼接；超时强制终止；输出日志截断记录，不暴露存储密钥。
- 并发由固定线程池限制；任务通过条件 UPDATE 原子领取，重复领取不会重复处理。
- 服务重启后，超过 `stale-timeout` 的 `PROCESSING` 任务自动回到 `PENDING` 继续处理。
- 无音轨视频可正常转码；不覆盖原始上传对象，输出对象 Key 由后端生成。

## 19. 弹幕系统（F-13）

### 19.1 接口

| 方法 | 路径 | 鉴权 | 说明 |
|---|---|---|---|
| GET | `/api/videos/{videoId}/danmaku?fromMs=&toMs=&limit=` | 无 | 按时间窗口查询正常弹幕，`timeOffsetMs ASC, id ASC` 稳定排序 |
| POST | `/api/videos/{videoId}/danmaku` | Bearer JWT | 发送弹幕，返回完整弹幕 |
| DELETE | `/api/danmaku/{danmakuId}` | Bearer JWT | 仅作者可逻辑删除 |
| POST | `/api/danmaku/{danmakuId}/report` | Bearer JWT | 举报弹幕，同一用户对同一弹幕仅一次 |

### 19.2 规则

- 时间窗口默认 30 秒，最大 60 秒；单次最多返回 500 条；`time_offset_ms` 为相对视频开始的毫秒数。
- 仅查询 `status = NORMAL` 且未逻辑删除的弹幕；视频必须存在且 `processing_status = COMPLETED`。
- 类型支持 `SCROLL` / `TOP` / `BOTTOM`；颜色仅允许 8 种预设色；字号为 `SMALL` / `MEDIUM` / `LARGE`。
- 内容 trim 后 1–100 个 Unicode 码点，禁止换行、控制字符与纯空白；复用 `SensitiveWordChecker`。
- 发送频率：同一用户最小间隔 1 秒，5 分钟最多 20 条；同用户同视频 30 秒内重复内容拒绝。
- 举报原因 1–100 字符，补充说明最多 500 字符；重复举报返回 `40904`。
- 举报审核已由 F-18 补齐（`app_user.role`、`/api/admin/danmaku-reports/**` 与审核页，见 §24）；普通用户举报入口已由 F-19 补齐（弹幕列表举报按钮与举报 Dialog，见 §25）。

### 19.3 前端

- 使用 `danmu.js@1.2.1` 作为渲染引擎，封装在 `DanmakuRenderer` 适配器中，不创建第二个 video，不引入 DPlayer。
- `VideoPlayer` 仅做加法扩展：`onVideoReady`、`children` 弹幕覆盖层、`controlSlot` 控制栏插槽。
- `DanmakuLayer` 将 danmu.js 容器覆盖在视频画面上，`pointer-events-none`，低于控制栏 z-index，全屏时随播放器进入全屏。
- 数据层每 30 秒窗口查询并预取下一窗口，使用 TanStack Query 缓存；seek 时清空当前弹幕并重新加载目标窗口。
- 支持播放/暂停、倍速、视频结束与切换视频时的引擎同步；播放暂停时冻结弹幕。
- 设置项：显示开关、透明度、显示区域、字号、滚动/顶部/底部类型开关、简洁模式；保存于 `localStorage` Key `bilibili:danmaku-settings:v1`，异常数据回退默认值。
- 发送器支持内容、颜色、类型，未登录跳转登录并回跳；发送成功立即进入当前窗口缓存。
- 控制栏提供弹幕开关、设置、弹幕列表；列表仅对本人弹幕显示删除按钮。

### 19.4 验证情况

- 已通过真实后端接口验证：弹幕按时间渲染、滚动/顶部/底部类型、颜色、暂停/继续、开关、透明度调节与持久化、登录发送、本人删除。
- 已通过单元测试覆盖：时间窗口参数、内容/颜色/类型/字号校验、敏感词、频率限制、重复内容、作者删除、重复举报、数据转换、设置持久化。
- 尚未由开发者完成浏览器点击验收：进度条拖动后的 seek 重置、0.5x/2x 倍速、全屏内弹幕、390px 移动端布局。普通用户举报 UI 已由 F-19 补齐（弹幕列表举报按钮、举报 Dialog 与成功提示）；管理员审核页见 §24。这些列入人工验收表。

## 20. 观看历史（F-14）

### 20.1 接口

| 方法 | 路径 | 鉴权 | 说明 |
|---|---|---|---|
| POST | `/api/videos/{videoId}/history` | Bearer JWT | body `{progressSeconds, durationSeconds}`；新增或更新当前用户观看进度 |
| GET | `/api/users/me/history?page=1&size=10` | Bearer JWT | 我的观看历史分页，按最后观看时间倒序，`size` 1–50 |
| GET | `/api/users/me/history/{videoId}` | Bearer JWT | 当前用户对指定视频的历史记录，无记录返回 `null` |
| DELETE | `/api/users/me/history/{videoId}` | Bearer JWT | 删除当前用户的一条观看历史，幂等 |
| DELETE | `/api/users/me/history` | Bearer JWT | 清空当前用户全部观看历史，幂等 |

### 20.2 规则

- `video_watch_history` 使用 `(user_id, video_id)` 唯一索引，同一用户同一视频最多一条记录。
- 写入使用 `INSERT ... ON DUPLICATE KEY UPDATE`：首次创建保留 `created_at`，重复观看更新进度、时长与 `last_watched_at`，逻辑删除后再次观看恢复原记录。
- `userId` 只从 JWT 当前登录用户获取，不接受客户端传入；所有查询/删除/清空都按 `user_id` 隔离。
- 视频必须存在且 `processing_status = COMPLETED`，否则写入返回 404 / `40401`。
- `progressSeconds >= 0`、`durationSeconds > 0`；进度超过服务端记录的视频时长时收敛到总时长，避免写入无效位置。
- 历史列表通过 `video` 联表过滤已删除、不可见或未完成视频，不泄露无权访问的视频信息。
- 列表分页与总数使用同一过滤条件，按 `last_watched_at DESC, id DESC` 稳定排序。
- 响应不返回数据库实体，`id` 与 `videoId` 统一返回字符串。

### 20.3 前端

- `/history` 登录后展示封面、标题、UP 主、最后观看时间、进度条与继续观看入口；支持分页、骨架屏、空态、错误重试。
- 删除单条与清空全部均需二次确认，成功后立即更新当前分页缓存并给出提示；清空后回到第 1 页并显示空态。
- Header 用户菜单新增「观看历史」入口；未登录访问跳转登录并回跳。
- 删除/清空后更新或失效 TanStack Query 历史缓存，避免等待整页刷新。

### 20.4 与 F-12 进度记忆整合

- 匿名用户不请求服务端历史接口，完全沿用 F-12 的 `localStorage` 进度记忆。
- 登录用户优先使用服务端历史恢复；服务端明确无记录时从头播放，不把本地旧进度写回服务端。
- 服务端历史请求失败时降级使用本地进度，不阻塞视频播放。
- 服务端进度在视频元数据加载后按实际时长安全修正：小于 3 秒或距结尾不足 3 秒不恢复，超出时长从头播放。
- 播放中每 12 秒同步一次；暂停、seek、播放结束、页面隐藏/离开时立即提交；初始化阶段不提交 0 秒。
- 同一时刻最多一个同步请求在途，在途期间只保留最新进度，完成后继续发送，避免乱序覆盖；请求失败静默忽略，不影响播放。
- 组件按 `videoId` 隔离同步状态，快速切换视频时旧请求只写入旧视频。

## 21. UP 主主页与关注系统（F-15）

### 21.1 接口

| 方法 | 路径 | 鉴权 | 说明 |
|---|---|---|---|
| GET | `/api/users/{userId}/space` | 无（可选 Bearer） | 公开资料、注册时间、投稿数、关注数、粉丝数、访问者关注状态与 self 标记 |
| GET | `/api/users/{userId}/videos?page=1&size=12` | 无 | UP 主已发布公开视频分页，按发布时间倒序 |
| POST | `/api/users/{userId}/follow` | Bearer JWT | 关注用户，幂等 |
| DELETE | `/api/users/{userId}/follow` | Bearer JWT | 取消关注，幂等 |
| GET | `/api/users/me/following?page=1&size=12` | Bearer JWT | 我的关注分页 |
| GET | `/api/users/me/followers?page=1&size=12` | Bearer JWT | 我的粉丝分页，包含我是否已关注每个粉丝 |

### 21.2 规则

- 用户主页与投稿列表允许匿名访问；不存在或已逻辑删除的用户返回 404 / `40401`。
- `userId` 使用用户主键定位，不使用昵称作为唯一标识。
- 关注关系方向固定为 `follower_id`（发起者）→ `following_id`（被关注者）。
- 禁止关注自己，返回 400 / `40001`；目标用户不存在返回 404 / `40401`。
- `(follower_id, following_id)` 唯一索引 + `INSERT ... ON DUPLICATE KEY UPDATE` 保证并发重复关注不产生重复记录；取消关注使用逻辑删除，重复取消幂等。
- 关注、取关、我的关注、我的粉丝均只使用 JWT 当前登录用户 ID，不接受客户端传入的关注者 ID。
- 关注数、粉丝数均从 `user_follow` 实时统计，并过滤已注销用户；关注列表与粉丝列表按关注时间倒序。
- 主页接口返回 `followed`（匿名恒为 `false`）和 `self`，前端据此展示关注、编辑资料或登录入口。
- 不暴露邮箱、密码哈希、JWT、规范化字段或逻辑删除字段。
- 避免 N+1：主页统计使用独立聚合查询，关注/粉丝列表使用单次 JOIN 与 `EXISTS` 计算关注状态。

### 21.3 视频投稿归属

- `video.user_id` 表示投稿用户；F-10 确认发布时写入当前登录用户 ID。
- `V14` 仅对可确认归属的历史上传视频回填：通过 `video_upload_task.video_id` 与 `COMPLETED` 状态关联。
- 无法确认归属的种子视频保持 `user_id = NULL`，不会随机分配给任何用户，也不会出现在个人主页投稿中。
- 个人主页仅展示该用户、`COMPLETED`、未逻辑删除的视频；查询为数据库分页。

### 21.4 前端

- 新增 `/space/:userId`：头像、昵称、简介、注册时间、投稿/关注/粉丝数、关注按钮与投稿分页；支持 404、加载、空态与错误重试。
- 新增 `/following` 与 `/followers`：分页用户列表，可进入个人主页并直接关注/取消关注；未登录跳转登录并回跳。
- 访问自己的主页不显示关注按钮，改为“编辑资料”；未登录访问他人主页点击“关注”跳转登录。
- 关注/取关使用 Mutation 与乐观更新，失败回滚并提示；成功后更新主页关注状态、粉丝数并失效关注/粉丝列表缓存。
- Header 用户菜单新增“我的主页”“我的关注”“我的粉丝”。
- 视频详情页 UP 主名称、评论区用户头像与昵称可进入对应用户主页；已注销用户不生成链接。

### 21.5 上传任务自动清理与索引

- `UploadTaskCleanupScheduler` 使用 Spring `@Scheduled` 调用现有 `cleanupExpiredTasks()`，不复制清理逻辑。
- 默认启动后延迟 60 秒执行，之后每 1 小时执行；`VIDEO_UPLOAD_CLEANUP_INITIAL_DELAY_MS`、`VIDEO_UPLOAD_CLEANUP_INTERVAL_MS` 可覆盖。
- 单次调度异常只记录警告日志，不终止后续调度；清理逻辑保持原有的“先删对象再标记 EXPIRED、失败保留任务重试”规则。
- 索引检查：`video_upload_task` 现有 `(status, expires_at)` 已匹配 `status = 'PENDING' AND expires_at < ? ORDER BY expires_at`，无需新增。
- 新增索引：`video(user_id, is_deleted, processing_status, created_at DESC, id DESC)`、`user_follow(follower_id, is_deleted, created_at DESC, id DESC)`、`user_follow(following_id, is_deleted, created_at DESC, id DESC)`；主键与唯一索引覆盖关系判断。

## 22. 个人投稿管理（F-16）

### 22.1 接口

| 方法 | 路径 | 鉴权 | 说明 |
|---|---|---|---|
| GET | `/api/users/me/submissions?page=1&size=10&status=&keyword=` | Bearer JWT | 当前用户投稿分页，支持状态筛选与标题搜索 |
| PUT | `/api/videos/{videoId}` | Bearer JWT | 编辑自己投稿的标题、简介与分类 |
| DELETE | `/api/videos/{videoId}` | Bearer JWT | 删除自己的投稿，逻辑删除并清理独占媒体对象 |

### 22.2 我的投稿列表

- 只按 JWT 当前用户 ID 查询，不接受前端传入用户 ID。
- 返回封面、标题、简介、时长、播放量、点赞量、分类、处理状态、失败原因与创建时间。
- 默认按 `created_at DESC, id DESC`；支持 `PENDING/PROCESSING/COMPLETED/FAILED` 状态筛选与标题关键词搜索，筛选变化时前端重置到第 1 页。
- 点赞量通过 `video_like` 子查询返回，避免 N+1。
- 列表包含处理中、处理失败等未发布投稿；已逻辑删除的视频不再出现。
- 状态完全复用 F-10/F-11 的 `VideoProcessingStatus`：
  - `PENDING` → 待处理；
  - `PROCESSING` → 转码中；
  - `COMPLETED` → 已发布；
  - `FAILED` → 处理失败。
- “上传中”只存在于预签名直传阶段，此时尚未创建视频记录，因此不会出现在投稿列表。

### 22.3 投稿编辑

- 仅允许修改标题、简介和分类；视频 ID、上传者、处理状态、播放量、点赞数、媒体地址等字段不可修改。
- 后端从 JWT 获取当前用户 ID，并通过 `user_id` 校验所有权；他人的投稿返回 403，不存在或已删除返回 404。
- 标题 1–120 个字符、简介最多 2000 个字符、分类必须存在；标题或简介命中敏感词时返回 `40003`。
- `PROCESSING` 状态下暂不允许编辑，返回 400；其余状态可编辑。
- 保存后失效我的投稿、首页/搜索、视频详情、UP 主投稿与个人主页缓存。

### 22.4 投稿删除与媒体清理

- 所有权校验通过后，先执行 `video.is_deleted = 1` 的逻辑删除；删除后公开列表、个人主页、详情、评论、弹幕、点赞/收藏状态与观看历史均按既有视频可见性规则不可访问。
- 数据库删除成功后再尽力删除该视频独占的 MinIO 对象：
  - 原始上传对象：`videos/uploads/{userId}/...`；
  - 转码视频：`videos/processed/{videoId}/...`；
  - 生成封面：`covers/generated/{videoId}/...`。
- 只删除能通过用户 ID / 视频 ID 前缀确认归属的对象；外部封面、其他视频对象与共享文件不会被删除。
- 对象删除失败只记录日志，不回滚已提交的数据库删除；软删除记录保留对象 Key，便于后续排查或人工清理。
- 删除处理中视频：处理任务的领取与处理结果更新均带 `is_deleted = 0` 条件；若视频在处理过程中被删除，完成更新影响 0 行，处理服务会清理本次新生成的转码与封面对象。
- 评论、点赞、收藏、弹幕、观看历史记录不跨用户物理清理，依赖既有视频可见性规则保证不可访问；不修改其他用户账号或无关数据。
- 上传任务记录保留用于审计；重复删除返回 404，不会产生 500 或重复副作用。
- 前端删除前通过确认弹窗明确提示不可恢复，成功后立即移除列表项并失效相关缓存。

### 22.5 前端

- 新增 `/submissions`：筛选、标题搜索、服务端分页、加载/空态/错误态。
- 列表存在 `PENDING` / `PROCESSING` 投稿时每 5 秒刷新列表；全部结束后停止轮询。
- 编辑使用受控 Dialog：标题、简介、分类，复用上传表单校验；保存中禁用提交，失败显示明确错误。
- 删除使用 AlertDialog 二次确认；成功或失败均有反馈。
- Header 用户菜单与个人资料页新增“我的投稿”入口。

## 23. 站内通知（F-17）

### 23.1 接口

| 方法 | 路径 | 鉴权 | 说明 |
|---|---|---|---|
| GET | `/api/notifications?page=1&size=20` | Bearer JWT | 当前用户通知分页，`page≥1`、`size` 1–50（默认 20），按 `created_at DESC, id DESC` |
| GET | `/api/notifications/unread-count` | Bearer JWT | 返回 `{ "unreadCount": number }` |
| PUT | `/api/notifications/{notificationId}/read` | Bearer JWT | 单条标记已读，仅接收者可操作 |
| PUT | `/api/notifications/read-all` | Bearer JWT | 当前用户全部未读标记已读 |

`POST /api/videos/{videoId}/comments` 请求体新增可选 `parentId`（正整数）用于回复评论；`CommentVO` 新增 `parentId`、`parentNickname`。`UserVO` 新增 `role`（`USER`/`ADMIN`）。

### 23.2 规则

- 通知类型 `NotificationType`：`VIDEO_LIKE`、`VIDEO_COMMENT`、`COMMENT_REPLY`、`USER_FOLLOW`；关联对象类型 `NotificationTargetType`：`VIDEO`、`COMMENT`、`USER`。
- 点赞：仅首次有效点赞、视频作者非空且非本人时通知视频作者；重复点赞与取消点赞不产生通知。
- 顶层评论：通知视频作者；评论自己的视频不通知；回复评论只通知被回复评论作者，回复自己的评论不通知，不再额外通知视频作者。
- 父评论不存在或与当前视频不一致：400 / `40001`。
- 关注：仅首次有效关注通知被关注用户；重复关注不通知；关注自己由 F-15 既有规则拦截。
- 取消点赞/取消关注不撤回历史通知；关联视频、评论、用户被删除后通知保留，由前端展示“关联内容已删除”或自然落入 404。
- 所有读写只用 JWT 当前用户 ID；操作他人通知 403 / `40301`，通知不存在 404 / `40401`。
- 通知列表不返回接收者 ID、逻辑删除等内部字段；发送者已注销时 `senderNickname` 为空，前端兜底“已注销用户”。

### 23.3 事务与可靠性

- 事件类 `NotificationCreateEvent` 由点赞、评论、关注业务在各自事务内发布。
- `NotificationPublisher.publishAfterCommit`：事务同步激活时注册 `TransactionSynchronization.afterCommit`，提交后调用 `NotificationService.createNotification`；无事务时立即创建；回滚不执行回调。
- 通知创建异常被捕获并记录 `ERROR` 日志，不向点赞/评论/关注主流程传播；`createNotification` 在接收者与触发者相同时直接返回。

### 23.4 关键文件

| 层 | 文件 |
|---|---|
| 枚举 | `common/NotificationType.java`、`common/NotificationTargetType.java` |
| 事件 | `event/NotificationCreateEvent.java`、`event/NotificationPublisher.java` |
| 接口 | `controller/NotificationController.java` |
| 服务 | `service/NotificationService.java`、`service/impl/NotificationServiceImpl.java` |
| 数据 | `entity/UserNotification.java`、`mapper/UserNotificationMapper.java`、`resources/mapper/UserNotificationMapper.xml` |
| DTO/VO | `dto/NotificationPageQuery.java`、`dto/NotificationRow.java`、`vo/NotificationVO.java`、`vo/UnreadCountVO.java` |
| 触发点 | `service/impl/VideoLikeServiceImpl.java`、`service/impl/CommentServiceImpl.java`、`service/impl/UserFollowServiceImpl.java` |
| 迁移 | `db/migration/V16__create_user_notification_and_comment_reply.sql` |
| 前端 | `components/layout/NotificationBell.tsx`、`pages/NotificationsPage.tsx`、`lib/notification-state.ts`、`components/video/CommentSection.tsx`、`layouts/RootLayout.tsx`、`router/index.tsx` |

### 23.5 前端

- Header 登录后显示通知铃铛；未读 0 不显示徽标，超过 99 显示 `99+`；未读数 60 秒轮询（`staleTime` 30 秒）。
- `/notifications`：分页、未读高亮、单条已读、全部已读、空态/加载/错误重试与移动端适配；未登录跳转登录并回跳。
- 未读数 Query Key 附带当前用户 ID，切换账号不复用缓存；已读操作先乐观更新列表与徽标，失败失效缓存并提示。
- 跳转规则：`VIDEO` → `/video/{targetId}`；`COMMENT` → `/video/{videoId}?commentId={targetId}` 并滚动定位、高亮；`USER` → `/space/{targetId}`。
- 评论区新增“回复”入口与“回复 @昵称”展示；发表回复携带 `parentId`。
- 通知接口的 401 已加入前端登录态清理白名单（`lib/auth-state.ts`）。

### 23.6 与原设计的差异

- 原 PRD 只要求“评论回复通知被回复者”，实现与该设计一致；额外实现的是评论列表父评论昵称回填与通知定位参数消费。
- 原 PRD 未定义通知的已读时间字段，实现以 `is_read` + `updated_at` 表达，未新增 `read_at`。
- 前端评论定位仅在目标评论位于当前分页时滚动定位；目标不在当前页时页面提示可能已删除或位于其他分页（未做跨页跳转）。

### 23.7 已知限制

- 轮询与实时推送并存：F-25 增加 SSE 实时通道；SSE 不可用时前端仍保留 60 秒轮询兜底，未读数以服务端查询为准。
- 无通知删除、分类筛选、免打扰与消息偏好设置。
- 评论回复为平铺列表展示，不做楼栋分页；父评论昵称为实时查询，父评论删除后回退“已注销用户”。
- 关联对象删除后不级联清理历史通知。
- 本次文档同步未做 F-17 浏览器人工验收（铃铛、分页、定位高亮的点击验证待开发 Agent 提供）。

### 23.8 测试证据

- 后端：`NotificationServiceImplTest`（10）、`NotificationControllerTest`（6）、`NotificationPublisherTest`（4），并扩展 `CommentServiceImplTest`、`VideoLikeServiceImplTest`、`UserFollowServiceImplTest` 覆盖触发与去重；本次 `mvn test` 全量 358 用例通过。
- 前端：`notification-state.test.ts`（10 用例）、`auth-state.test.ts` 中通知 401 清理用例；本次 `npm run test` 202 用例通过。

## 24. 弹幕举报审核（F-18）

### 24.1 接口

| 方法 | 路径 | 鉴权 | 说明 |
|---|---|---|---|
| GET | `/api/admin/danmaku-reports?page=&size=&status=&reason=&keyword=` | ROLE_ADMIN | 举报分页；`status` 仅 `PENDING/APPROVED/REJECTED`，`reason`/`keyword` ≤100，按 `created_at DESC, id DESC` |
| GET | `/api/admin/danmaku-reports/{id}` | ROLE_ADMIN | 举报详情；不存在 404 / `40401` |
| PUT | `/api/admin/danmaku-reports/{id}/review` | ROLE_ADMIN | 审核举报，body `{ "result": "APPROVED" \| "REJECTED", "note": "≤500 字，可选" }` |

`AdminDanmakuReportVO` 字段：`id`、`danmakuId`、`reporterUserId`、`reporterNickname`、`reporterAvatarUrl`、`danmakuContent`、`danmakuAuthorId`、`danmakuDeleted`、`videoId`、`videoTitle`、`videoCoverUrl`、`reason`、`description`、`status`、`createdAt`、`reviewerUserId`、`reviewerNickname`、`reviewedAt`、`reviewNote`。

### 24.2 角色与鉴权

- `app_user.role`（V17）：`USER`/`ADMIN`，默认 `USER`；注册接口 `AuthServiceImpl.register` 固定写入 `USER`，不接受角色参数。
- `JwtAuthenticationFilter` 每次请求按 JWT 中的 `userId` 从数据库读用户：一律授予 `ROLE_USER`，`role = ADMIN` 额外授予 `ROLE_ADMIN`。角色变更即时生效，旧 Token 不保留已撤销的管理员权限。
- `SecurityConfig` 对 `/api/admin/**` 使用 `hasRole("ADMIN")`；未登录由 `RestAuthenticationEntryPoint` 返回 401 / `40101`，已登录非管理员由 `RestAccessDeniedHandler` 返回 403 / `40301`。
- 审核人 ID 只取自 `Authentication.getName()`，请求体不包含审核人字段。
- 首个管理员：通过正常注册创建账号，再由运维手动执行非 Flyway 脚本 `backend/src/main/resources/db/admin/grant-admin.sql`（脚本不建号、不含密码、应用不自动执行）。

### 24.3 审核流程与并发

1. 校验 `result` 枚举（`APPROVED`/`REJECTED`）与 `note` ≤500 字符。
2. 查询举报详情，不存在 404 / `40401`；状态非 `PENDING` 直接 409 / `40905`。
3. 执行条件更新：`UPDATE ... WHERE id = ? AND status = 'PENDING'`，写入状态、审核人、审核时间、备注；受影响行数为 0 视为并发已处理，返回 409 / `40905`。
4. `APPROVED` 时在同一事务内复用 `VideoDanmakuMapper.deleteById` 逻辑删除弹幕；弹幕已删除时操作幂等。`REJECTED` 不删除弹幕。
5. 返回刷新后的举报详情；历史举报记录不删除，同一条弹幕可保留多条举报各自审核。
6. 并发控制采用带状态条件的原子 UPDATE，未引入版本字段或分布式锁。

### 24.4 关键文件

| 层 | 文件 |
|---|---|
| 角色/状态 | `common/UserRole.java`、`common/DanmakuReportStatus.java`、`common/ErrorCode.java`（新增 `40905`） |
| 安全 | `config/SecurityConfig.java`、`security/JwtAuthenticationFilter.java`、`security/RestAccessDeniedHandler.java` |
| 接口 | `controller/AdminDanmakuReportController.java` |
| 服务 | `service/AdminDanmakuReportService.java`、`service/impl/AdminDanmakuReportServiceImpl.java` |
| 数据 | `entity/VideoDanmakuReport.java`、`mapper/VideoDanmakuReportMapper.java`、`resources/mapper/VideoDanmakuReportMapper.xml` |
| DTO/VO | `dto/DanmakuReportQuery.java`、`dto/AdminDanmakuReportRow.java`、`dto/ReviewDanmakuReportRequest.java`、`vo/AdminDanmakuReportVO.java` |
| 迁移/脚本 | `db/migration/V17__add_danmaku_report_moderation.sql`、`db/admin/grant-admin.sql` |
| 前端 | `pages/admin/AdminDanmakuReportsPage.tsx`、`pages/admin/AdminDanmakuReportDetailPage.tsx`、`components/admin/AdminRouteGuard.tsx`、`lib/admin-report-state.ts`、`layouts/RootLayout.tsx`、`router/index.tsx` |

### 24.5 查询与前端

- 列表 SQL 一次 `LEFT JOIN` 弹幕、视频、举报人与审核人，避免 N+1；关键词对弹幕内容、视频标题、举报人昵称做转义后的 `LIKE ... ESCAPE '/'` 匹配；分页在数据库执行（`LIMIT/OFFSET`，`size` 上限 50）。
- 路由 `/admin/danmaku-reports` 与 `/admin/danmaku-reports/:id` 由 `AdminRouteGuard` 保护：未登录跳登录，非 `ADMIN` 展示“无权访问”；Header“举报审核”入口仅管理员可见。
- 列表支持状态筛选、关键词搜索、URL 状态同步、分页、加载/空态/错误重试；桌面表格 + 移动卡片。
- 详情展示举报人、弹幕、视频、原因与审核信息；`PENDING` 时可填写 ≤500 字备注并提交“举报成立/驳回”，使用 `AlertDialog` 二次确认；审核成功刷新列表与详情缓存。

### 24.6 与原设计的差异

- F-13 PRD/阶段七原设计将“管理员审核”列为 P1 且状态枚举写作 `PENDING/ACCEPTED/REJECTED`；F-18 落地为 `PENDING/APPROVED/REJECTED`。
- 原设计假设“需要新增角色体系”，实现选择在 `app_user` 增加单列 `role`（最小 RBAC），未引入独立角色表或权限表。
- 举报原因仍为用户自由填写，未提供固定原因字典；“按原因筛选”为精确匹配 `reason`，依赖新增索引。

### 24.7 已知限制与待核实

- 未实现完整运营后台（用户管理、弹幕全局检索、举报统计）。
- 普通用户举报入口已由 F-19 补齐（弹幕列表举报按钮与举报 Dialog）；管理员审核页见 §24。
- 管理员授予/撤销仍需运维执行 SQL，无可视化后台与审计表。
- `V17` 仅修改 `status` 列注释（默认值仍为 `PENDING`），未转换历史数据；当前无审核接口写入过 `ACCEPTED`，生产库是否存在手工写入的 `ACCEPTED` 记录待核实。
- 关键词模糊搜索在大数据量下需评估索引或全文检索。
- 本次文档同步未做 F-18 浏览器人工验收（管理员入口、列表筛选、审核弹窗的点击验证待开发 Agent 提供）。

### 24.8 测试证据

- 后端：`AdminDanmakuReportServiceImplTest`（8）、`AdminDanmakuReportControllerTest`（6）、`AdminDanmakuReportSecurityTest`（5，真实装配 `SecurityConfig` + JWT 过滤器验证匿名 401、普通用户 403、管理员列表、管理员审核、使用 JWT 用户 ID）；`JwtAuthenticationFilterTest` 扩展角色解析用例，`AuthServiceImplTest` 覆盖注册默认 `USER`。
- 前端：`admin-report-state.test.ts`（6 用例）覆盖角色识别、状态解析、查询参数与审核请求组装。
- 本次 `mvn test` 全量 358 用例、`npm run test` 216 用例通过，`npm run build` 通过，`npm run lint` 0 error（12 条既有 warning）。

## 25. 弹幕举报前端入口（F-19）

### 25.1 接口

复用 F-13 已实现的举报接口，未新增或修改后端接口：

| 方法 | 路径 | 鉴权 | 请求体 | 说明 |
|---|---|---|---|---|
| POST | `/api/danmaku/{danmakuId}/report` | Bearer JWT | `{reason, description?}` | 举报弹幕；`reason` 1–100 字符，`description` 最多 500 字符；举报人身份由 JWT 确定 |

- 前端复用 `useDanmakuData.reportDanmaku`，其内部基于 Orval 生成的 `useReportDanmaku`。
- 不重复编写 API，不向前端传递举报人 ID。
- 后端返回：成功 `code=0`；重复举报 409 / `40904`；弹幕不存在 404 / `40401`；未登录 401 / `40101`；无权限 403 / `40301`；频控 429 / `42901`。

### 25.2 前端入口与交互

- 入口位于播放器控制栏“弹幕列表”Popover 中，与其他用户弹幕同一行展示一个简洁的旗帜图标按钮。
- 自己的弹幕只显示原有删除入口，不显示举报入口。
- 匿名用户点击举报时跳转登录页，并携带当前视频路径作为 `redirect`，登录后回到原视频。
- 举报 Dialog 提供六类原因：色情低俗、暴力血腥、人身攻击、广告 spam、违法违规、其他；补充说明可选，最多 500 字。
- 未选择原因时提交会提示“请选择举报原因”；补充说明超长时提示错误。
- 提交期间按钮禁用并显示加载态，Dialog 禁止通过取消、遮罩或 Esc 关闭，防止重复提交。
- 提交成功后关闭 Dialog，显示“举报已提交，感谢反馈”提示，当前弹幕行保持展示并标记为已举报，不重新加载弹幕、不删除弹幕。
- 提交失败时保留已选原因和补充说明，允许修改后重新提交。
- 重复举报根据 `40904` 提示“你已经举报过这条弹幕”。

### 25.3 错误与登录态

- `40101`：提示登录过期并跳转登录页。
- `40301`：提示无权举报。
- `40401`：提示弹幕不存在或已删除。
- `40904`：提示重复举报。
- `42901`：提示操作过于频繁。
- 其他错误优先展示后端 `message`，网络异常使用统一兜底文案。
- 弹幕举报接口已加入前端 401 登录态清理白名单，Token 失效时同步退出登录态。

### 25.4 状态与缓存

- 举报成功不调用弹幕查询缓存失效，不重新请求弹幕窗口。
- 举报成功不删除当前弹幕，只将对应行标记为“已举报”，避免再次触发请求。
- 举报请求不修改播放器、弹幕引擎、设置或观看历史状态。
- 同一时刻只允许一个举报请求在途；失败后可重试，成功后可继续选择其他弹幕举报。

### 25.5 关键文件

| 层 | 文件 |
|---|---|
| 举报入口 | `frontend/src/components/video/DanmakuControls.tsx` |
| 举报 Dialog | `frontend/src/components/video/DanmakuReportDialog.tsx` |
| 校验与错误映射 | `frontend/src/lib/danmaku-report.ts` |
| 数据层 | `frontend/src/hooks/useDanmakuData.ts`（复用 `reportDanmaku`） |
| 页面接入 | `frontend/src/pages/VideoDetailPage.tsx` |
| 登录态白名单 | `frontend/src/lib/auth-state.ts` |

### 25.6 测试与验收

- 前端新增 `danmaku-report.test.ts`（13 用例）：原因必选、补充说明 trim/长度边界、自己的弹幕不可举报、匿名可举报、重复举报/401/403/404/429 错误映射、未知错误兜底。
- 扩展 `auth-state.test.ts`：弹幕举报 401 触发登录态清理，其他弹幕接口不误触发。
- 合并 F-20 后 `npm run test` 28 个文件、223 用例通过；`npm run build` 通过；`npm run lint` 0 error（12 条既有 warning）。
- 未执行浏览器 UI 自动化，以下由手动验收：举报按钮在桌面/移动端的可见性、Dialog 原因选择与补充说明、成功提示、重复举报提示、未登录回跳、提交期间防重复点击。

## 26. 个人资料完善（F-20）

### 26.1 接口

复用 F-06 的资料更新接口，未新增接口：

| 方法 | 路径 | 鉴权 | 说明 |
|---|---|---|---|
| GET | `/api/users/me/profile` | Bearer JWT | 返回 `bio`；`editableFields` 增加 `bio` |
| PATCH | `/api/users/me/profile` | Bearer JWT | body `{nickname, version, bio?}`；`bio` 缺省表示不修改，空字符串表示清空 |

- 用户身份只取自认证上下文（`Authentication`），不接受客户端传入用户 ID。
- 未通过鉴权返回 401 / `40101`；版本冲突返回 409 / `40903`。

### 26.2 前后端规则

- 资料页新增个人简介区块：展示态显示当前简介或“还没有填写个人简介”，编辑态使用多行文本框。
- 编辑态提供显式“保存”“取消”：保存中禁用按钮并显示“保存中…”，取消恢复为已保存内容。
- 简介按 Unicode 码点限制 200 个字符，前后端规则一致；前端输入按码点截断，后端 `ProfileValidation.requireValidBio` 再次校验。
- 空简介合法：展示占位文案；提交空字符串表示清空简介，`bio` 缺省（null）表示不修改。
- 保存失败保留用户输入与编辑态并提示错误；版本冲突（409 / `40903`）会刷新资料，用户可重新保存。
- 简介编辑复用昵称/头像的 `app_user.version` 乐观锁，不影响现有昵称自动保存与头像上传逻辑。
- 未新增数据库迁移，`app_user.bio` 沿用 V14 的 `VARCHAR(200)`。
- 前端：`frontend/src/components/profile/BioField.tsx`、`frontend/src/lib/profile-bio.ts`；后端：`ProfileController`、`ProfileServiceImpl`、`ProfileValidation`、`UserMapper.updateProfile`。

### 26.3 测试证据

- 后端：`ProfileServiceImplTest` 覆盖简介正常更新、清空、200 码点边界、超长拒绝、昵称修改时保留简介、无变更短路、乐观锁冲突；`ProfileValidationTest` 覆盖简介 trim/空值/码点长度；`ProfileControllerTest` 覆盖 bio 参数透传。全量 `mvn test` 367 用例通过。
- 前端：`profile-bio.test.ts` 覆盖简介校验、变更判断与错误文案映射。
- 合并 F-19/F-20 后 `npm run test` 28 个文件、223 用例通过；`npm run build` 通过；`npm run lint` 0 error、12 warning。
- 未执行浏览器 UI 自动化，以下由手动验收：`/profile` 简介展示与占位、进入编辑、保存成功、取消恢复、空简介清空、200/201 字符边界、保存失败保留输入、并发编辑版本冲突提示。

## 27. 收藏夹分组（F-21）

### 27.1 数据库与迁移

- 新增 `user_favorite_folder`：`id`、`user_id`、`name VARCHAR(20)`、`name_normalized`、`is_default`、`created_at`、`updated_at`。
- 唯一键 `uk_user_favorite_folder_name(user_id, name_normalized)` 保证同一用户不重名；默认收藏夹名称固定为「默认收藏夹」，配合唯一键保证单默认夹。
- `video_favorite` 增加 `folder_id BIGINT NOT NULL` 与 `idx_favorite_folder_list(folder_id, is_deleted, created_at DESC, id DESC)`；`uk_favorite_user_video(user_id, video_id)` 保持不变。
- `V18__create_user_favorite_folder.sql` 为历史用户创建默认收藏夹，并把历史收藏回填到默认收藏夹；未修改历史迁移。
- 新用户注册时在同一事务内创建默认收藏夹。

### 27.2 接口

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/users/me/favorite-folders` | 收藏夹列表，含 `videoCount`，默认夹在前 |
| POST | `/api/users/me/favorite-folders` | 创建普通收藏夹，body `{name}` |
| GET | `/api/users/me/favorite-folders/{folderId}` | 收藏夹详情 |
| PATCH | `/api/users/me/favorite-folders/{folderId}` | 重命名普通收藏夹 |
| DELETE | `/api/users/me/favorite-folders/{folderId}` | 删除普通收藏夹，收藏迁移到默认夹 |
| GET | `/api/users/me/favorite-folders/{folderId}/videos?page=&size=` | 收藏夹内视频分页 |
| POST | `/api/videos/{videoId}/favorite?folderId=` | 收藏到指定收藏夹 |
| PATCH | `/api/videos/{videoId}/favorite` | body `{folderId}`，移动收藏 |

### 27.3 规则

- 名称 trim 后 1–20 个 Unicode 码点，规范化后同一用户不可重名；重名返回 409 / `40901`。
- 默认收藏夹不可删除、不可重命名；删除普通收藏夹前将其中的有效收藏迁移到默认收藏夹。
- 收藏夹操作只接受认证上下文中的用户 ID；访问其他用户收藏夹统一返回 404 / `40401`。
- 未指定收藏夹时：首次收藏进入默认夹，已收藏时保留原收藏夹；显式指定时切换目标收藏夹。
- 移动收藏、删除收藏夹迁移均不改变 `favoriteCount`；重复移动或移动到同一收藏夹为幂等操作。
- 收藏夹列表的视频数量与分页列表一致，只统计未删除且 `COMPLETED` 的视频。

### 27.4 前端

- `/favorites` 增加收藏夹侧栏/横向列表，展示默认夹、普通夹、视频数量与当前选中项；支持新建、重命名、删除确认与移动端横向滚动。
- 视频详情收藏按钮保留一键收藏/取消，新增下拉选择收藏夹；已收藏时可从下拉移动。
- 收藏夹内视频卡片支持「移动到…」选择目标收藏夹，并在操作后刷新列表与数量。
- 处理加载、空收藏夹、空列表、请求失败、删除确认与操作错误状态。

### 27.5 测试证据

- 后端：`UserFavoriteFolderServiceImplTest`、`VideoFavoriteServiceImplTest`、`FavoriteFolderControllerTest`、`FavoriteControllerTest`、`AuthServiceImplTest` 覆盖默认夹、CRUD、默认夹保护、删除迁移、跨用户越权、指定/默认收藏、移动不改变计数与历史回填相关逻辑。
- 前端：`favorite-folder.test.ts` 覆盖名称校验、ID 解析、默认夹回退与可移动夹过滤。
- 全量 `mvn test` 400 用例、`npm run test` 29 个文件/232 用例通过；`npm run build` 通过；`npm run lint` 0 error、12 warning。
- 未执行浏览器 UI 自动化，以下由手动验收：收藏夹切换与计数、新建/重命名/删除、删除后视频进入默认夹、详情页收藏夹下拉、收藏夹内移动视频、移动端布局。

## 28. 评论 @ 用户（F-22）

### 28.1 数据库与接口

- 新增 `video_comment_mention`：`comment_id`、`mentioned_user_id`、`mentioned_nickname`（提及时的昵称快照）、`created_at`；唯一键 `(comment_id, mentioned_user_id)` 防止重复提及。
- `V19__create_video_comment_mention.sql` 仅新增表，不改历史迁移。
- `POST /api/videos/{videoId}/comments` 的 body 增加可选 `mentionUserIds`。
- 新增 `PATCH /api/comments/{commentId}`，作者可编辑评论内容与提及集合。
- 新增 `GET /api/users/search?keyword=&limit=`，按昵称搜索可提及用户，只返回 `id/nickname/avatarUrl`。
- 评论 `CommentVO` 增加 `mentions: [{userId, nickname}]`，`nickname` 为正文匹配快照。

### 28.2 规则

- 输入框输入 `@` 后按昵称搜索，选中后插入 `@昵称 `；支持一条评论提及多个用户，重复选择同一用户不重复建立关系。
- 后端不直接信任前端 ID：校验用户存在、去重、最多 10 人；新增提及必须能在正文中找到对应 `@昵称`，普通 `@` 文本不会建立关系。
- 评论作者本人被提及时不建立通知；同一评论对同一用户只产生一条关系与一次提及通知。
- 编辑评论时替换提及集合；仅对新增提及发送通知，删除提及不删除历史通知；保留的历史提及允许正文仍是旧昵称快照。
- 删除评论时同时删除提及关系，历史通知保留。
- 提及通知复用 F-17：类型 `COMMENT_MENTION`，关联评论与视频，点击跳转 `/video/{videoId}?commentId={commentId}`。
- 评论列表把正文中匹配的 `@昵称` 渲染为可点击链接，跳转 `/space/{userId}`；昵称变化时按快照展示并保持关系。

### 28.3 前端

- 新增评论输入组件：`@` 触发搜索、加载中/无结果/错误状态、键盘上下选择与 Enter 确认、Esc 关闭、移动端候选列表。
- 删除正文中的 `@昵称` 会同步移除待提交提及；提交时只发送仍存在的提及 ID。
- 自己的评论支持编辑，编辑时还原正文与已有提及，保存后刷新列表。
- 通知中心补充「在评论中提到了你」文案与评论定位链接。

### 28.4 测试证据

- 后端：`CommentServiceImplTest`、`CommentControllerTest`、`UserSearchServiceImplTest`、`UserControllerTest` 覆盖单/多提及、重复提及、普通 @ 文本、不存在用户、正文一致性、自提及、编辑替换与新增通知、删除清理、越权、搜索规范化与通配符。
- 前端：`comment-mentions.test.ts` 覆盖 @ 触发、插入、裁剪、ID 提取与正文分段；`notification-state.test.ts` 覆盖提及通知文案。
- 全量 `mvn test` 421 用例、`npm run test` 30 个文件/242 用例通过；`npm run build` 通过；`npm run lint` 0 error、12 warning。
- 未执行浏览器 UI 自动化，以下由手动验收：@ 搜索与键盘选择、多用户提及、编辑评论还原提及、通知跳转定位、移动端候选列表。

## 29. 视频封面自定义与替换（F-23）

### 29.1 接口与存储

- 复用 `video.cover_url` 与 `ImageTypeDetector`，未新增数据库迁移。
- 新增 `POST /api/videos/cover`（multipart `file`）：投稿前上传草稿封面，返回 `coverUrl`。
- 新增 `PUT /api/videos/{videoId}/cover`（multipart `file`）：投稿者替换封面。
- 新增 `POST /api/videos/{videoId}/cover/frame`（body `{timeSec}`）：复用 FFmpeg 在指定时间点截取画面生成封面。
- 自定义封面存储在 `covers/custom/{userId}/{uuid}.{ext}`，与自动封面 `covers/generated/{videoId}/` 区分；数据库只保存公开地址，不存图片二进制。
- `POST /api/videos/upload/complete` 新增可选 `coverUrl`，仅接受当前用户命名空间下且真实存在的对象。

### 29.2 规则

- 未选择自定义封面时保持原有占位封面 + 转码后 FFmpeg 自动封面逻辑。
- 处理完成时若已有自定义封面，转码流程跳过自动封面生成，避免覆盖用户选择。
- 封面按文件魔数校验格式，仅支持 JPG/PNG/WebP，最大 5 MB；前端额外校验尺寸。
- 只有投稿者本人可修改封面，处理中视频不可修改；管理员无额外覆盖权限，后端强制校验所有权。
- 替换时先更新数据库，再清理旧自定义封面；旧文件仍被其他视频引用时跳过删除，删除失败仅记录日志，不影响数据库中的有效封面地址。
- 新封面使用 UUID 文件名，地址变化避免浏览器缓存旧图。

### 29.3 前端

- 投稿页新增封面卡片：选择/更换/移除、本地预览、上传进度与错误提示、未设置时的自动封面说明。
- 我的投稿新增「封面」入口，弹窗内支持上传替换与从视频选择时间点截取，保存后同步投稿列表、首页/搜索/空间/详情缓存。
- 移动端沿用现有响应式卡片与弹窗布局。

### 29.4 测试证据

- 后端：`VideoCoverServiceImplTest`、`VideoCoverControllerTest` 覆盖格式/大小校验、所有权校验、处理中拦截、替换成功与失败补偿、旧封面清理与引用保护、截取时间校验。
- 前端：`cover-upload.test.ts` 覆盖格式、大小与尺寸校验。
- 全量 `mvn test` 440 用例、`npm run test` 31 个文件/247 用例通过；`npm run build` 通过；`npm run lint` 0 error、12 warning。
- 未执行浏览器 UI 自动化，以下由手动验收：投稿封面选择与预览、替换封面、从视频截取、缓存刷新与移动端布局。

## 30. 用户拉黑与屏蔽（F-24）

### 30.1 数据模型

- 新增 Flyway `V20__create_user_block_and_mute.sql`。
- `user_block`：`blocker_id`（发起拉黑）+ `blocked_id`（被拉黑），唯一键 `(blocker_id, blocked_id)`，逻辑删除 `is_deleted`，带禁止自拉黑 CHECK 约束。
- `user_mute`：`muter_id`（发起屏蔽）+ `muted_id`（被屏蔽），唯一键 `(muter_id, muted_id)`，逻辑删除 `is_deleted`，带禁止自屏蔽 CHECK 约束。
- 两表分别建发起方列表索引与被作用方查询索引；复用 `user_follow`，不重复创建关注结构。用户注销后关联关系保留，但列表查询通过 `app_user.is_deleted = 0` 过滤已注销用户。

### 30.2 接口

- `POST /api/users/{userId}/block`：拉黑用户，幂等；同时解除双方关注关系。
- `DELETE /api/users/{userId}/block`：解除拉黑，幂等；不恢复关注关系。
- `GET /api/users/me/blocked`：我的黑名单分页。
- `POST /api/users/{userId}/mute`：屏蔽用户，幂等。
- `DELETE /api/users/{userId}/mute`：取消屏蔽，幂等。
- `GET /api/users/me/muted`：我的屏蔽列表分页。
- `GET /api/users/{userId}/space` 的 `SpaceProfileVO` 新增 `blocked`、`muted`，分别表示当前访问者的拉黑与屏蔽状态。
- 所有写接口的用户 ID 均取自 JWT 当前用户，路径参数只作为目标用户；全部需要登录。

### 30.3 拉黑行为规则

- 不允许拉黑自己；未登录不可调用；重复拉黑/解除拉黑保持幂等（唯一键 + upsert / 条件逻辑删除）。
- 存在任意方向拉黑关系时：关注接口拒绝新建关注；关注状态查询返回未关注；评论接口拒绝在对方视频下评论及回复对方评论；弹幕发送接口拒绝向对方视频发送弹幕。
- 通知创建入口统一跳过拉黑双方之间的新通知，历史通知保留不删除。
- 解除拉黑只删除当前用户自己的拉黑关系，不自动恢复此前已被解除的关注关系。
- 拉黑与屏蔽互不依赖，可分别操作。

### 30.4 屏蔽内容过滤

- 首页/推荐/搜索共用的 `VideoMapper.searchVideos` 增加访问者参数，分页前通过 `NOT EXISTS user_mute` 过滤被屏蔽用户的视频。
- 用户空间投稿列表：访问者屏蔽空间主人时直接返回空分页，避免空页与数量不一致；空间资料仍可查看并明确提示已屏蔽状态。
- 评论列表在分页 SQL 中排除被屏蔽用户的评论；弹幕按时间窗口查询时通过 `NOT EXISTS user_mute` 在 `LIMIT` 前过滤。
- 匿名访问与未屏蔽用户不受影响；不删除被屏蔽用户的任何内容。

### 30.5 前端

- 个人主页操作区新增「拉黑/已拉黑」「屏蔽/已屏蔽」入口，操作前使用 `AlertDialog` 二次确认，成功后更新主页缓存并刷新相关列表，不整页刷新。
- 已拉黑时隐藏关注按钮；主页展示拉黑/屏蔽状态提示，屏蔽时投稿区提示取消屏蔽后可查看。
- 新增 `/blocked` 我的黑名单与 `/muted` 我的屏蔽页面，支持分页、用户头像昵称、进入个人空间、解除操作与二次确认；Header 用户菜单与个人主页补充入口。
- 移动端沿用现有响应式布局；新增 `user-relationship-state` 纯逻辑复用于状态更新与分页解析。

### 30.6 测试证据

- 后端新增 `UserBlockServiceImplTest`、`UserMuteServiceImplTest`、`UserBlockControllerTest`、`UserMuteControllerTest`，并扩展关注、评论、弹幕、通知、空间、视频列表相关测试，覆盖幂等、自操作拦截、越权边界、拉黑后关注/评论/弹幕限制、屏蔽分页过滤与状态独立。
- 全量 `mvn test` 473 用例通过；`npm run test` 32 个文件/251 用例通过；`npm run build` 通过；`npm run lint` 0 error（仅存量 warning）。
- 未执行浏览器 UI 自动化，前端页面由手动验收。

## 31. 通知实时推送（F-25）

### 31.1 接口

| 方法 | 路径 | 鉴权 | 说明 |
|---|---|---|---|
| POST | `/api/notifications/stream-ticket` | Bearer JWT | 为当前登录用户签发一次性 SSE 票据，返回 `{ "ticket": "...", "expiresInSeconds": 60 }` |
| GET | `/api/notifications/stream?ticket=...` | 一次性票据 | 建立 `text/event-stream` 长连接；票据绑定签发时的 JWT 用户，URL 不接收 userId |

现有通知 REST 接口（分页、未读数、单条已读、全部已读）保持不变，SSE 只负责实时推送。

### 31.2 认证与连接管理

- 浏览器 `EventSource` 无法设置 `Authorization` 头，因此采用「JWT 换一次性票据」：票据由已认证请求签发，绑定当前用户 ID，单次使用，默认 60 秒有效；不把长期 JWT 放入 URL。
- 客户端无法通过 URL 指定 userId，只能接收票据所属用户的通知；票据无效、过期或复用时返回 401 / `40101`。
- 同一用户允许多个连接（多标签页/多客户端），默认上限 10；超过上限返回 429 / `42901`。
- 连接超时默认 30 分钟，服务端每 25 秒发送 `heartbeat`；`onCompletion` / `onTimeout` / `onError` 与心跳发送失败都会移除连接并清理空用户分组。
- 推送在独立单线程执行器中完成，不阻塞通知创建、标记已读等业务请求；单个连接发送失败不影响其他连接与其他用户。

### 31.3 事件类型

| 事件 | 数据 | 说明 |
|---|---|---|
| `connected` | `{ "connected": true }` | 连接建立确认 |
| `notification` | `NotificationVO` | 新通知，复用现有通知展示结构（ID、类型、关联对象、触发者公开资料、内容摘要、创建时间、已读状态） |
| `unread-count` | `{ "unreadCount": number }` | 最新未读数量，始终来自数据库真实统计 |
| `heartbeat` | `{ "timestamp": number }` | 连接心跳 |

### 31.4 数据一致性与断线恢复

- 通知先持久化成功，事务提交后由 `@TransactionalEventListener(AFTER_COMMIT)` 触发 SSE 推送；推送异常只记录日志，不影响通知落库与主流程。
- 用户离线时不建立连接，通知仍正常保存；上线后通过现有 REST 分页接口补齐。
- 未读数量在创建、单条已读、全部已读后按数据库重新统计并推送，不做客户端累加。
- 前端全局 `NotificationRealtimeProvider` 在登录后建立唯一连接，退出登录或切换账号时关闭旧连接并建立新连接；页面组件卸载不会关闭全局连接。
- 断线重连使用指数退避（1 秒起、最大 30 秒），并监听网络恢复与页面可见性；心跳超过 60 秒未更新也主动重连。
- 重连成功后重新拉取未读数量，并刷新当前活动的通知列表以补齐断线期间遗漏的通知；实时插入按通知 ID 去重，仅更新第一页缓存，避免重复展示与分页错位。

### 31.5 关键文件

| 层 | 文件 |
|---|---|
| 控制器 | `controller/NotificationSseController.java` |
| 连接与票据 | `realtime/NotificationSseService.java`、`realtime/NotificationSseTicketService.java` |
| 事件与监听 | `realtime/NotificationRealtimeEvent.java`、`realtime/NotificationSseListener.java` |
| 配置 | `config/NotificationSseProperties.java`、`config/NotificationSseConfig.java`、`application.yaml` |
| 服务集成 | `service/impl/NotificationServiceImpl.java`、`mapper/UserNotificationMapper.java`、`resources/mapper/UserNotificationMapper.xml` |
| 前端 | `contexts/NotificationRealtimeProvider.tsx`、`lib/notification-stream.ts`、`lib/notification-state.ts`、`main.tsx` |

### 31.6 测试证据

- 后端新增 `NotificationSseServiceTest`、`NotificationSseTicketServiceTest`、`NotificationSseListenerTest`、`NotificationSseControllerTest`，并扩展 `NotificationServiceImplTest`；全量 `mvn test` 487 用例通过。
- 前端扩展 `notification-state.test.ts` 覆盖实时插入、去重与非第一页保护；`npm run test` 32 个文件 / 255 用例通过，`npm run build` 通过。
- 本功能不新增 Flyway 迁移，复用 F-17 的 `user_notification` 表；未执行浏览器 UI 自动化，页面由手动验收。

## 32. 视频多清晰度播放（F-26）

### 32.1 数据模型

- 新增 Flyway `V21__create_video_quality.sql` 与 `video_quality` 表，按版本记录清晰度，不向 `video` 主表堆叠字段。
- 关键字段：`video_id`、`quality_label`（360P/480P/720P/1080P）、`quality_rank`、`width`、`height`、`object_key`、`video_url`、`file_size`、`status`（PENDING/PROCESSING/COMPLETED/FAILED）、`error_message`。
- 唯一键 `(video_id, quality_label)` 防止同一视频重复生成相同清晰度；索引 `(video_id, status, quality_rank DESC)` 支撑可用列表查询。
- 历史视频没有 `video_quality` 记录，继续使用 `video.video_url` 单文件播放，无需重新上传。

### 32.2 转码方案

- 复用 F-11 已有的异步处理流程：上传完成后仍由 `VideoProcessingWorker` 领取任务，在后台线程中先标准化转码，再生成清晰度版本，不在 HTTP 请求线程内执行。
- 清晰度阶梯为 360P/480P/720P/1080P，以原始视频短边为基准（横屏按高度、竖屏按宽度）；仅生成不超过原分辨率的档位，短边低于 360 时不生成任何版本，杜绝低清放大冒充高清。
- 每个版本由 FFmpeg 输出 H.264 + AAC 的 MP4，按档位设置码率（约 600/1000/2000/4000 kbps）与音频码率（96/128 kbps），保持宽高比并补齐偶数尺寸。
- 单个版本转码失败只将该版本标记为 FAILED 并记录原因，其他成功版本与视频主流程继续；重试时复用已 COMPLETED 的版本，不重复转码。
- 复用现有并发控制（`app.processing.max-concurrent`）、失败重试与中断恢复机制，未引入 Redis、消息队列等新基础设施。

### 32.3 文件存储与清理

- 清晰度文件写入 MinIO 固定前缀 `videos/quality/{videoId}/{label}.mp4`，与原始上传文件、标准播放文件、封面明确区分。
- 数据库只保存对象 Key 与公开访问地址，不保存视频二进制；处理成功后仅将 COMPLETED 版本提供给前端。
- 删除投稿时复用投稿管理清理流程，按 `videos/quality/{videoId}/` 前缀删除该视频全部清晰度文件，并删除对应记录，不触碰其他视频对象。
- 转码失败不会删除原始视频；临时文件仍在处理工作目录中统一清理。

### 32.4 接口

- `GET /api/videos/{id}/qualities`：返回该视频已成功生成且可播放的清晰度列表，按清晰度从高到低排序；视频不存在或未处理完成返回 404。
- `GET /api/videos/{id}` 的 `VideoDetailVO` 新增 `qualities` 字段，内容同上，播放页无需额外请求即可拿到清晰度。
- 返回结构：`{ label, width, height, url, fileSize }`；播放地址沿用 MinIO 公开只读桶的既有访问方式。

### 32.5 前端播放器

- 在 F-12 播放器控制栏增加清晰度下拉，仅在存在多个可用版本时显示；当前选项即为正在播放的清晰度。
- 切换清晰度时记录当前时间、播放/暂停状态与倍速，加载完成后恢复位置并保持原播放状态，不会跳回开头；加载失败沿用播放器错误提示与重试。
- 用户选择写入浏览器 `localStorage`（`bilibili:video-quality`），下次播放其他视频优先尝试；当前视频不支持时自动回退到其自身最高可用清晰度。
- 播放/暂停、进度条、音量、全屏、倍速、加载与错误处理等原有能力保持不变。

### 32.6 测试证据

- 后端新增 `QualityLadderTest`、`VideoQualityGeneratorTest`、`VideoQualityServiceImplTest`，覆盖档位裁剪、低分辨率不放大、竖屏尺寸、单版本失败隔离、复用已完成版本、仅返回成功版本与安全清理。
- 前端新增 `video-quality.test.ts`，覆盖偏好命中、缺失时回退最高可用、无版本返回空与偏好读写。
- 未执行浏览器 UI 自动化，播放器页面由手动验收。

## 33. 管理员后台基础框架（F-27）

### 33.1 角色与权限

- 角色取值：`USER`（普通用户）、`ADMIN`（平台管理员）、`SUPER_ADMIN`（超级管理员）。
- 复用 `app_user.role` 与现有 JWT 认证，不新增管理员登录系统；F-27 不新增数据库迁移。
- `JwtAuthenticationFilter` 每次请求从数据库读取角色：`ADMIN` 授予 `ROLE_USER` + `ROLE_ADMIN`；`SUPER_ADMIN` 再额外授予 `ROLE_SUPER_ADMIN`。角色变更即时生效，客户端无法通过请求参数或修改 JWT 获得管理员权限。
- `SecurityConfig`：`/api/admin/administrators/**` 要求 `ROLE_SUPER_ADMIN`；其余 `/api/admin/**` 要求 `ROLE_ADMIN` 或 `ROLE_SUPER_ADMIN`。未登录 401 / `40101`，已登录无权限 403 / `40301`。
- 不开放管理员注册或提权接口。初始化沿用非 Flyway 脚本：
  - `backend/src/main/resources/db/admin/grant-admin.sql`：将已注册账号提升为 `ADMIN`。
  - `backend/src/main/resources/db/admin/grant-super-admin.sql`：将已注册账号提升为 `SUPER_ADMIN`。
  - 脚本不含账号、密码或明文哈希，应用不自动执行，重复执行不会创建账号或覆盖密码。

### 33.2 管理接口

| 方法 | 路径 | 鉴权 | 说明 |
|---|---|---|---|
| GET | `/api/admin/dashboard` | `ROLE_ADMIN` / `ROLE_SUPER_ADMIN` | 返回全站统计、最近 5 个注册用户、最近 5 个投稿视频与统计日期 |
| GET | `/api/admin/administrators` | `ROLE_SUPER_ADMIN` | 只读管理员账号列表，仅返回 id、username、nickname、role、createdAt |

统计口径：

- 全站用户/视频/评论/弹幕均为 `is_deleted = 0` 的记录数。
- 今日新增按 `Asia/Shanghai` 自然日计算，区间为 `[today 00:00:00, tomorrow 00:00:00)`，由服务层计算后传入 SQL。
- 六项统计通过一条标量子查询聚合 SQL 返回，最近动态各一条分页查询，不把全表加载到内存。
- 最近投稿包含处理中视频并返回 `processingStatus`，不伪造仅已发布数据。
- 响应不包含密码哈希、JWT 或其他敏感字段。

### 33.3 管理前端

- 独立布局 `/admin`，与前台 `RootLayout` 分离：左侧管理菜单、顶部面包屑、当前管理员角色与昵称、退出登录、返回前台。
- 菜单：管理首页、用户管理、视频管理、评论管理、弹幕管理、管理员管理。
  - 管理首页展示真实统计卡片与最近动态。
  - 弹幕管理复用 F-18 的弹幕举报审核页面。
  - 评论管理由 F-29 补齐（列表、详情上下文与违规删除）。
  - 用户管理由 F-28、评论管理由 F-29、视频管理由 F-30 补齐，占位页已全部下线。
  - 管理员管理仅 `SUPER_ADMIN` 可见，当前为只读账号列表。
- 未登录访问 `/admin` 跳转现有 `/login` 并携带回跳地址；已登录非管理员显示“无权访问”。前端守卫只负责体验，后端独立校验。
- 管理首页处理加载中、接口失败重试、空数据状态；无新增图表依赖。

### 33.4 关键文件

| 层 | 文件 |
|---|---|
| 角色与安全 | `common/UserRole.java`、`security/JwtAuthenticationFilter.java`、`config/SecurityConfig.java` |
| 管理首页 | `controller/AdminDashboardController.java`、`service/AdminDashboardService.java`、`service/impl/AdminDashboardServiceImpl.java`、`mapper/AdminDashboardMapper.java`、`resources/mapper/AdminDashboardMapper.xml` |
| 管理员列表 | `controller/AdminAdministratorController.java`、`service/AdminAdministratorService.java`、`service/impl/AdminAdministratorServiceImpl.java`、`mapper/UserMapper.java` |
| DTO/VO | `dto/AdminDashboardStatisticsRow.java`、`dto/AdminRecentUserRow.java`、`dto/AdminRecentVideoRow.java`、`vo/AdminDashboardVO.java`、`vo/AdminDashboardStatsVO.java`、`vo/AdminRecentUserVO.java`、`vo/AdminRecentVideoVO.java`、`vo/AdminAccountVO.java` |
| 初始化脚本 | `resources/db/admin/grant-admin.sql`、`resources/db/admin/grant-super-admin.sql` |
| 前端布局/路由 | `layouts/AdminLayout.tsx`、`router/index.tsx`、`components/admin/AdminRouteGuard.tsx`、`components/admin/SuperAdminRouteGuard.tsx` |
| 前端页面 | `pages/admin/AdminDashboardPage.tsx`、`pages/admin/AdminPlaceholderPage.tsx`、`pages/admin/AdminAdministratorsPage.tsx` |
| 前端逻辑/接口 | `lib/admin-role.ts`、`lib/admin-nav.ts`、`api/admin-dashboard.ts`、`components/admin/AdminPageHeader.tsx` |

### 33.5 测试证据

- 后端新增 `AdminDashboardServiceImplTest`、`AdminAdministratorServiceImplTest`、`AdminDashboardControllerTest`、`AdminApiSecurityTest`，并扩展 `JwtAuthenticationFilterTest`。
- 安全测试使用真实 `SecurityConfig` + JWT 过滤器验证：匿名 401、普通用户 403、普通用户携带伪造 `role` 参数仍 403、ADMIN 可访问管理首页但访问管理员列表 403、SUPER_ADMIN 可访问管理首页与管理员列表。
- 全量 `mvn test` 61 个套件 / 493 用例通过；`npm run test` 34 个文件 / 260 用例通过；`npm run build` 通过；`npm run lint` 0 error。
- 未执行浏览器 UI 自动化，管理后台页面由人工验收。

## 34. 管理员后台用户管理（F-28）

### 34.1 数据模型与迁移

- 新增 `V22__add_user_ban_and_admin_operation.sql`（V21 已被 F-26 的视频清晰度表占用），不改动历史迁移。
- `app_user` 新增：
  - `status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE'`：`ACTIVE` / `BANNED`，存量用户默认 `ACTIVE`。
  - `ban_reason`、`banned_at`、`banned_by`：最近一次封禁原因、时间与操作管理员。
  - 索引 `idx_app_user_status_created (status, created_at DESC, id DESC)`。
- 新增 `user_admin_operation` 操作记录表：`admin_user_id`、`target_user_id`、`operation_type`、`reason`、`created_at`，并按被操作用户与管理员的查询建立索引。
- 不删除用户账号、视频、评论、弹幕、收藏等任何既有数据。

### 34.2 接口

| 方法 | 路径 | 鉴权 | 说明 |
|---|---|---|---|
| GET | `/api/admin/users` | ROLE_ADMIN / ROLE_SUPER_ADMIN | 用户分页；`page,size,uid?,nickname?,status?,sort?` |
| GET | `/api/admin/users/{id}` | ROLE_ADMIN / ROLE_SUPER_ADMIN | 用户详情（资料、统计、最近 10 条投稿、最近封禁信息） |
| POST | `/api/admin/users/{id}/ban` | ROLE_ADMIN / ROLE_SUPER_ADMIN | 封禁；body `{reason}` 必填 |
| POST | `/api/admin/users/{id}/unban` | ROLE_ADMIN / ROLE_SUPER_ADMIN | 解封；body `{reason?}` 可选 |
| GET | `/api/admin/users/{id}/operations` | ROLE_ADMIN / ROLE_SUPER_ADMIN | 该用户封禁/解封操作记录分页 |

### 34.3 规则

- 权限：`/api/admin/**` 统一要求 `ROLE_ADMIN` 或 `ROLE_SUPER_ADMIN`；操作管理员 ID 只取自 `Authentication`，请求体不含管理员字段，无法伪造。
- 查询校验：`page ≥ 1`、`size ∈ [1,50]`、`uid` 正整数、`nickname ≤ 20`、`status ∈ {ACTIVE,BANNED}`、`sort ∈ {LATEST,OLDEST}`（默认 `LATEST`）。
- 列表只查询展示字段（UID、登录名、昵称、头像、角色、状态、注册时间、投稿数），不查询或返回 `password_hash`、JWT 等敏感信息。
- 封禁：
  - 目标用户不存在 404；管理员账号受保护，返回 403。
  - 原因必填且 ≤ 500 字符；重复封禁 409。
  - 使用 `UPDATE ... WHERE status='ACTIVE'` 条件更新，并发重复封禁只有一个事务成功。
  - 当前实现为永久封禁，未实现封禁期限与自动解封。
- 解封：仅 `BANNED` 用户可解封，重复解封 409；原因可选。
- 封禁立即生效：`JwtAuthenticationFilter` 每次请求按 `userId` 读取数据库状态，`BANNED` 时清空认证上下文，受保护接口返回 401，旧 JWT 无法绕过；登录接口在密码校验通过后额外拒绝封禁账号（403）。
- 封禁与解封操作记录在同一事务内写入 `user_admin_operation`，记录管理员、目标用户、操作类型、原因与时间。

### 34.4 前端

- 路由 `/admin/users`、`/admin/users/:id` 复用现有 `AdminRouteGuard`，未新建后台 Layout、侧边栏或登录系统。
- 页面组件与 API 请求分离：页面位于 `pages/admin/`，接口封装在 `api/admin-users.ts`，纯状态逻辑在 `lib/admin-user-state.ts`，便于后续替换为 Orval 生成代码或整合进管理后台。
- 列表：UID 精确搜索、昵称搜索、状态筛选、注册时间排序、URL 状态同步、服务端分页、桌面表格 + 移动卡片。
- 详情：现有资料与统计（投稿/评论/粉丝/关注）、最近投稿、封禁/解封二次确认弹窗（必填/可选原因）与操作记录分页。
- Header 仅对管理员展示「用户管理」入口。

### 34.5 已知限制

- 仅支持永久封禁，未实现封禁期限、到期自动解封与封禁通知。
- 未接入全站统一审计系统，操作记录只覆盖用户封禁/解封。
- 列表昵称搜索为 `LIKE` 模糊匹配，大数据量下可能需要索引或全文检索优化。

## 35. 管理员评论管理与弹幕管理整合（F-29）

### 35.1 评论管理接口

| 方法 | 路径 | 鉴权 | 说明 |
|---|---|---|---|
| GET | `/api/admin/comments` | `ROLE_ADMIN` / `ROLE_SUPER_ADMIN` | 服务端分页；`page`、`size`（≤50）、`commentId?`、`userId?`、`videoId?`、`keyword?`（≤100，匹配评论内容）、`status?`（`ACTIVE`/`DELETED`）、`sort?`（`asc`/`desc`，默认 `desc`） |
| GET | `/api/admin/comments/{id}` | `ROLE_ADMIN` / `ROLE_SUPER_ADMIN` | 评论详情，包含作者、视频、父评论与最多 50 条直接回复 |
| DELETE | `/api/admin/comments/{id}` | `ROLE_ADMIN` / `ROLE_SUPER_ADMIN` | 删除评论，body `{ "reason": "≤500 字，必填" }` |
| GET | `/api/admin/comments/{id}/operations` | `ROLE_ADMIN` / `ROLE_SUPER_ADMIN` | 查询该评论的管理员操作记录 |

### 35.2 实现要点

- 列表与详情均一次 `LEFT JOIN` `video`、`app_user`，避免 N+1；列表只返回 ID、内容、用户、视频、时间、状态与父评论 ID。
- `commentId` / `userId` / `videoId` 仅接受正整数，`keyword` 经 LIKE 通配符转义；支持按评论时间正序/倒序。
- 删除沿用 `video_comment.is_deleted` 逻辑删除规范，通过 `UPDATE ... WHERE id = ? AND is_deleted = 0` 防止并发重复删除，并清理评论 @ 提及关系。
- 删除原因由请求体必填，操作管理员 ID 只取自 JWT，不接受前端传入；删除与操作记录写入同一事务。
- `admin_comment_operation` 仅追加，记录内容类型、内容 ID、操作类型、原因、操作管理员与时间；弹幕操作记录继续复用 F-18 的 `video_danmaku_report` 审核字段，不重复建表。
- 前端 `/admin/comments` 提供评论 ID、关键词、用户 UID、视频 ID 搜索与状态筛选、时间排序、分页；`/admin/comments/:id` 展示上下文、删除确认（必须填写原因）与操作记录。
- 弹幕管理复用 F-18 的 `/api/admin/danmaku-reports/**` 接口与 `/admin/danmaku-reports` 页面，仅将菜单入口整合为“弹幕管理”。

### 35.3 关键文件

| 层 | 文件 |
|---|---|
| Controller | `controller/AdminCommentController.java` |
| Service | `service/AdminCommentService.java`、`service/impl/AdminCommentServiceImpl.java` |
| 数据 | `mapper/AdminCommentMapper.java`、`resources/mapper/AdminCommentMapper.xml`、`entity/AdminCommentOperation.java`、`mapper/AdminCommentOperationMapper.java`、`resources/mapper/AdminCommentOperationMapper.xml` |
| DTO/VO | `dto/AdminCommentQuery.java`、`dto/AdminCommentRow.java`、`dto/AdminCommentOperationRow.java`、`dto/AdminDeleteCommentRequest.java`、`vo/AdminCommentListVO.java`、`vo/AdminCommentDetailVO.java`、`vo/AdminCommentContextVO.java`、`vo/AdminCommentOperationVO.java` |
| 迁移 | `db/migration/V23__create_admin_comment_operation.sql` |
| 前端 | `api/admin-comments.ts`、`lib/admin-comment-state.ts`、`pages/admin/AdminCommentsPage.tsx`、`pages/admin/AdminCommentDetailPage.tsx`、`lib/admin-nav.ts`、`router/index.tsx` |

### 35.4 测试证据

- 后端新增 `AdminCommentControllerTest`、`AdminCommentSecurityTest`、`AdminCommentServiceImplTest`，覆盖分页与筛选映射、关键词转义、详情父评论/回复、逻辑删除与操作记录、重复删除冲突、不存在评论、匿名 401、普通用户 403、管理员可访问且操作人取自 JWT。
- 前端新增 `admin-comment-state.test.ts`，并更新 `admin-nav.test.ts`；未执行浏览器 UI 自动化，页面由人工验收。

## 36. 管理员后台视频管理（F-30）

> 分支交付时功能编号写作 F-28，与 F-28 管理员用户管理冲突，整合时统一改为 **F-30**。

### 36.1 数据模型与迁移

- 新增 Flyway `V24__add_video_admin_management.sql`（原 `V22` 与 F-28 用户管理撞号、`V23` 已被 F-29 评论管理占用），不改动历史迁移与既有视频数据。
- `video` 新增两个独立状态字段，存量视频默认公开且审核通过：
  - `review_status VARCHAR(20) NOT NULL DEFAULT 'APPROVED'`：`PENDING` / `APPROVED` / `REJECTED`。
  - `visibility_status VARCHAR(20) NOT NULL DEFAULT 'VISIBLE'`：`VISIBLE` 公开 / `HIDDEN` 管理员下架。
- 状态口径保持独立：`is_deleted` 表示用户主动删除，`processing_status` 表示视频处理状态，`review_status` 表示审核状态，`visibility_status` 表示管理员下架状态。
- 新增索引 `idx_video_admin_filter (visibility_status, review_status, created_at DESC, id DESC)` 与 `idx_video_admin_user (user_id, created_at DESC, id DESC)`。
- 新增 `video_admin_operation` 操作记录表：`video_id`、`admin_user_id`、`operation_type`（`TAKEDOWN`/`RESTORE`）、`reason`、`created_at`，按视频与管理员建立查询索引。
- 下架不删除视频记录、原始视频文件或清晰度文件，只切换 `visibility_status`。

### 36.2 接口

| 方法 | 路径 | 鉴权 | 说明 |
|---|---|---|---|
| GET | `/api/admin/videos` | ROLE_ADMIN / ROLE_SUPER_ADMIN | 视频分页；`page,size,videoId?,title?,userId?,reviewStatus?,visibilityStatus?,sort?` |
| GET | `/api/admin/videos/{id}` | ROLE_ADMIN / ROLE_SUPER_ADMIN | 视频详情：资料、投稿用户、分类、审核/处理/可见状态、播放/点赞/收藏统计与清晰度列表 |
| POST | `/api/admin/videos/{id}/takedown` | ROLE_ADMIN / ROLE_SUPER_ADMIN | 下架；body `{reason}` 必填 |
| POST | `/api/admin/videos/{id}/restore` | ROLE_ADMIN / ROLE_SUPER_ADMIN | 恢复；body `{reason?}` 可选 |
| GET | `/api/admin/videos/{id}/operations` | ROLE_ADMIN / ROLE_SUPER_ADMIN | 该视频下架/恢复操作记录分页 |

### 36.3 规则

- 权限：沿用 F-27 的 `/api/admin/**` 规则；匿名 401，普通用户 403；操作管理员 ID 只从 `Authentication` 获取，请求体无法指定。
- 查询校验：`page ≥ 1`、`size ∈ [1,50]`、`videoId`/`userId` 正整数、`title ≤ 120`（LIKE 通配符转义）、`reviewStatus ∈ {PENDING,APPROVED,REJECTED}`、`visibilityStatus ∈ {VISIBLE,HIDDEN}`、`sort ∈ {LATEST,OLDEST}`（默认 `LATEST`）。
- 列表只返回视频 ID、封面、标题、投稿用户 UID/昵称、投稿时间、审核状态、处理状态与可见状态，不返回 `source_object_key`、MinIO 凭证等内部信息。
- 下架：原因必填且 ≤ 500 字符；使用 `UPDATE ... WHERE visibility_status='VISIBLE'` 条件更新，并发重复下架只有一个事务成功，重复下架返回 409。
- 恢复：仅 `HIDDEN` 视频可恢复，重复恢复返回 409；只修改可见状态，不改变 `processing_status` 与 `review_status`，处理失败视频恢复后仍不可播放。
- 公开访问过滤：列表、搜索、详情、播放量自增、清晰度、处理状态、UP 主主页投稿列表与投稿数均要求 `visibility_status='VISIBLE'` 且 `review_status='APPROVED'`；下架后普通用户统一得到 404。
- 下架与恢复在同一事务内写入 `video_admin_operation`，记录管理员、视频、操作类型、原因与时间；本功能不构建全站审计系统。

### 36.4 前端

- 复用 F-27 的 `AdminRouteGuard`、`AdminLayout`、集中菜单配置与 Axios 封装，未新建后台布局或登录体系。
- 菜单 `/admin/videos` 取消“待开放”标记；新增路由 `/admin/videos`、`/admin/videos/:id`，占位页 `AdminPlaceholderPage` 已无使用入口。
- 列表：标题关键词、视频 ID 精确、投稿 UID 搜索，审核状态与可见状态筛选，投稿时间排序，URL 状态同步，服务端分页，桌面表格与移动卡片。
- 详情：封面、简介、投稿用户、分类、审核/处理/可见状态、播放/点赞/收藏统计、清晰度标签、管理员预览入口、下架/恢复二次确认弹窗与操作记录分页。
- 播放能力复用现有公开播放地址与清晰度版本，不重复实现播放器。
- 处理加载中、空数据、请求失败重试、操作成功与失败提示。

### 36.5 测试证据

- 后端新增 `AdminVideoServiceImplTest`、`AdminVideoControllerTest`、`AdminVideoSecurityTest`，并扩展 `VideoServiceImplTest`。
- 覆盖范围：服务端分页与筛选参数/标题通配符转义、详情字段与统计映射、下架写入操作记录、下架原因必填、重复下架与并发冲突、下架不删除视频记录、恢复只切换可见状态并写入记录、重复恢复冲突、操作记录分页；真实 `SecurityConfig` + JWT 下匿名 401、普通用户 403、管理员操作身份取自 Token；公开详情/清晰度/处理状态接口对已下架或审核未通过视频返回 404。
- 全量 `mvn test` 74 个套件 / 584 用例、`npm run test` 38 个文件 / 281 用例通过；`npm run build` 通过；`npm run lint` 0 error、12 warning。
- 未执行浏览器 UI 自动化，管理后台视频页面由人工验收。
- 未执行浏览器 UI 自动化，管理后台视频页面由人工验收。

## 37. 已知限制与后续可扩展


已明确不做：

- 刷新 Token、多设备会话、服务端强制登出、Token 黑名单。
- 邮箱/手机号注册、验证码、找回密码、修改密码。
- 第三方登录、OAuth2、完整 RBAC 权限体系（当前仅 `USER`/`ADMIN`/`SUPER_ADMIN` 单值角色）、管理员后台完整业务模块（F-27 基础框架、F-28 用户管理、F-29 评论与弹幕管理、F-30 视频管理已完成，举报全量管理与全站审计未实现）。
- 头像历史、多套头像、头像 CDN、头像内容审核。
- 资料页扩展字段编辑（性别、生日等；个人简介编辑已由 F-20 补齐）。
- 登录失败次数限制与风控。
- 评论楼中楼（多级嵌套与楼栋分页）、评论点赞、图片/富文本、评论敏感词与审核。
- 视频切片、HLS/DASH 自适应流、推荐算法（多清晰度已由 F-26 实现）。
- 弹幕点赞/搜索/图片/语音、实时多人推送、弹幕屏蔽词、除举报审核外的运营后台能力（举报审核见 F-18）。
- 点赞/收藏用户列表、防刷与风控。
- 全文检索、拼音搜索、搜索热词与搜索历史。
- 投稿封面裁剪/滤镜、封面内容审核、断点续传、上传内容审核、原始视频对象自动清理、手动重试接口。
- 投稿处理失败后的自动重试入口、重新上传、批量删除、投稿审核与后台管理。
- 删除媒体对象失败后的自动重试任务（当前仅记录日志并保留软删除记录中的对象 Key）。
- 观看历史批量选择删除、历史搜索、观看统计图表、推荐算法、多设备实时同步、未登录历史迁移、复杂观看时长统计。
- 互关标记、关注推荐、粉丝分组、关注/粉丝管理后台。

后续候选功能（未实现）：HLS/DASH 自适应流、封面编辑、全文检索、通知免打扰与消息偏好设置、管理员后台举报全量管理/全站操作审计、被封禁或审核不通过视频的申诉流程。
