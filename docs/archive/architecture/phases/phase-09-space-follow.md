# 阶段九：UP 主个人主页与关注系统（F-15）

> 信息源标注：【原始设计】= Git 历史可证；【实际实现】= 当前代码；【事后分析】= 推断。
> **F-15 原始设计资料缺失，根据当前代码反向还原。F-15 已完成**（`2f858e8` + 合并 `f86e7fe`），本文档按已实现功能记录；遗留事项单列。
> 本阶段是当前最新完成的功能，与 F-03/F-06/F-10/F-14 关联最密，按任务要求做重点还原。

## 1. 阶段基本信息

| 项目 | 内容 |
|---|---|
| 阶段编号 | 阶段九 |
| 阶段名称 | UP 主个人主页与关注系统（含上传清理调度完善） |
| 涉及功能 | F-15（个人主页、投稿列表、关注/取消关注、关注/粉丝列表、上传任务过期自动清理） |
| 开发时间 | 2026-11-29 05:07（`2f858e8`，59 文件 +3037；同日合并 `f86e7fe`） |
| 当前状态 | **已实现** |
| 关联 Git Commit | `2f858e8`（feat: 实现 UP 主个人主页与关注系统）；`f86e7fe`（merge） |
| 关联数据库迁移 | `V14__add_video_owner_and_user_follow.sql` |
| 关联技术文档 | [implemented-features.md](../../../implemented-features.md) §21；[roadmap.md](../../roadmap.md)（F-15 节点，283/177 测试记录） |

## 2. 阶段目标与业务背景

- 把"用户"从认证主体升级为**内容主体**：UP 主有主页、有投稿、有粉丝/关注关系。
- 补齐视频归属：F-10 上传只写 `up_name` 展示名，F-15 建立 `video.user_id` 真实归属。
- 工程完善：F-10 遗留的 `cleanupExpiredTasks` 服务方法在本阶段接入 `@Scheduled` 自动调度。
- 依赖：F-03（app_user/鉴权）、F-06（昵称/头像展示）、F-10（上传任务表/发布流程）、F-11（COMPLETED 过滤）。
- 与 F-14 关系：历史是"我看过什么"，关注是"我关注谁"，二者共同构成用户行为画像基础。

## 3. 原始设计方案【原始设计资料缺失，根据当前代码反向还原】

无 PRD。还原的设计意图（推断）：

- 归属关系用可空 `video.user_id`：种子数据无真实作者，保持 NULL；可确认的历史上传视频按 `video_upload_task.video_id` 回填。
- 关注关系复用点赞/收藏的 upsert+软删除幂等范式（`uk_user_follow_pair` + `upsertFollow`/`softDeleteFollow`）。
- 计数实时 COUNT（JOIN app_user 排除注销用户），不做冗余计数字段。
- 主页公开可读（匿名可看），关注状态按查看者可选认证计算。
- 【事后分析】选择单向关注（非互关好友模型），与 B 站产品形态一致。

## 4. 实际技术实现【实际实现】

### 4.1 后端

| 组件 | 职责 |
|---|---|
| `UserSpaceController`（`/api/users`） | `GET /{userId}/space`（公开，可选 Bearer 计算 followed/self）、`GET /{userId}/videos`（公开分页） |
| `UserSpaceServiceImpl` | `getSpaceProfile(userId, viewerId)`：`requireUser`（404）→ self/followed 判定 → `SpaceProfileVO{id,nickname,avatarUrl,bio,createdAt,videoCount,followingCount,followerCount,followed,self}`；`pageUserVideos`：`videoMapper.selectPublishedByUserId`（user_id + is_deleted=0 + COMPLETED，created_at DESC,id DESC） |
| `UserFollowController` | `POST /{userId}/follow`、`DELETE /{userId}/follow`（登录）；`GET /me/following`、`GET /me/followers`（登录分页） |
| `UserFollowServiceImpl` | `follow`/`unfollow`（`@Transactional`，自关注拒绝"不能关注自己"，目标不存在 404）；`isFollowing`、`countFollowing`/`countFollowers`、`pageFollowing`/`pageFollowers` |
| `UserFollowMapper.xml` | `upsertFollow`（INSERT ON DUPLICATE KEY UPDATE is_deleted=0, created_at 刷新）、`softDeleteFollow`、`countActive`、`countFollowing`/`countFollowers`（JOIN app_user is_deleted=0）、`selectFollowing`/`selectFollowers`（→ `UserSummaryRow`） |
| `VideoMapper.xml` | `countPublishedByUserId`、`selectPublishedByUserId`（F-15 新增） |
| `VideoUploadTaskServiceImpl.completeUpload` | **F-15 追加 `video.setUserId(userId)`**（第 156 行）——发布即记录真实归属 |
| `UploadTaskCleanupScheduler`（`scheduler/`） | `@Scheduled(fixedDelay=cleanup-interval-ms:3600000, initialDelay=60000)` → `cleanupExpiredTasks()`（批量≤100 过期 PENDING → 删 MinIO 对象 → markExpired） |

### 4.2 前端

| 组件 | 职责 |
|---|---|
| `pages/SpacePage.tsx`（`/space/:userId`） | 主页：头像/昵称/bio/注册时间、投稿/关注/粉丝数、关注按钮（self 隐藏）、投稿分页；404/加载/空态/错误重试 |
| `pages/UserRelationsPage.tsx`（`/following`、`/followers`） | 我的关注/粉丝列表（登录），用户卡片进空间 |
| `lib/user-follow-state.ts` | 关注状态纯逻辑（乐观更新/回滚），有测试 |
| `components/user/UserFollowButton.tsx`、`UserAvatar.tsx` | 关注按钮与用户头像复用组件（主页/关系列表/详情页入口） |
| `VideoDetailPage.tsx` | UP 主名称/头像链接 → `/space/{userId}`（依赖 VideoDetailVO.userId，F-15 追加） |
| `components/video/CommentSection.tsx` | 评论作者头像/昵称 → `/space/{userId}` |
| `RootLayout` 导航 | 关注/粉丝/历史/收藏/投稿/资料菜单入口 |

### 4.3 数据库（V14）

- `app_user.bio VARCHAR(200) NULL`（**仅展示，无编辑 API**）。
- `video.user_id BIGINT NULL`；回填：`UPDATE video v JOIN video_upload_task t ON t.video_id=v.id AND t.status='COMPLETED' SET v.user_id=t.user_id WHERE v.user_id IS NULL`；索引 `idx_video_user_published(user_id,is_deleted,processing_status,created_at DESC,id DESC)`。
- `user_follow`：`follower_id`/`following_id`、`created_at`（再次关注刷新）、`updated_at`、`is_deleted`；`uk_user_follow_pair(follower_id,following_id)`；`idx_user_follow_following(follower_id,is_deleted,created_at DESC,id DESC)`（查"我关注的人"）；`idx_user_follow_followers(following_id,is_deleted,created_at DESC,id DESC)`（查"关注我的人"）；**`CHECK chk_user_follow_not_self (follower_id <> following_id)`**（MySQL 8.4 强制执行）。

## 5. 核心业务流程

### 5.1 个人主页数据获取

```mermaid
sequenceDiagram
    participant FE as SpacePage
    participant BE as UserSpaceController/ServiceImpl
    participant DB as app_user/video/user_follow
    FE->>BE: GET /users/{id}/space (可选 Bearer)
    BE->>DB: requireUser(app_user)
    BE->>DB: countPublishedByUserId(COMPLETED)
    BE->>BE: countFollowing/countFollowers(JOIN app_user)
    BE->>BE: viewerId? self/followed 判定
    BE-->>FE: SpaceProfileVO
    FE->>BE: GET /users/{id}/videos?page&size
    BE->>DB: selectPublishedByUserId(时间倒序)
    BE-->>FE: PageResult<VideoListItemVO>
```

### 5.2 关注/取消关注（幂等+并发）

```mermaid
flowchart TD
    A[POST /users/{id}/follow Bearer] --> B{目标存在?}
    B -->|否| E404[40401]
    B --> C{follower==following?}
    C -->|是| E400[40001 不能关注自己]
    C -->|否| D["upsertFollow: INSERT ... ON DUPLICATE KEY UPDATE is_deleted=0<br/>唯一键+CHECK 兜底并发"]
    D --> F[返回成功]
    A2[DELETE /users/{id}/follow] --> D2[softDeleteFollow is_deleted=1]
```

并发处理：唯一键 `uk_user_follow_pair` 保证重复关注不产生第二行；`upsertFollow` 原子复活；自关注由服务层 + DB CHECK 双重拦截。事务边界：单表单行 `@Transactional`。

## 6. 关键设计决策与技术选型

| 决策 | 依据 | 性质 |
|---|---|---|
| 可空 user_id + 任务表回填 | V14 SQL | 无 PRD，【事后分析】兼容种子数据 |
| 发布即写归属 | completeUpload setUserId | 【实际实现】F-15 对 F-10 的增量 |
| upsert+软删除关注 | UserFollowMapper.xml | 复用阶段三范式 |
| 实时 COUNT（JOIN 排除注销） | countFollowing/countFollowers | 【事后分析】MVP 取舍 |
| 单向关注模型 | 表结构 | 【事后分析】产品形态 |
| 主页公开+可选认证 | SecurityConfig GET matcher | 【实际实现】 |
| DB CHECK 防自关注 | V14 | 【实际实现】数据库层兜底 |
| 清理调度 fixedDelay 1h | UploadTaskCleanupScheduler | 【实际实现】补齐 F-10 |

## 7. 原始设计与实际实现的差异

| 对比项目 | 原始设计 | 实际实现 | 差异原因 |
|---|---|---|---|
| 全部细节 | 无原始资料 | 以代码为准 | 原始设计资料缺失 |
| bio 编辑 | 直觉上 F-06 资料管理含简介 | bio 由 V14 追加，仅展示无编辑入口 | 功能拆分：字段先行，编辑后置（implemented-features §21 明确遗留） |
| 关注数一致性 | — | 实时 COUNT，无冗余字段 | 与点赞/收藏一致策略 |
| roadmap 状态 | roadmap 写 F-15"待合并" | Git 已合并（f86e7fe） | roadmap 滞后于 Git（已确认） |

## 8. 当前架构限制与技术债务

**已确认：**

1. bio 无编辑入口（字段存在，产品闭环缺失）。
2. 计数实时 COUNT：大 V 粉丝数查询每次扫描索引并 JOIN app_user；主页每次访问触发 3 次计数（投稿/关注/粉丝）。
3. 关注/粉丝列表深分页：OFFSET 分页，深页性能退化。
4. 无互关标记、无关注分组、无拉黑/隐私：关系模型只有单向边。
5. 清理调度单实例：`@Scheduled` 无分布式锁，多实例会重复执行（删对象幂等、markExpired 条件更新，实际危害低但浪费）。
6. 种子视频 user_id=NULL：无主页入口（设计如此）。
7. 投稿管理缺失：无视频编辑/删除/下架 API，归属关系已具备但管理功能未建。

**潜在风险（未验证）：**

- 粉丝列表 `selectFollowers` 以 following_id 走索引，超级大 V（百万粉丝）分页 COUNT 代价高。
- 注销用户（is_deleted=1）的历史关注边保留，计数 JOIN 排除但列表查询需确认一致性。

## 9. 后续升级与改造指南

**先读文件：**

1. `service/impl/UserSpaceServiceImpl.java`、`UserFollowServiceImpl.java` + `resources/mapper/UserFollowMapper.xml`、`VideoMapper.xml`（投稿查询）。
2. `controller/UserSpaceController.java`、`UserFollowController.java` + `config/SecurityConfig.java`（公开 matcher）。
3. `service/impl/VideoUploadTaskServiceImpl.completeUpload`（归属写入点）。
4. `scheduler/UploadTaskCleanupScheduler.java` + `VideoUploadTaskMapper.xml`。
5. 前端 `pages/SpacePage.tsx`、`UserRelationsPage.tsx`、`lib/user-follow-state.ts`、`VideoDetailPage.tsx`/`CommentSection.tsx` 入口链接。

### 9.1 任务要求的五个未来问题（架构分析，不改代码）

**Q1：UP 主主页装修如何扩展？**
当前 `SpaceProfileVO` 是固定字段聚合。扩展方向：新增 `user_space_config` 表（user_id 唯一，存布局/主题/置顶投稿 JSON），`getSpaceProfile` 聚合返回；前端 SpacePage 按配置渲染。无需改 user_follow/video 结构。注意 bio 编辑入口应先补齐（PATCH /users/me/profile 扩展）。

**Q2：粉丝等级/关注分组/关注动态的限制？**
- 当前 `user_follow` 只有边（follower/following/时间/软删），**无属性列**。粉丝等级需加列或独立 `user_follow_meta` 表；关注分组需 `follow_group` 表 + `user_follow.group_id`（新迁移）。
- 关注动态（feed）：可基于 `user_follow` JOIN `video`（following_id=user_id，时间倒序）拉模式；大 V 扇出需推模式/缓存，当前无 Redis/MQ，需新 ADR。
- 索引 `idx_user_follow_following(follower_id,...)` 支持"我关注的人"，feed 拉模式需 following_id 侧索引（已有 followers 索引可复用）。

**Q3：投稿管理/视频编辑/删除，归属关系是否足够？**
`video.user_id` 已足够做权限判定（本人校验，参考 deleteComment 模式）。缺的是 API 与前端：`PATCH /api/videos/{id}`（标题/简介/分类）、`DELETE /api/videos/{id}`（软删）。需同步考虑：搜索/投稿列表/收藏/历史/弹幕对不可见视频的处理（现有 SQL 多含 is_deleted/COMPLETED 过滤，但收藏/历史 JOIN 需逐一回归）；MinIO 对象是否清理需策略。

**Q4：通知系统能否复用关注关系与用户体系？**
能。`user_follow` 提供接收者集合（following_id 的粉丝 = follower_id 列表）；`app_user` 提供主体。缺：通知表、角色（管理员通知）、投递通道（站内/推送）。关注事件本身可在 follow/unfollow 事务后发通知（当前无事件机制，需引入应用事件或 MQ）。

**Q5：大量用户关注/粉丝列表的性能？**
- 计数：实时 COUNT 在百万级粉丝下昂贵 → 冗余计数字段（事务内增减）或缓存。
- 列表：OFFSET 深分页 → 游标分页（created_at,id 键集），现有索引 `(following_id,is_deleted,created_at DESC,id DESC)` 已支持键集分页。
- 主页聚合：3 次 COUNT + 1 次用户查询 → 可合并/缓存。
- 当前索引方向正确，瓶颈在计数与深分页，不在索引缺失。

### 9.2 通用改造清单

- 是否需要新迁移：改 user_follow/video/app_user 结构 → V15+；仅改查询/业务不需要。
- 是否重新生成后端：新表/新列 → CodeGenerator（CODE_INCLUDE_TABLES）。
- 是否重新生成 Orval：VO/端点变化 → 必须。
- 前端缓存：关注状态用 `user-follow-state.ts` 乐观更新，改关系接口需同步缓存失效策略。
- 历史数据兼容：user_id=NULL 种子不可强填；bio=NULL 展示需兜底。
- 不允许直接修改：V1–V14 迁移、generated API。
- 升级前重点验证：主页匿名/登录/self 三态、关注幂等与自关注拦截、关注/粉丝列表方向、投稿列表 COMPLETED 过滤、详情页/评论区入口链接、上传过期清理。

## 10. 关联关系

- 前置：阶段二（F-03 鉴权/app_user）、阶段二（F-06 昵称/头像）、阶段五（F-10 上传任务/发布）、阶段六（F-11 COMPLETED）。
- 与 F-14：同为用户行为数据，未来 feed/推荐共同输入。
- 直接耦合：`VideoDetailVO.userId`（详情页入口）、`CommentVO.userId`（评论入口）、`completeUpload`（归属写入）、`VideoMapper.xml`（投稿查询与搜索共文件）。
- 修改必须同步考虑：动 video 可见性语义需回归搜索/收藏/历史/投稿/弹幕五处。

## 11. 验证与测试情况

| 测试 | 覆盖 |
|---|---|
| `UserSpaceServiceImplTest`、`UserSpaceControllerTest` | 主页聚合/self/followed/404/投稿分页 |
| `UserFollowServiceImplTest`、`UserFollowControllerTest` | 关注幂等/自关注/取消/列表方向/401/404 |
| `UploadTaskCleanupSchedulerTest` | 调度调用清理 |
| `VideoUploadTaskServiceImplTest`（归属） | completeUpload 写 user_id |
| 前端 `user-follow-state.test.ts` | 关注乐观状态纯逻辑 |

- 当前全量基线（roadmap F-15 记录，本次未重新执行）：后端 283 / 前端 177 通过。
- 未覆盖：大粉丝量性能、多实例调度竞态、注销用户关系一致性。
- 人工验收（遗留）：主页三态 UI、关注/粉丝列表、详情页/评论区跳转、bio 展示兜底；**bio 编辑、投稿管理为已知未实现项，不影响 F-15 已完成状态**。