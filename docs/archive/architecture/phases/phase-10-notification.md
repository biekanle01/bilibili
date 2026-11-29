# 阶段十：站内通知（F-17）

> 信息源标注：【原始设计】= `docs/prd/F-17-notification.md` 可证；【实际实现】= 当前 `master` 代码；【事后分析】= 推断。
> 本文记录 F-17 的阶段设计、实际实现与差异；共享的数据库/API 细节以 [数据库设计 §2.12](../database-design.md) 与 [API 目录 §14](../api-catalog.md) 为准。

## 1. 阶段基本信息

| 项目 | 内容 |
|---|---|
| 阶段编号 | 阶段十 |
| 阶段名称 | 站内通知与评论回复 |
| 涉及功能 | F-17（通知、未读、已读、评论回复） |
| 分支/提交 | `feature/F-17-notification`，`286ba01`；合并 `2e696ef` |
| 当前状态 | 已实现（MVP），已合并 `master` |
| 关联数据库迁移 | `V16__create_user_notification_and_comment_reply.sql` |
| 依赖 | F-03 登录态、F-04 评论、F-07 点赞、F-15 关注与 `video.user_id` |
| 关联文档 | [F-17 PRD](../../prd/F-17-notification.md)、[implemented-features.md](../../../implemented-features.md) §23、[API 目录 §14](../api-catalog.md) |

## 2. 功能目标与范围

【原始设计】第一期只做四类站内通知，不做实时推送：

- `VIDEO_LIKE`：视频被点赞。
- `VIDEO_COMMENT`：视频收到顶层评论。
- `COMMENT_REPLY`：评论被回复。
- `USER_FOLLOW`：被关注。

同时补齐评论回复的最小能力（`parentId` + 父评论展示），因为回复通知需要回复关系。范围外：WebSocket/SSE、通知删除、分类筛选、免打扰、@ 提及、评论点赞、楼中楼分页。

## 3. 迁移与表结构

`V16__create_user_notification_and_comment_reply.sql`：

- 新建 `user_notification`（接收者、触发者、类型、关联对象类型/ID、视频 ID、内容摘要、已读、时间、逻辑删除）。
- `video_comment` 增加 `parent_comment_id BIGINT NULL AFTER user_id`（顶层为空，回复指向被回复评论）。

索引：

- `idx_notification_recipient_list (recipient_id, is_deleted, created_at DESC, id DESC)`
- `idx_notification_recipient_unread (recipient_id, is_deleted, is_read)`

`parent_comment_id` 未建索引：列表按原索引分页，父评论只按主键批量读取。全库无外键，接收者/触发者/业务对象一致性由业务层保证（详见 [数据库设计 §2.12](../database-design.md)）。

集成顺序：F-16 `V15` → F-17 `V16` → F-18 `V17`。

## 4. 实际实现（后端）【实际实现】

### 4.1 触发规则

| 场景 | 接收者 | 条件 | target_type / target_id |
|---|---|---|---|
| 点赞视频 | 视频作者 | 仅首次有效点赞（点赞前 `countActive = 0`）；作者为空或点自己视频不通知 | `VIDEO` / `videoId` |
| 顶层评论 | 视频作者 | 评论自己的视频不通知 | `VIDEO` / `videoId` |
| 回复评论 | 被回复评论作者 | 回复自己的评论不通知；父评论不存在或跨视频返回 `40001` | `COMMENT` / 新回复评论 ID，另存 `video_id` |
| 关注用户 | 被关注用户 | 仅首次有效关注；重复关注不通知；自关注由 F-15 规则拦截 | `USER` / 关注者用户 ID |

- 取消点赞/取消关注不撤回历史通知；再次点赞或关注按新的有效互动重新创建。
- `NotificationServiceImpl.createNotification` 在 `recipientId == senderId` 时直接返回，作为业务层之外的兜底。

### 4.2 API

| 方法 | 路径 | 鉴权 | 说明 |
|---|---|---|---|
| GET | `/api/notifications` | JWT | 分页默认 `size=20`，上限 50；按 `created_at DESC, id DESC` |
| GET | `/api/notifications/unread-count` | JWT | 返回 `UnreadCountVO{unreadCount}` |
| PUT | `/api/notifications/{notificationId}/read` | JWT | 先查存在与归属，再条件更新 |
| PUT | `/api/notifications/read-all` | JWT | 当前用户全部未读置已读 |

`POST /api/videos/{videoId}/comments` 请求体新增可选 `parentId`；`CommentVO` 新增 `parentId`、`parentNickname`。字段与错误码见 [API 目录 §14](../api-catalog.md)。

### 4.3 权限、事务与异常

- 所有用户维度只取 `Authentication.getName()`；列表、未读数、已读、全部已读均按 `recipient_id` 隔离。
- 单条已读：通知不存在 `40401`；接收者不匹配 `40301`；已读记录不重复更新。
- `NotificationPublisher.publishAfterCommit(event)`：事务同步激活时注册 `afterCommit` 回调；提交后调用 `createNotification`；无事务时立即执行；回滚不执行。
- 通知创建异常捕获并记录 `ERROR` 日志，不向点赞/评论/关注主流程传播。
- 通知列表不返回接收者 ID、逻辑删除等内部字段。

### 4.4 关键文件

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

## 5. 前端结构

| 文件 | 作用 |
|---|---|
| `src/components/layout/NotificationBell.tsx` | Header 通知入口；仅登录展示；未读 0 不显示，超过 99 显示 `99+`；`refetchInterval` 60 秒、`staleTime` 30 秒 |
| `src/pages/NotificationsPage.tsx` | `/notifications` 列表、分页（20/页）、未读高亮、单条已读、全部已读、空态/错误重试、移动端布局 |
| `src/lib/notification-state.ts` | 跳转链接、动作文案、徽标、已读状态、发送者兜底昵称纯函数 |
| `src/components/video/CommentSection.tsx` | 回复入口、`回复 @昵称` 展示、`?commentId=` 滚动定位与高亮 |
| `src/lib/auth-state.ts` | 将 `/notifications` 加入 401 清理白名单 |

Query/Mutation：

- 列表 Query Key 为 `GET /notifications`，`staleTime` 15 秒；未读数 Query Key 附带当前用户 ID，避免切换账号复用缓存。
- 单条已读与全部已读先乐观更新列表与徽标，失败失效缓存并展示错误。
- 跳转：`VIDEO` → `/video/{targetId}`；`COMMENT` → `/video/{videoId}?commentId={targetId}`；`USER` → `/space/{targetId}`。目标评论不在当前分页时提示可能已删除或位于其他分页，不做跨页跳转。

## 6. 与原设计的差异

| 对比项 | PRD 原始设计 | 实际实现 | 说明 |
|---|---|---|---|
| 通知已读时间 | 未定义 | 仅 `is_read` + `updated_at` | 未新增 `read_at` 字段 |
| 回复通知范围 | 只通知被回复评论作者 | 一致，且不再额外通知视频作者 | 避免重复通知 |
| 评论定位 | 定位并高亮 | 仅当前分页定位；跨页只提示 | PRD §6 未要求跨页跳转 |
| 通知创建时机 | 不影响主业务 | `afterCommit` + 异常吞掉只记日志 | 实现更严格 |
| 前端 401 清理 | 未提及 | `/notifications` 已加入白名单 | 分支内补充 |
| 测试数字 | 分支期记录 320/188 | `master` 本轮实测 358/202 | 全量用例随后续功能增长，PRD 数字保留为历史记录 |

【事后分析】选择"事务提交后创建"而非在同一事务插入，是为了避免点赞/评论/关注回滚后留下通知；代价是通知写入与主业务不在同一事务，极端情况下主业务成功但通知失败（已用日志兜底，不重试）。

## 7. 测试证据

本次文档同步在 `master` 实测（未修改代码）：

- 后端 `mvn test`：358 用例、0 失败、0 错误，BUILD SUCCESS。与 F-17 直接相关的测试类：
  - `NotificationServiceImplTest` 10 用例：字段落库、自我通知跳过、分页映射（VIDEO/COMMENT）、已注销发送者、未读数、404/403、已读跳过、全部已读。
  - `NotificationControllerTest` 6 用例：当前用户隔离、`size` 越界、未读数、单条已读、越权 403、全部已读。
  - `NotificationPublisherTest` 4 用例：无事务立即创建、提交后创建、回滚不创建、失败不传播。
  - `CommentServiceImplTest`（17）、`VideoLikeServiceImplTest`（10）、`UserFollowServiceImplTest`（12）覆盖触发与去重（含 F-17 新增用例）。
- 前端 `npm run test`：202 用例通过；其中 `notification-state.test.ts` 10 用例、`auth-state.test.ts` 含通知 401 清理用例。
- 前端 `npm run build` 通过（单 chunk 842 kB 仍有 `>500 kB` 提示）；`npm run lint` 0 error / 12 warning。

未执行：F-17 浏览器点击验收（铃铛轮询、分页、评论定位高亮）；真实数据库接口冒烟未在本轮复跑（PRD §7 记录过分支期独立库 `bilibili_f17_notification` 冒烟，未在 `master` 复核）。

## 8. 已知限制与后续事项

已确认限制：

1. 轮询实现，无 WebSocket/SSE，未读数最多延迟 60 秒；页面离开后不刷新。
2. 无通知删除、类型筛选、免打扰/消息偏好、通知设置页。
3. 评论回复平铺展示，无楼栋分页与多级嵌套；父评论删除后昵称回退"已注销用户"，`parentId` 仍展示。
4. 关联视频/评论/用户删除后不级联清理通知，仅前端提示或落入 404。
5. 通知随互动量线性增长，无归档/清理策略。
6. 通知创建失败只记日志，无重试或补偿。

后续候选：SSE/WebSocket 推送、通知删除与分类、免打扰、按类型订阅、未读一键清理、评论楼中楼分页。

## 9. 关联关系

- 前置：阶段二（JWT/当前用户）、阶段三（评论/点赞）、阶段九（关注与 `video.user_id`）。
- 直接耦合：`CommentServiceImpl`、`VideoLikeServiceImpl`、`UserFollowServiceImpl` 的事务边界；`CommentSection` 的评论渲染结构。
- 修改必须同步：改评论 VO 或评论分页结构需回归通知定位；改关注/点赞幂等逻辑需回归"仅首次通知"；改 `auth-state.ts` 白名单需回归通知 401。
