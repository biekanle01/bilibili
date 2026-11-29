# 数据库设计文档

> 依据：`backend/src/main/resources/db/migration/` V1–V14 全部迁移文件（逐字段核对）+ Entity/Mapper。
> 原则：**以迁移文件为最终结构依据**，Entity 仅作映射参考；本文档不修改任何迁移。
> 当前已应用至 **V14**，下一可用版本 **V15**（AGENTS.md 中"currently V12"为滞后描述，以本文为准）。

## 1. 总览

### 1.1 业务表清单（11 张）

| 表 | 用途 | 引入迁移 | 所属阶段 |
|---|---|---|---|
| `video` | 视频元数据与处理状态 | V1（V3/V9/V11/V14 扩展） | [阶段一](./phases/phase-01-foundation-video-media.md)/五/六/九 |
| `app_user` | 用户账号与资料 | V4（V6/V14 扩展） | [阶段二](./phases/phase-02-account-profile.md)/九 |
| `video_comment` | 视频评论 | V5 | [阶段三](./phases/phase-03-interaction.md) |
| `video_like` | 视频点赞关系 | V7 | 阶段三 |
| `video_favorite` | 视频收藏关系 | V8 | 阶段三 |
| `video_category` | 视频分类字典 | V9 | [阶段五](./phases/phase-05-discovery-upload.md) |
| `video_upload_task` | 预签名上传任务 | V10 | 阶段五 |
| `video_danmaku` | 弹幕 | V12 | [阶段七](./phases/phase-07-danmaku.md) |
| `video_danmaku_report` | 弹幕举报 | V12 | 阶段七 |
| `video_watch_history` | 观看历史/进度 | V13 | [阶段八](./phases/phase-08-watch-history.md) |
| `user_follow` | 用户关注关系 | V14 | [阶段九](./phases/phase-09-space-follow.md) |

另有 Flyway 自管表 `flyway_schema_history`（非业务表）。

### 1.2 全局设计约定

- 引擎 InnoDB，字符集 `utf8mb4` / `utf8mb4_unicode_ci`（`app_user.username_normalized` 例外用 `utf8mb4_bin`）。
- 主键统一 `BIGINT AUTO_INCREMENT`；API 层 ID 序列化为字符串。
- **全库无外键**：表间关系由业务层校验（一致性约束见 §4）。
- 逻辑删除统一 `is_deleted TINYINT`（0 正常/1 删除），MyBatis-Plus 全局配置自动过滤（`logic-delete-field: isDeleted`）；手写 XML 显式带 `is_deleted=0`。
- 时间统一 `DATETIME`（无时区列），`created_at DEFAULT CURRENT_TIMESTAMP`，多数表 `updated_at ON UPDATE CURRENT_TIMESTAMP`。
- 关系表幂等范式：唯一键 + `INSERT ... ON DUPLICATE KEY UPDATE is_deleted=0`（复活）+ 软删取消。用于 like/favorite/follow/watch_history。
- 索引命名：`uk_*` 唯一、`idx_*` 普通；列表索引普遍含 `is_deleted` 与 `created_at DESC, id DESC` 稳定排序。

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
    video ||--o{ video_comment : "video_id"
    video ||--o{ video_like : "video_id"
    video ||--o{ video_favorite : "video_id"
    video ||--o{ video_danmaku : "video_id"
    video ||--o{ video_watch_history : "video_id"
    video_category ||--o{ video : "category_id(可空)"
    video_upload_task |o--o| video : "video_id 发布结果"
    video_danmaku ||--o{ video_danmaku_report : "danmaku_id"
```

（逻辑关系，非物理外键。）

## 2. 表结构详解

### 2.1 video（V1 + V3 + V9 + V11 + V14）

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

索引：`idx_video_list(is_deleted,created_at DESC,id DESC)`（V1）、`idx_video_category_list(category_id,is_deleted,created_at DESC,id DESC)`、`idx_video_play_sort(is_deleted,play_count DESC,id DESC)`（V9）、`idx_video_processing(processing_status,processing_attempts,id)`（V11）、`idx_video_user_published(user_id,is_deleted,processing_status,created_at DESC,id DESC)`（V14）。

生命周期：种子（V2）或上传发布（completeUpload）创建 → 处理状态机流转 → COMPLETED 后可搜索/播放/计播放量/进投稿列表 → 逻辑删除（当前无删除 API）。

### 2.2 app_user（V4 + V6 + V14）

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
| version | INT | NOT NULL DEFAULT 0 | 资料乐观锁 | V6 |
| created_at / updated_at | DATETIME | NOT NULL | 时间 | V4 |
| is_deleted | TINYINT | NOT NULL DEFAULT 0 | 逻辑删除（注销） | V4 |

### 2.3 video_comment（V5）

`id`、`video_id`、`user_id`、`content VARCHAR(500)`、`created_at`、`is_deleted`；索引 `idx_comment_video_list(video_id,is_deleted,created_at DESC,id DESC)`。无唯一键（允许重复评论）。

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

### 2.9 video_danmaku_report（V12）

`id`、`danmaku_id`、`reporter_user_id`、`reason VARCHAR(100)`、`description VARCHAR(500) NULL`、`status VARCHAR(20) DEFAULT 'PENDING'`（PENDING/ACCEPTED/REJECTED）、`created_at`；`uk_danmaku_report_user(danmaku_id,reporter_user_id)`、`idx_danmaku_report_status(status,created_at,id)`、`idx_danmaku_report_danmaku(danmaku_id,status)`。**无 is_deleted**（举报不可删）；处理闭环未实现（P1）。

### 2.10 video_watch_history（V13）

`id`、`user_id`、`video_id`、`progress_seconds INT DEFAULT 0`、`duration_seconds INT DEFAULT 0`、`last_watched_at DATETIME`、`created_at`（首次）、`updated_at`、`is_deleted`；`uk_watch_history_user_video(user_id,video_id)`、`idx_watch_history_user_last(user_id,is_deleted,last_watched_at DESC,id DESC)`。

### 2.11 user_follow（V14）

`id`、`follower_id`（发起者）、`following_id`（被关注者）、`created_at`（再次关注刷新）、`updated_at`、`is_deleted`（0 关注中/1 取消）；`uk_user_follow_pair(follower_id,following_id)`、`idx_user_follow_following(follower_id,is_deleted,created_at DESC,id DESC)`（我关注的人）、`idx_user_follow_followers(following_id,is_deleted,created_at DESC,id DESC)`（关注我的人）、**`CHECK chk_user_follow_not_self (follower_id <> following_id)`**。

> 索引命名提示：`idx_user_follow_following` 建在 **follower_id** 上（服务"我的关注列表"），`idx_user_follow_followers` 建在 **following_id** 上（服务"粉丝列表"）——名称指列表语义而非列名，阅读时勿混淆。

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

**约束：已应用迁移不可修改**（AGENTS.md）；结构变更只能新增 V15+。V6/V9/V11/V14 含数据回填，重放依赖当时数据状态。

## 4. 数据一致性约束（无外键下的业务保证）

| 关系 | 保证手段 | 残留风险 |
|---|---|---|
| 互动→video | 写前校验视频存在（40401） | 视频删除后互动行残留（查询 JOIN 过滤） |
| 互动→app_user | JWT 过滤器查用户 | 注销用户历史互动保留 |
| video.user_id→app_user | completeUpload 写当前用户；V14 回填 | 种子 NULL；无 FK |
| video.category_id→video_category | completeUpload 校验分类 | 分类删除无级联 |
| user_follow 自关注 | 服务层 + DB CHECK 双重 | — |
| 关系唯一性 | 各 uk_* 唯一键 | — |
| 昵称/登录名唯一 | normalized 唯一索引 | NFKC 扩长可能超 VARCHAR(20)（潜在） |
| 计数一致 | play_count 原子自增；like/favorite/follow 实时 COUNT | 两种策略并存（历史演进） |

## 5. 未来扩展兼容性注意

1. **加列不改列**：VARCHAR 长度/类型变更需评估历史数据与唯一索引（尤其 nickname_normalized）。
2. 关系表加属性（关注分组/粉丝等级）：优先新增列或附属表，避免破坏 uk_* 与 upsert 范式。
3. 计数字段冗余化：需迁移回填 + 事务同步 + 并发测试，影响所有状态 GET。
4. 多码率/视频版本：video 单 video_url 结构需子表扩展，播放器/处理/搜索/投稿全链路回归。
5. 深分页：列表索引已含 (created_at DESC,id DESC)，可平滑改键集分页。
6. 分区/分表：当前无需要（F-13 PRD 明确）；弹幕/历史是未来最大增长表。
7. 时区：DATETIME 无时区，跨时区部署需统一约定（当前 Asia/Shanghai 本地开发）。