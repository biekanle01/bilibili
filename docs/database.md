# 视频弹幕网站数据库设计

本文档依据 `backend/src/main/resources/db/migration/` 下的 Flyway 迁移文件与当前实体/Mapper 整理。**表结构以迁移脚本为准**；如迁移与后续实体出现差异，以迁移为准并在文档中注明。

- 数据库：MySQL 8.4（`docker-compose.yml`）
- 数据库名：`bilibili`
- 迁移目录：`backend/src/main/resources/db/migration/`
- 当前最新迁移：`V25`
- 下一次可用版本：`V25`

## 1. 全局约定

| 约定 | 说明 |
|---|---|
| 引擎/字符集 | InnoDB，`utf8mb4` / `utf8mb4_unicode_ci`；`app_user.username_normalized` 使用 `utf8mb4_bin` |
| 主键 | `BIGINT AUTO_INCREMENT`；API 层序列化为字符串 |
| 外键 | **全库无物理外键**，一致性由业务层保证 |
| 逻辑删除 | `is_deleted TINYINT`，0 正常 / 1 删除；MyBatis-Plus 全局自动过滤 |
| 时间 | `DATETIME`，时区按 `Asia/Shanghai`；多数表有 `created_at`，部分有 `updated_at` |
| 关系表幂等 | 唯一键 + `INSERT ... ON DUPLICATE KEY UPDATE`（复活）+ 逻辑删除取消 |
| 枚举 | 以 `VARCHAR` 保存 Java 枚举名，校验由服务端负责 |
| 索引命名 | `uk_*` 唯一索引，`idx_*` 普通索引 |

## 2. 表清单

| 表 | 用途 | 引入迁移 |
|---|---|---|
| `video` | 视频元数据、播放量、分类、处理状态、审核与可见状态 | `V1`（`V3`/`V9`/`V11`/`V14`/`V15`/`V24` 扩展） |
| `app_user` | 用户账号、资料、角色、账号状态 | `V4`（`V6`/`V14`/`V17`/`V22` 扩展） |
| `video_comment` | 视频评论与回复关系 | `V5`（`V16` 扩展 `parent_comment_id`） |
| `video_like` | 视频点赞关系 | `V7` |
| `video_favorite` | 视频收藏关系 | `V8`（`V18` 增加 `folder_id`） |
| `user_favorite_folder` | 用户收藏夹分组 | `V18` |
| `video_category` | 视频分类字典 | `V9` |
| `video_upload_task` | 预签名上传任务 | `V10` |
| `video_danmaku` | 弹幕 | `V12` |
| `video_danmaku_report` | 弹幕举报与审核信息 | `V12`（`V17` 扩展审核字段） |
| `video_watch_history` | 观看历史与进度 | `V13` |
| `user_follow` | 用户关注关系 | `V14` |
| `user_notification` | 站内通知 | `V16` |
| `video_comment_mention` | 评论 @ 用户关系 | `V19` |
| `user_block` | 用户拉黑关系 | `V20` |
| `user_mute` | 用户内容屏蔽关系 | `V20` |
| `video_quality` | 视频多清晰度版本 | `V21` |
| `user_admin_operation` | 管理员封禁/解封操作记录 | `V22` |
| `admin_comment_operation` | 管理员评论操作记录 | `V23` |
| `video_admin_operation` | 管理员视频下架/恢复操作记录 | `V24` |
| `user_session` | 多设备登录会话、Refresh Token 摘要、设备信息 | `V25` |
| `token_blacklist` | 已撤销 Access Token 的 jti 黑名单 | `V25` |
| `password_reset_token` | 一次性密码重置凭证（仅摘要） | `V25` |
| `user_avatar_history` | 头像历史、审核状态与当前头像标记 | `V25` |

另有 Flyway 自管表 `flyway_schema_history`，不属于业务表。

## 3. ER 关系

```mermaid
erDiagram
    app_user ||--o{ video : "user_id 投稿归属(可空)"
    app_user ||--o{ video_comment : "user_id"
    app_user ||--o{ video_like : "user_id"
    app_user ||--o{ video_favorite : "user_id"
    app_user ||--o{ video_danmaku : "user_id"
    app_user ||--o{ video_watch_history : "user_id"
    app_user ||--o{ user_follow : "follower_id"
    app_user ||--o{ user_follow : "following_id"
    app_user ||--o{ video_upload_task : "user_id"
    app_user ||--o{ user_notification : "recipient_id"
    app_user ||--o{ user_notification : "sender_id"
    app_user ||--o{ video_danmaku_report : "reporter_user_id / reviewer_user_id"
    video ||--o{ video_comment : "video_id"
    video ||--o{ video_like : "video_id"
    video ||--o{ video_favorite : "video_id"
    video ||--o{ video_danmaku : "video_id"
    video ||--o{ video_watch_history : "video_id"
    video |o--o{ user_notification : "video_id(可空)"
    video_category ||--o{ video : "category_id(可空)"
    video_upload_task |o--o| video : "video_id 发布结果"
    video_comment ||--o{ video_comment : "parent_comment_id 自引用"
    video_danmaku ||--o{ video_danmaku_report : "danmaku_id"
    app_user ||--o{ user_admin_operation : "admin_user_id / target_user_id"
```

以上为逻辑关系，数据库中没有物理外键。

## 4. 核心表结构

### 4.1 `video`

| 字段 | 类型 | 约束/默认 | 含义 |
|---|---|---|---|
| `id` | BIGINT | PK | 视频 ID |
| `user_id` | BIGINT | NULL | 投稿用户 ID；种子数据可空 |
| `title` | VARCHAR(120) | NOT NULL | 标题 |
| `cover_url` | VARCHAR(500) | NOT NULL | 封面 URL；上传初期占位，处理后为 MinIO 地址 |
| `video_url` | VARCHAR(500) | NOT NULL | 播放 MP4 URL |
| `source_object_key` | VARCHAR(255) | NULL | 原始上传对象 Key |
| `duration_sec` | INT | NOT NULL | 时长（秒） |
| `play_count` | BIGINT | NOT NULL DEFAULT 0 | 播放量，原子自增 |
| `up_name` | VARCHAR(60) | NOT NULL | UP 主展示名（发布时复制昵称，冗余） |
| `category_id` | BIGINT | NULL | 分类 ID |
| `description` | TEXT | NULL | 视频简介 |
| `processing_status` | VARCHAR(20) | NOT NULL DEFAULT 'COMPLETED' | `PENDING`/`PROCESSING`/`COMPLETED`/`FAILED` |
| `processing_error` | VARCHAR(1000) | NULL | 最近失败原因 |
| `processing_attempts` | INT | NOT NULL DEFAULT 0 | 处理尝试次数 |
| `processing_started_at` | DATETIME | NULL | 最近处理开始时间 |
| `processing_completed_at` | DATETIME | NULL | 处理完成时间 |
| `width` / `height` | INT | NULL | 分辨率 |
| `codec` | VARCHAR(50) | NULL | 编码格式 |
| `file_size` | BIGINT | NULL | 标准播放文件大小 |
| `created_at` | DATETIME | NOT NULL DEFAULT CURRENT_TIMESTAMP | 创建时间 |
| `review_status` | VARCHAR(20) | NOT NULL DEFAULT 'APPROVED' | 审核状态：`PENDING`/`APPROVED`/`REJECTED`（`V24`） |
| `visibility_status` | VARCHAR(20) | NOT NULL DEFAULT 'VISIBLE' | 可见状态：`VISIBLE`/`HIDDEN`（管理员下架，`V24`） |
| `is_deleted` | TINYINT | NOT NULL DEFAULT 0 | 逻辑删除 |

索引：

- `idx_video_list(is_deleted, created_at DESC, id DESC)`
- `idx_video_category_list(category_id, is_deleted, created_at DESC, id DESC)`
- `idx_video_play_sort(is_deleted, play_count DESC, id DESC)`
- `idx_video_processing(processing_status, processing_attempts, id)`
- `idx_video_user_published(user_id, is_deleted, processing_status, created_at DESC, id DESC)`
- `idx_video_user_manage(user_id, is_deleted, created_at DESC, id DESC)`
- `idx_video_admin_filter(visibility_status, review_status, created_at DESC, id DESC)`
- `idx_video_admin_user(user_id, created_at DESC, id DESC)`

状态口径：`is_deleted`（用户删除）、`processing_status`（转码处理）、`review_status`（审核）、`visibility_status`（管理员下架）四者相互独立，公开查询需同时满足 `is_deleted = 0`、`processing_status = 'COMPLETED'`、`review_status = 'APPROVED'`、`visibility_status = 'VISIBLE'`。

### 4.2 `app_user`

| 字段 | 类型 | 约束/默认 | 含义 |
|---|---|---|---|
| `id` | BIGINT | PK | 用户 ID |
| `username` | VARCHAR(20) | NOT NULL | 登录名，保留原始大小写用于展示 |
| `username_normalized` | VARCHAR(20) utf8mb4_bin | NOT NULL，UNIQUE `uk_user_username_normalized` | trim + 小写，唯一性依据 |
| `password_hash` | VARCHAR(100) | NOT NULL | BCrypt 哈希 |
| `nickname` | VARCHAR(20) | NOT NULL | 昵称 |
| `nickname_normalized` | VARCHAR(128) utf8mb4_bin | NOT NULL，UNIQUE `uk_user_nickname_normalized` | NFKC + 小写 + 空白折叠；`V25` 扩容以容纳兼容字符展开结果，`V6` 回填为 LOWER(TRIM) |
| `avatar_url` | VARCHAR(500) | NULL | 头像地址 |
| `bio` | VARCHAR(200) | NULL | 个人简介；资料页可编辑，最多 200 字符 |
| `role` | VARCHAR(20) | NOT NULL DEFAULT 'USER' | `USER` / `ADMIN` / `SUPER_ADMIN`（F-27 扩展取值，无结构变更） |
| `status` | VARCHAR(20) | NOT NULL DEFAULT 'ACTIVE' | 账号状态：`ACTIVE` / `BANNED`（`V22`） |
| `ban_reason` / `banned_at` / `banned_by` | VARCHAR(500) / DATETIME / BIGINT | NULL | 最近一次封禁原因、时间与操作管理员（`V22`） |
| `version` | INT | NOT NULL DEFAULT 0 | 资料乐观锁 |
| `created_at` / `updated_at` | DATETIME | NOT NULL | 时间 |
| `is_deleted` | TINYINT | NOT NULL DEFAULT 0 | 逻辑删除 |

索引：`idx_app_user_status_created(status, created_at DESC, id DESC)`（`V22`，管理员列表状态筛选与注册时间排序）。

### 4.3 `video_comment`

`id`、`video_id`、`user_id`、`parent_comment_id`（`V16`，可空，顶层评论为 NULL）、`content VARCHAR(500)`、`created_at`、`is_deleted`。

索引：`idx_comment_video_list(video_id, is_deleted, created_at DESC, id DESC)`。无唯一键，允许重复评论；`parent_comment_id` 无单独索引。

### 4.4 `video_like`

`id`、`video_id`、`user_id`、`created_at`、`is_deleted`（0 已点赞 / 1 已取消）。

- UNIQUE `uk_like_video_user(video_id, user_id)`
- INDEX `idx_like_video_count(video_id, is_deleted)`

### 4.5 `video_favorite`

`id`、`user_id`、`video_id`、`folder_id`（所属收藏夹，`V18` 起非空）、`created_at`（再次收藏刷新）、`is_deleted`。

- UNIQUE `uk_favorite_user_video(user_id, video_id)`：同一用户同一视频只有一条有效收藏关系，收藏总数与收藏夹无关。
- INDEX `idx_favorite_user_list(user_id, is_deleted, created_at DESC, id DESC)`
- INDEX `idx_favorite_video_count(video_id, is_deleted)`
- INDEX `idx_favorite_folder_list(folder_id, is_deleted, created_at DESC, id DESC)`

> `video_like` 唯一键视频在前，`video_favorite` 用户在前，列序差异由主要查询方向决定。

### 4.6 `video_category`

`id`、`name VARCHAR(50)`（UNIQUE `uk_category_name`）、`sort_order INT DEFAULT 0`、`created_at`、`updated_at`、`is_deleted`。

索引：`idx_category_sort(is_deleted, sort_order, id)`。种子数据：动画、影视、汽车、生活、科技。

### 4.7 `video_upload_task`

`id`、`upload_id VARCHAR(64)`（UNIQUE）、`user_id`、`object_key VARCHAR(255)`（UNIQUE）、`original_filename`、`content_type`、`declared_size`、`status VARCHAR(20)`（`PENDING`/`COMPLETED`/`CANCELLED`/`EXPIRED`）、`video_id`（可空）、`expires_at`、`created_at`、`updated_at`。

索引：

- `uk_upload_task_upload_id(upload_id)`
- `uk_upload_task_object_key(object_key)`
- `idx_upload_task_user(user_id, status)`
- `idx_upload_task_cleanup(status, expires_at)`

该表不保存标题、简介、分类，发布时由 `complete` 请求提交。

### 4.8 `video_danmaku`

`id`、`video_id`、`user_id`、`content VARCHAR(100)`、`time_offset_ms BIGINT`、`type VARCHAR(20)`（`SCROLL`/`TOP`/`BOTTOM`）、`color VARCHAR(7)`（默认 `#FFFFFF`）、`font_size VARCHAR(10)`（`SMALL`/`MEDIUM`/`LARGE`）、`status VARCHAR(20)`（`NORMAL`/`REJECTED`）、`created_at`、`is_deleted`。

索引：

- `idx_danmaku_video_time(video_id, status, is_deleted, time_offset_ms, id)`
- `idx_danmaku_user_created(user_id, created_at)`

### 4.9 `video_danmaku_report`

`id`、`danmaku_id`、`reporter_user_id`、`reason VARCHAR(100)`、`description VARCHAR(500)`、`status VARCHAR(20)`（`PENDING`/`APPROVED`/`REJECTED`）、`created_at`、`reviewer_user_id`（`V17`，可空）、`reviewed_at`（`V17`，可空）、`review_note`（`V17`，可空）。

索引：

- UNIQUE `uk_danmaku_report_user(danmaku_id, reporter_user_id)`
- `idx_danmaku_report_status(status, created_at, id)`
- `idx_danmaku_report_danmaku(danmaku_id, status)`
- `idx_danmaku_report_reason(reason)`

该表没有 `is_deleted`，举报记录不删除；同一条弹幕可保留多条举报并分别审核。

> 历史差异：`V12` 的 `status` 注释为 `PENDING/ACCEPTED/REJECTED`，`V17` 修改为 `PENDING/APPROVED/REJECTED`，但未做数据转换。当前代码不写入 `ACCEPTED`；生产库是否存在历史 `ACCEPTED` 记录**待核实**。

### 4.10 `video_watch_history`

`id`、`user_id`、`video_id`、`progress_seconds INT DEFAULT 0`、`duration_seconds INT DEFAULT 0`、`last_watched_at`、`created_at`、`updated_at`、`is_deleted`。

- UNIQUE `uk_watch_history_user_video(user_id, video_id)`
- INDEX `idx_watch_history_user_last(user_id, is_deleted, last_watched_at DESC, id DESC)`

### 4.11 `user_follow`

`id`、`follower_id`（发起关注者）、`following_id`（被关注者）、`created_at`、`updated_at`、`is_deleted`（0 关注中 / 1 已取消）。

- UNIQUE `uk_user_follow_pair(follower_id, following_id)`
- INDEX `idx_user_follow_following(follower_id, is_deleted, created_at DESC, id DESC)`（我的关注）
- INDEX `idx_user_follow_followers(following_id, is_deleted, created_at DESC, id DESC)`（我的粉丝）
- CHECK `chk_user_follow_not_self(follower_id <> following_id)`

### 4.12 `user_notification`

`id`、`recipient_id`、`sender_id`、`type VARCHAR(30)`（`VIDEO_LIKE`/`VIDEO_COMMENT`/`COMMENT_REPLY`/`USER_FOLLOW`）、`target_type VARCHAR(20)`（`VIDEO`/`COMMENT`/`USER`）、`target_id`、`video_id`（可空，评论回复定位视频）、`content VARCHAR(500)`（可空）、`is_read TINYINT DEFAULT 0`、`created_at`、`updated_at`、`is_deleted`。

索引：

- `idx_notification_recipient_list(recipient_id, is_deleted, created_at DESC, id DESC)`
- `idx_notification_recipient_unread(recipient_id, is_deleted, is_read)`

当前没有通知删除 API，`is_deleted` 为后续扩展预留。

### 4.13 `user_favorite_folder`

`id`、`user_id`、`name VARCHAR(20)`、`name_normalized VARCHAR(20)`、`is_default TINYINT DEFAULT 0`、`created_at`、`updated_at`。

- UNIQUE `uk_user_favorite_folder_name(user_id, name_normalized)`：同一用户收藏夹不重名。
- INDEX `idx_user_favorite_folder_list(user_id, is_default DESC, created_at, id)`。
- CHECK `chk_user_favorite_folder_default(is_default IN (0,1))`。
- 每个用户一个默认收藏夹，名称固定「默认收藏夹」；默认夹不可删除、不可重命名。
- `video_favorite.folder_id` 指向本表，删除普通收藏夹时其收藏迁移到默认收藏夹。

### 4.14 `user_admin_operation`

管理员用户管理操作记录，只追加，不物理删除、不逻辑删除。

| 字段 | 类型 | 约束/默认 | 含义 |
|---|---|---|---|
| `id` | BIGINT | PK | 主键 |
| `admin_user_id` | BIGINT | NOT NULL | 操作管理员 ID |
| `target_user_id` | BIGINT | NOT NULL | 被操作用户 ID |
| `operation_type` | VARCHAR(20) | NOT NULL | `BAN` / `UNBAN` |
| `reason` | VARCHAR(500) | NULL | 操作原因（封禁必填，解封可选） |
| `created_at` | DATETIME | NOT NULL DEFAULT CURRENT_TIMESTAMP | 操作时间 |

索引：`idx_user_admin_operation_target(target_user_id, created_at DESC, id DESC)`、`idx_user_admin_operation_admin(admin_user_id, created_at, id)`。

### 4.15 `video_quality`

视频多清晰度版本记录（F-26），每个视频按原始分辨率生成 360P/480P/720P/1080P，历史视频无记录时继续使用 `video.video_url` 单文件播放。

| 字段 | 类型 | 约束/默认 | 含义 |
|---|---|---|---|
| `id` | BIGINT | PK | 主键 |
| `video_id` | BIGINT | NOT NULL | 视频 ID |
| `quality_label` | VARCHAR(20) | NOT NULL | 清晰度标识：`360P`/`480P`/`720P`/`1080P` |
| `quality_rank` | INT | NOT NULL | 清晰度排序，数值越大越清晰 |
| `width` / `height` | INT | NOT NULL | 该版本像素宽高 |
| `object_key` | VARCHAR(255) | NULL | MinIO 对象 Key（`videos/quality/{videoId}/{label}.mp4`） |
| `video_url` | VARCHAR(500) | NULL | 播放地址 |
| `file_size` | BIGINT | NULL | 文件大小（字节） |
| `status` | VARCHAR(20) | NOT NULL DEFAULT 'PENDING' | `PENDING`/`PROCESSING`/`COMPLETED`/`FAILED` |
| `error_message` | VARCHAR(1000) | NULL | 转码失败原因 |
| `created_at` / `updated_at` | DATETIME | NOT NULL | 时间 |

索引：UNIQUE `uk_video_quality_label(video_id, quality_label)`；`idx_video_quality_video(video_id, status, quality_rank DESC)`。

### 4.16 `admin_comment_operation`

`id`、`comment_id`、`video_id`（可空）、`content_type VARCHAR(20)`（当前固定 `COMMENT`）、`action VARCHAR(20)`（当前 `DELETE`）、`reason VARCHAR(500)`、`operator_user_id`、`created_at`。

索引：

- `idx_admin_comment_operation_comment(comment_id, created_at DESC, id DESC)`
- `idx_admin_comment_operation_operator(operator_user_id, created_at DESC)`

仅追加，不随评论逻辑删除而清理；弹幕审核记录继续复用 `video_danmaku_report` 的 `reviewer_user_id`/`reviewed_at`/`review_note`，不重复建表。

### 4.17 `video_admin_operation`

`id`、`video_id`、`admin_user_id`、`operation_type VARCHAR(20)`（`TAKEDOWN` 下架 / `RESTORE` 恢复）、`reason VARCHAR(500)`（可空，下架时必填）、`created_at`。

索引：

- `idx_video_admin_operation_video(video_id, created_at DESC, id DESC)`
- `idx_video_admin_operation_admin(admin_user_id, created_at, id)`

仅追加，不随视频逻辑删除而清理；下架与恢复在同一事务内写入。本表只覆盖视频下架/恢复，不等于全站审计。

### 4.18 `V25` 账号安全与头像历史

| 表 | 关键字段 | 索引与约束 |
|---|---|---|
| `user_session` | `session_id`、`user_id`、`refresh_token_hash`、`previous_refresh_token_hash`、`device_name`、`os`、`browser`、`ip_address`、`user_agent`、`login_at`、`last_active_at`、`expires_at`、`revoked_at`、`status` | `uk_user_session_session_id`；`idx_user_session_user_status`、`idx_user_session_refresh_hash`、`idx_user_session_previous_hash`、`idx_user_session_expires_at` |
| `token_blacklist` | `jti`、`user_id`、`session_id`、`expires_at` | `uk_token_blacklist_jti`；`idx_token_blacklist_expires_at` |
| `password_reset_token` | `user_id`、`token_hash`、`expires_at`、`used_at`、`ip_address` | `uk_password_reset_token_hash`；`idx_password_reset_user(user_id, created_at)` |
| `user_avatar_history` | `user_id`、`object_key`、`avatar_url`、`image_format`、`file_size`、`width`、`height`、`review_status`、`review_note`、`is_current` | `idx_avatar_history_user(user_id, created_at)`、`idx_avatar_history_current(user_id, is_current)` |

说明：

- `user_session.session_id` 是服务端权威设备身份；`User-Agent` 仅作展示，可伪造。
- Refresh Token 只保存 SHA-256 摘要；轮换后旧摘要进入 `previous_refresh_token_hash` 用于重放检测。
- `token_blacklist` 按 Access Token 的 `jti` 撤销，回收任务删除 `expires_at < now` 的记录。
- `password_reset_token` 一次性使用；`used_at` 非空或过期即失效。
- `user_avatar_history` 用 `is_current` 区分当前头像与历史头像，`app_user.avatar_url` 仅保存当前公开地址。

## 5. Flyway 迁移历史

| 版本 | 文件 | 内容 |
|---|---|---|
| `V1` | `create_video_table` | `video` 表与列表索引 |
| `V2` | `insert_video_data` | 12 条种子视频 |
| `V3` | `migrate_media_to_minio` | 种子媒体 URL 改写为 MinIO 公开地址 |
| `V4` | `create_user_table` | `app_user` 表、`username_normalized` 唯一索引 |
| `V5` | `create_video_comment_table` | `video_comment` 表 |
| `V6` | `add_user_profile_fields` | `nickname_normalized` 唯一索引、`version`、重名兜底 |
| `V7` | `create_video_like_table` | `video_like` 表 |
| `V8` | `create_video_favorite_table` | `video_favorite` 表 |
| `V9` | `create_video_category_and_video_category_id` | `video_category` 表、`video.category_id`、排序索引与初始分类 |
| `V10` | `create_video_upload_task_table` | `video_upload_task` 表 |
| `V11` | `add_video_processing_fields` | 视频处理状态、元信息、原始对象 Key、处理索引 |
| `V12` | `create_video_danmaku_tables` | `video_danmaku`、`video_danmaku_report` |
| `V13` | `create_video_watch_history_table` | `video_watch_history` |
| `V14` | `add_video_owner_and_user_follow` | `video.user_id`、归属回填、`app_user.bio`、`user_follow` |
| `V15` | `add_video_management_index` | 我的投稿管理索引 |
| `V16` | `create_user_notification_and_comment_reply` | `user_notification`、`video_comment.parent_comment_id` |
| `V17` | `add_danmaku_report_moderation` | `app_user.role`、举报审核字段、`APPROVED` 注释、原因索引 |
| `V18` | `create_user_favorite_folder` | `user_favorite_folder`、历史用户默认夹、`video_favorite.folder_id` 回填 |
| `V19` | `create_video_comment_mention` | `video_comment_mention` 评论 @ 用户关系 |
| `V20` | `create_user_block_and_mute` | `user_block`、`user_mute` |
| `V21` | `create_video_quality` | `video_quality` 表、`(video_id, quality_label)` 唯一键、清晰度查询索引 |
| `V22` | `add_user_ban_and_admin_operation` | `app_user.status`、封禁信息、状态索引、`user_admin_operation` |
| `V23` | `create_admin_comment_operation` | `admin_comment_operation` 表与评论/操作人索引 |
| `V24` | `add_video_admin_management` | `video.review_status`/`visibility_status`、两个管理索引、`video_admin_operation` |
| `V25` | `account_security_and_avatar_history` | `nickname_normalized` 扩容至 VARCHAR(128)、`user_session`、`token_blacklist`、`password_reset_token`、`user_avatar_history` |

约束：

- 已应用迁移不可修改；结构变更只能追加 `V25+`。
- 含数据回填的迁移（`V6`/`V9`/`V11`/`V14`/`V18`）重放依赖当时数据状态。
- 不要为了文档整理新增迁移。

## 6. 无外键下的一致性保证

| 关系 | 保证手段 | 残留风险 |
|---|---|---|
| 互动 → 视频 | 写前校验视频存在且可见，否则 404 | 视频逻辑删除后互动记录保留，查询侧过滤 |
| 互动 → 用户 | JWT 过滤器查 `app_user` | 注销用户的历史互动保留 |
| `video.user_id` → 用户 | 发布时写当前用户；`V14` 按上传任务回填 | 种子视频 `user_id` 为 NULL |
| `video.category_id` → 分类 | 发布/编辑时校验分类存在 | 分类删除无级联 |
| 评论回复 | 创建时校验父评论存在且属于同一视频 | 父评论删除后回复保留 |
| 通知 → 用户/视频 | 触发方写 ID；查询 `LEFT JOIN app_user` | 关联对象删除后通知保留 |
| 举报审核 | 条件更新 `WHERE status='PENDING'`，同事务删除弹幕 | 历史举报不删除、不级联 |
| 角色 | 注册固定 `USER`；运维执行 `grant-admin.sql` / `grant-super-admin.sql`；每次请求读库 | 无角色变更审计 |
| 账号封禁 | `app_user.status` 条件更新；JWT 过滤器每次请求读库；封禁/解封同事务写 `user_admin_operation` | 当前无封禁期限与自动解封 |
| 唯一性 | 各 `uk_*` 唯一索引 | — |
| 计数 | `play_count` 原子自增；点赞/收藏/关注实时 COUNT | 不同计数策略并存 |

## 7. 变更兼容性

1. **加列不改列**：修改 VARCHAR 长度/类型需评估历史数据与唯一索引，尤其 `nickname_normalized`。
2. 关系表增加属性优先新增列或附属表，不破坏 `uk_*` 与 upsert 范式。
3. 引入冗余计数字段需要迁移回填、事务同步与并发测试。
4. 多码率/多版本视频需要 `video` 子表，播放器、处理、搜索、投稿全链路回归。
5. 深分页可平滑改为键集分页，现有列表索引已包含 `(created_at DESC, id DESC)`。
6. 角色扩展为多角色/权限表需新增关联表，不能直接改变 `app_user.role` 语义；`/api/admin/**` matcher 需同步调整。F-27 仅新增 `SUPER_ADMIN` 取值，`VARCHAR(20)` 无需迁移。
7. 弹幕、观看历史、通知是未来数据增长较快的表，扩展前评估清理与归档策略。
