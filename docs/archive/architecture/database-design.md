# 数据库设计文档

> 依据：`backend/src/main/resources/db/migration/` V1–V17 全部迁移文件（逐字段核对）+ Entity/Mapper。
> 原则：**以迁移文件为最终结构依据**，Entity 仅作映射参考；本文档不修改任何迁移。
> 迁移脚本共 **V1–V17**（代码基线已至 V17），下一可用版本 **V18**；本地开发库当前仅实际执行到 V15，V16/V17 需重启后端由 Flyway 完成后即生效（AGENTS.md 中"currently V12"为滞后描述，以本文为准）。

## 1. 总览

### 1.1 业务表清单（12 张）

| 表 | 用途 | 引入迁移 | 所属阶段 |
|---|---|---|---|
| `video` | 视频元数据与处理状态 | V1（V3/V9/V11/V14/V15 扩展） | [阶段一](./phases/phase-01-foundation-video-media.md)/五/六/九 |
| `app_user` | 用户账号与资料 | V4（V6/V14/V17 扩展） | [阶段二](./phases/phase-02-account-profile.md)/九/十（角色） |
| `video_comment` | 视频评论 | V5（V16 扩展回复关系） | [阶段三](./phases/phase-03-interaction.md)/十 |
| `video_like` | 视频点赞关系 | V7 | 阶段三 |
| `video_favorite` | 视频收藏关系 | V8 | 阶段三 |
| `video_category` | 视频分类字典 | V9 | [阶段五](./phases/phase-05-discovery-upload.md) |
| `video_upload_task` | 预签名上传任务 | V10 | 阶段五 |
| `video_danmaku` | 弹幕 | V12 | [阶段七](./phases/phase-07-danmaku.md) |
| `video_danmaku_report` | 弹幕举报 | V12（V17 扩展审核信息） | 阶段七 |
| `video_watch_history` | 观看历史/进度 | V13 | [阶段八](./phases/phase-08-watch-history.md) |
| `user_follow` | 用户关注关系 | V14 | [阶段九](./phases/phase-09-space-follow.md) |
| `user_notification` | 站内通知 | V16 | [阶段十](./phases/phase-10-notification.md) |

另有 Flyway 自管表 `flyway_schema_history`（非业务表）。

> F-16（V15）只新增索引，不新增表；F-17（V16）新增 `user_notification` 与 `video_comment.parent_comment_id`；F-18（V17）扩展 `app_user.role` 与 `video_danmaku_report` 审核字段。

### 1.2 全局设计约定

- 引擎 InnoDB，字符集 `utf8mb4` / `utf8mb4_unicode_ci`（`app_user.username_normalized` 例外用 `utf8mb4_bin`）。
- 主键统一 `BIGINT AUTO_INCREMENT`；API 层 ID 序列化为字符串。
- **全库无外键**：表间关系由业务层校验（一致性约束见 §4）。
- 逻辑删除统一 `is_deleted TINYINT`（0 正常/1 删除），MyBatis-Plus 全局配置自动过滤（`logic-delete-field: isDeleted`）；手写 XML 显式带 `is_deleted=0`。
- 时间统一 `DATETIME`（无时区列），`created_at DEFAULT CURRENT_TIMESTAMP`，多数表 `updated_at ON UPDATE CURRENT_TIMESTAMP`。
- 关系表幂等范式：唯一键 + `INSERT ... ON DUPLICATE KEY UPDATE is_deleted=0`（复活）+ 软删取消。用于 like/favorite/follow/watch_history。
- 索引命名：`uk_*` 唯一、`idx_*` 普通；列表索引普遍含 `is_deleted` 与 `created_at DESC, id DESC` 稳定排序。
- 枚举状态以 `VARCHAR` 存 Java 枚举名（`processing_status`、`type`、`status`、`role`），校验由服务端完成，数据库只给默认值。

### 1.3 实体关系图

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
```

（逻辑关系，非物理外键。）

## 2. 表结构详解

### 2.1 video（V1 + V3 + V9 + V11 + V14 + V15）

| 字段 | 类型 | 约束/默认 | 含义 | 来源 |
|---|---|---|---|---|
| id | BIGINT | PK AUTO_INCREMENT | 视频 ID | V1 |
| user_id | BIGINT | NULL | 投稿用户 ID，种子数据可空 | V14 |
| title | VARCHAR(120) | NOT NULL | 标题 | V1 |
| cover_url | VARCHAR(500) | NOT NULL | 封面 URL（MinIO 公开 URL；上传初期为 picsum 占位） | V1 |
| video_url | VARCHAR(500) | NOT NULL | 播放 MP4 URL | V1 |
| source_object_key | VARCHAR(255) | NULL | 原始上传对象键 | V11 |
| duration_sec | INT | NOT NULL | 时长（秒） | V1 |
| play_count | BIGINT | NOT NULL DEFAULT 0 | 播放量（冗余计数，原子自增） | V1 |
| up_name | VARCHAR(60) | NOT NULL | UP 主展示名（发布时复制昵称，冗余） | V1 |
| category_id | BIGINT | NULL | 分类 ID | V9 |
| description | TEXT | NULL | 简介 | V1 |
| processing_status | VARCHAR(20) | NOT NULL DEFAULT 'COMPLETED' | PENDING/PROCESSING/COMPLETED/FAILED | V11 |
| processing_error | VARCHAR(1000) | NULL | 最近失败原因 | V11 |
| processing_attempts | INT | NOT NULL DEFAULT 0 | 处理尝试次数 | V11 |
| processing_started_at | DATETIME | NULL | 最近处理开始 | V11 |
| processing_completed_at | DATETIME | NULL | 处理完成 | V11 |
| width / height | INT | NULL | 分辨率 | V11 |
| codec | VARCHAR(50) | NULL | 编码 | V11 |
| file_size | BIGINT | NULL | 标准播放文件大小 | V11 |
| created_at | DATETIME | NOT NULL DEFAULT CURRENT_TIMESTAMP | 创建 | V1 |
| is_deleted | TINYINT | NOT NULL DEFAULT 0 | 逻辑删除 | V1 |

索引：`idx_video_list(is_deleted,created_at DESC,id DESC)`（V1）、`idx_video_category_list(category_id,is_deleted,created_at DESC,id DESC)`、`idx_video_play_sort(is_deleted,play_count DESC,id DESC)`（V9）、`idx_video_processing(processing_status,processing_attempts,id)`（V11）、`idx_video_user_published(user_id,is_deleted,processing_status,created_at DESC,id DESC)`（V14）、`idx_video_user_manage(user_id,is_deleted,created_at DESC,id DESC)`（V15，我的投稿列表含未完成投稿）。

生命周期：种子（V2）或上传发布（completeUpload）创建 → 处理状态机流转 → COMPLETED 后可搜索/播放/计播放量/进投稿列表 → 逻辑删除（F-16 提供 `DELETE /api/videos/{id}`，仅投稿人可删除）。

### 2.2 app_user（V4 + V6 + V14 + V17）

| 字段 | 类型 | 约束 | 含义 | 来源 |
|---|---|---|---|---|
| id | BIGINT | PK | 用户 ID | V4 |
| username | VARCHAR(20) | NOT NULL | 登录名（保留大小写展示） | V4 |
| username_normalized | VARCHAR(20) utf8mb4_bin | NOT NULL, **UNIQUE** `uk_user_username_normalized` | trim+小写，唯一性依据 | V4 |
| password_hash | VARCHAR(100) | NOT NULL | BCrypt | V4 |
| nickname | VARCHAR(20) | NOT NULL | 昵称（2–16 码点业务校验） | V4 |
| nickname_normalized | VARCHAR(20) | NOT NULL, **UNIQUE** `uk_user_nickname_normalized` | NFKC+小写+空白折叠（运行期）；V6 回填用 LOWER(TRIM) | V6 |
| avatar_url | VARCHAR(500) | NULL | 头像（V4 预留 NULL，F-06 启用） | V4 |
| bio | VARCHAR(200) | NULL | 简介（仅主页展示，无编辑 API） | V14 |
| role | VARCHAR(20) | NOT NULL DEFAULT 'USER' | 角色 `USER` / `ADMIN`；注册固定 USER，运维脚本提权 | V17 |
| version | INT | NOT NULL DEFAULT 0 | 资料乐观锁 | V6 |
| created_at / updated_at | DATETIME | NOT NULL | 时间 | V4 |
| is_deleted | TINYINT | NOT NULL DEFAULT 0 | 逻辑删除（注销） | V4 |

### 2.3 video_comment（V5 + V16）

`id`、`video_id`、`user_id`、`content VARCHAR(500)`、`parent_comment_id BIGINT NULL`（V16，顶层评论为空，回复指向被回复评论）、`created_at`、`is_deleted`；索引 `idx_comment_video_list(video_id,is_deleted,created_at DESC,id DESC)`。无唯一键（允许重复评论）；`parent_comment_id` 无索引，查询只按主键批量读取父评论。

### 2.4 video_like（V7）

`id`、`video_id`、`user_id`、`created_at`（首次点赞）、`is_deleted`（0 已赞/1 取消）；`uk_like_video_user(video_id,user_id)`、`idx_like_video_count(video_id,is_deleted)`。

### 2.5 video_favorite（V8）

`id`、`user_id`、`video_id`、`created_at`（再次收藏刷新）、`is_deleted`；`uk_favorite_user_video(user_id,video_id)`、`idx_favorite_user_list(user_id,is_deleted,created_at DESC,id DESC)`、`idx_favorite_video_count(video_id,is_deleted)`。

> 注意：V7 唯一键视频在前（计数导向），V8 用户在前（列表导向），列序差异是查询方向决定的。

### 2.6 video_category（V9）

`id`、`name VARCHAR(50) UNIQUE uk_category_name`、`sort_order INT DEFAULT 0`、`created_at/updated_at`、`is_deleted`；`idx_category_sort(is_deleted,sort_order,id)`。种子 5 类：动画/影视/汽车/生活/科技。

### 2.7 video_upload_task（V10）

`id`、`upload_id VARCHAR(64) UNIQUE`、`user_id`、`object_key VARCHAR(255) UNIQUE`、`original_filename VARCHAR(255)`、`content_type VARCHAR(100)`、`declared_size BIGINT`、`status VARCHAR(20) DEFAULT 'PENDING'`（PENDING/COMPLETED/CANCELLED/EXPIRED）、`video_id BIGINT NULL`、`expires_at DATETIME`、`created_at/updated_at`；`idx_upload_task_user(user_id,status)`、`idx_upload_task_cleanup(status,expires_at)`。**不存标题/简介/分类**（complete 时提交）。

生命周期：init 创建 PENDING（TTL 3600s）→ 直传 → complete 置 COMPLETED 并记 video_id / cancel 置 CANCELLED / 过期清理置 EXPIRED（F-15 起每小时调度）。

### 2.8 video_danmaku（V12）

`id`、`video_id`、`user_id`、`content VARCHAR(100)`、`time_offset_ms BIGINT`、`type VARCHAR(20) DEFAULT 'SCROLL'`、`color VARCHAR(7) DEFAULT '#FFFFFF'`、`font_size VARCHAR(10) DEFAULT 'MEDIUM'`、`status VARCHAR(20) DEFAULT 'NORMAL'`（NORMAL/REJECTED）、`created_at`、`is_deleted`；`idx_danmaku_video_time(video_id,status,is_deleted,time_offset_ms,id)`、`idx_danmaku_user_created(user_id,created_at)`。

### 2.9 video_danmaku_report（V12 + V17）

`id`、`danmaku_id`、`reporter_user_id`、`reason VARCHAR(100)`、`description VARCHAR(500) NULL`、`status VARCHAR(20) DEFAULT 'PENDING'`（V17 修改注释为 `PENDING/APPROVED/REJECTED`；V12 原注释为 `PENDING/ACCEPTED/REJECTED`，`ACCEPTED` 未被代码使用）、`created_at`、`reviewer_user_id BIGINT NULL`（V17）、`reviewed_at DATETIME NULL`（V17）、`review_note VARCHAR(500) NULL`（V17）；`uk_danmaku_report_user(danmaku_id,reporter_user_id)`、`idx_danmaku_report_status(status,created_at,id)`、`idx_danmaku_report_danmaku(danmaku_id,status)`、`idx_danmaku_report_reason(reason)`（V17）。**无 is_deleted**（举报不可删）；同一条弹幕可保留多条举报，审核只更新当前记录，不物理删除历史举报（F-18 已提供审核闭环）。

### 2.10 video_watch_history（V13）

`id`、`user_id`、`video_id`、`progress_seconds INT DEFAULT 0`、`duration_seconds INT DEFAULT 0`、`last_watched_at DATETIME`、`created_at`（首次）、`updated_at`、`is_deleted`；`uk_watch_history_user_video(user_id,video_id)`、`idx_watch_history_user_last(user_id,is_deleted,last_watched_at DESC,id DESC)`。

### 2.11 user_follow（V14）

`id`、`follower_id`（发起者）、`following_id`（被关注者）、`created_at`（再次关注刷新）、`updated_at`、`is_deleted`（0 关注中/1 取消）；`uk_user_follow_pair(follower_id,following_id)`、`idx_user_follow_following(follower_id,is_deleted,created_at DESC,id DESC)`（我关注的人）、`idx_user_follow_followers(following_id,is_deleted,created_at DESC,id DESC)`（关注我的人）、**`CHECK chk_user_follow_not_self (follower_id <> following_id)`**。

> 索引命名提示：`idx_user_follow_following` 建在 **follower_id** 上（服务"我的关注列表"），`idx_user_follow_followers` 建在 **following_id** 上（服务"粉丝列表"）——名称指列表语义而非列名，阅读时勿混淆。

### 2.12 user_notification（V16）

| 字段 | 类型 | 约束/默认 | 含义 |
|---|---|---|---|
| id | BIGINT | PK AUTO_INCREMENT | 通知 ID |
| recipient_id | BIGINT | NOT NULL | 接收者用户 ID（仅由其本人查询/已读） |
| sender_id | BIGINT | NOT NULL | 触发通知的用户 ID |
| type | VARCHAR(30) | NOT NULL | `VIDEO_LIKE` / `VIDEO_COMMENT` / `COMMENT_REPLY` / `USER_FOLLOW` |
| target_type | VARCHAR(20) | NOT NULL | `VIDEO` / `COMMENT` / `USER` |
| target_id | BIGINT | NOT NULL | 关联对象 ID |
| video_id | BIGINT | NULL | 评论回复定位视频 |
| content | VARCHAR(500) | NULL | 评论/回复摘要；点赞、关注为空 |
| is_read | TINYINT | NOT NULL DEFAULT 0 | 0 未读 / 1 已读 |
| created_at | DATETIME | NOT NULL DEFAULT CURRENT_TIMESTAMP | 创建时间 |
| updated_at | DATETIME | NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP | 更新时间 |
| is_deleted | TINYINT | NOT NULL DEFAULT 0 | 逻辑删除 |

索引：`idx_notification_recipient_list(recipient_id,is_deleted,created_at DESC,id DESC)`（列表分页）、`idx_notification_recipient_unread(recipient_id,is_deleted,is_read)`（未读统计）。

无外键；发送者已注销时列表 `LEFT JOIN app_user` 取不到昵称，前端展示"已注销用户"。当前没有通知删除 API，`is_deleted` 仅为后续扩展预留。

## 3. Flyway 迁移历史

| 版本 | 文件 | 内容 | 阶段 |
|---|---|---|---|
| V1 | create_video_table | video 表 + idx_video_list | 一 |
| V2 | insert_video_data | 12 条种子视频 | 一 |
| V3 | migrate_media_to_minio | 种子媒体 URL 改写为 MinIO 键 | 一 |
| V4 | create_user_table | app_user（username_normalized 唯一、avatar_url 预留） | 二 |
| V5 | create_video_comment_table | 评论表 | 三 |
| V6 | add_user_profile_fields | nickname_normalized 唯一 + version + 重名兜底 | 二 |
| V7 | create_video_like_table | 点赞表 | 三 |
| V8 | create_video_favorite_table | 收藏表 | 三 |
| V9 | create_video_category_and_video_category_id | 分类表 + video.category_id + 排序索引 + 种子回填 | 五 |
| V10 | create_video_upload_task_table | 上传任务表 | 五 |
| V11 | add_video_processing_fields | 处理状态/元信息/source_object_key + 历史回填 COMPLETED | 六 |
| V12 | create_video_danmaku_tables | 弹幕 + 举报表 | 七 |
| V13 | create_video_watch_history_table | 观看历史表 | 八 |
| V14 | add_video_owner_and_user_follow | video.user_id + 任务表回填 + bio + user_follow | 九 |
| V15 | add_video_management_index | `idx_video_user_manage(user_id,is_deleted,created_at DESC,id DESC)`（我的投稿列表） | 九（F-16） |
| V16 | create_user_notification_and_comment_reply | `user_notification` 表 + `video_comment.parent_comment_id` | 十（F-17） |
| V17 | add_danmaku_report_moderation | `app_user.role` + 举报 `reviewer_user_id/reviewed_at/review_note` + status 注释改 `APPROVED` + `idx_danmaku_report_reason` | 七（F-18） |

**约束：已应用迁移不可修改**（AGENTS.md）；结构变更只能新增版本，V1–V17 已定稿，下一可用版本为 **V18**。V6/V9/V11/V14 含数据回填，重放依赖当时数据状态；V15/V16/V17 只做结构/索引变更，无数据回填。

## 4. 数据一致性约束（无外键下的业务保证）

| 关系 | 保证手段 | 残留风险 |
|---|---|---|
| 互动→video | 写前校验视频存在（40401） | 视频删除后互动行残留（查询 JOIN 过滤） |
| 互动→app_user | JWT 过滤器查用户 | 注销用户历史互动保留 |
| video.user_id→app_user | completeUpload 写当前用户；V14 回填 | 种子 NULL；无 FK |
| video.category_id→video_category | completeUpload 校验分类 | 分类删除无级联 |
| user_follow 自关注 | 服务层 + DB CHECK 双重 | — |
| video_comment 回复关系 | 创建时校验父评论存在且同视频（40001） | 父评论删除后回复仍保留；列表按 `parentId` 批量取父评论，取不到时展示兜底昵称 |
| 通知→app_user/video | 触发方写 recipientId/senderId/targetId；查询 LEFT JOIN 过滤已注销发送者 | 接收者/发送者注销、视频删除后通知保留且不级联删除 |
| 举报审核 | 选择 `status='PENDING'` 后执行带状态条件的原子 UPDATE；同事务内逻辑删除弹幕 | 审核历史不改写；弹幕已删除时删除操作幂等；同一弹幕多条举报各自独立审核 |
| app_user.role | 注册固定写 USER；运维手动执行 `db/admin/grant-admin.sql`；每次请求从库读取授权 | 无角色变更审计与后台；角色以外无其他权限模型 |
| 关系唯一性 | 各 uk_* 唯一键 | — |
| 昵称/登录名唯一 | normalized 唯一索引 | NFKC 扩长可能超 VARCHAR(20)（潜在） |
| 计数一致 | play_count 原子自增；like/favorite/follow 实时 COUNT | 两种策略并存（历史演进） |

## 5. 未来扩展兼容性注意

1. **加列不改列**：VARCHAR 长度/类型变更需评估历史数据与唯一索引（尤其 nickname_normalized）。
2. 关系表加属性（关注分组/粉丝等级）：优先新增列或附属表，避免破坏 uk_* 与 upsert 范式。
3. 计数字段冗余化：需迁移回填 + 事务同步 + 并发测试，影响所有状态 GET。
4. 多码率/视频版本：video 单 video_url 结构需子表扩展，播放器/处理/搜索/投稿全链路回归。
5. 深分页：列表索引已含 (created_at DESC,id DESC)，可平滑改键集分页。
6. 分区/分表：当前无需要（F-13 PRD 明确）；弹幕/历史是未来最大增长表，`user_notification` 随互动量线性增长，若引入推送需同步评估清理策略。
7. 时区：DATETIME 无时区，跨时区部署需统一约定（当前 Asia/Shanghai 本地开发）。
8. 角色扩展：`app_user.role` 为单值字符串，扩展为多角色/权限表需新增关联表，不能直接改列语义；`/api/admin/**` 的 matcher 需同步调整。
9. 举报状态扩展：V17 只改注释与审核字段，未做数据迁移；若历史数据存在 `ACCEPTED`，需单独迁移（当前代码只写入 `PENDING/APPROVED/REJECTED`，未发现 `ACCEPTED` 写入点）。