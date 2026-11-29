# 通知模块

## 1. 模块职责

通知模块负责站内消息：

- 四类通知：视频点赞、视频评论、评论回复、用户关注。
- 通知创建、分页查询、未读数统计、单条已读、全部已读。
- 前端通知铃铛未读数轮询与通知页。
- 通知与评论回复关系、视频/评论/用户跳转。

不包含：实时推送、通知删除、分类筛选、免打扰、私信。

## 2. 技术选型

| 技术 | 用途 |
|---|---|
| Spring 事务同步 | `TransactionSynchronization.afterCommit` 在业务提交后创建通知 |
| Spring 事件 | `NotificationCreateEvent` 解耦触发方与通知服务 |
| MyBatis-Plus + 手写 XML | 通知分页、未读统计、发送者信息 JOIN |
| TanStack Query | 通知列表、未读数轮询、已读乐观更新 |
| React 组件 | 铃铛、通知页、评论回复入口 |

## 3. 实现机制

### 3.1 通知类型

| 类型 | 触发条件 | 接收者 | 关联对象 |
|---|---|---|---|
| `VIDEO_LIKE` | 首次有效点赞，视频作者非空且非本人 | 视频作者 | `VIDEO` |
| `VIDEO_COMMENT` | 顶层评论，评论者非视频作者 | 视频作者 | `COMMENT` |
| `COMMENT_REPLY` | 回复评论，回复者非被回复评论作者 | 被回复评论作者 | `COMMENT` |
| `USER_FOLLOW` | 首次有效关注 | 被关注用户 | `USER` |

- 重复点赞/关注不重复通知；取消点赞/关注不撤回历史通知。
- 点赞、评论、关注在各自业务事务内发布事件。
- 评论回复不再额外通知视频作者。
- 接收者与触发者相同时直接跳过。

### 3.2 提交后创建

`NotificationPublisher.publishAfterCommit`：

- 存在事务同步时注册 `afterCommit` 回调，业务事务提交后调用 `NotificationService.createNotification`。
- 无事务时立即创建。
- 回滚不创建。
- 创建异常被捕获并记录 `ERROR` 日志，不传播到点赞/评论/关注主流程。

### 3.3 查询与已读

- 列表与未读数只按 JWT 当前用户 `recipient_id` 过滤。
- 列表按 `created_at DESC, id DESC` 分页，默认 `size=20`。
- `UserNotificationMapper.xml` 使用 `LEFT JOIN app_user` 获取发送者昵称与头像；发送者注销时前端兜底“已注销用户”。
- 单条已读仅接收者可操作；操作他人通知 403 / `40301`，不存在 404 / `40401`。
- 全部已读只更新当前用户的未读记录。
- 通知保留关联业务 ID 与 `video_id`，不存跳转 URL。

### 3.4 评论回复

- 复用 `video_comment.parent_comment_id`。
- 创建回复时校验父评论存在且属于同一视频，否则 400 / `40001`。
- 评论列表仍为平铺分页，父评论昵称按主键批量回填。
- 回复通知携带 `video_id` 与父评论 ID，便于前端定位。

### 3.5 前端

- Header `NotificationBell`：登录后显示；未读 0 不显示徽标，超过 99 显示 `99+`。
- 未读数每 60 秒轮询，`staleTime` 30 秒。
- 未读数 Query Key 附带当前用户 ID，切换账号不复用缓存。
- `/notifications`：分页、未读高亮、单条已读、全部已读、空态/加载/错误重试、移动端适配；未登录跳登录并回跳。
- 已读操作先乐观更新列表与徽标，失败失效缓存并提示。
- 跳转规则：
  - `VIDEO` → `/video/{targetId}`
  - `COMMENT` → `/video/{videoId}?commentId={targetId}`，滚动定位并高亮
  - `USER` → `/space/{targetId}`
- 通知接口的 401 已加入前端登录态清理白名单。

## 4. 前后端职责

| 职责 | 前端 | 后端 |
|---|---|---|
| 通知创建 | — | 事务提交后落库，失败不影响主流程 |
| 未读数 | 60 秒轮询、徽标展示 | 按接收者统计未读 |
| 通知列表 | 分页、未读高亮、跳转、定位 | 分页查询、发送者 JOIN |
| 已读 | 乐观更新、失败回滚 | 所有权校验、单条/全部更新 |
| 评论回复 | 回复入口、`parentId`、显示“回复 @昵称” | 父评论校验、回复通知 |

## 5. 数据流

```mermaid
flowchart LR
    A[点赞/评论/关注业务事务] --> B[NotificationPublisher.publishAfterCommit]
    B -->|afterCommit| C[NotificationServiceImpl.createNotification]
    C --> D[(user_notification)]
    E[NotificationBell 60s 轮询] --> F[GET /notifications/unread-count]
    G[NotificationsPage] --> H[GET /notifications]
    G --> I[PUT /notifications/{id}/read]
    G --> J[PUT /notifications/read-all]
```

## 6. 数据结构

主要表：`user_notification`，以及 `video_comment.parent_comment_id`。

`user_notification` 关键字段：

- `recipient_id`、`sender_id`
- `type`：`VIDEO_LIKE` / `VIDEO_COMMENT` / `COMMENT_REPLY` / `USER_FOLLOW`
- `target_type`：`VIDEO` / `COMMENT` / `USER`
- `target_id`、`video_id`
- `content`：评论/回复摘要；点赞、关注为空
- `is_read`、`created_at`、`updated_at`、`is_deleted`

索引：

- `(recipient_id, is_deleted, created_at DESC, id DESC)`
- `(recipient_id, is_deleted, is_read)`

完整定义见 [database.md](../database.md)。

## 7. API 接口

| 方法 | 路径 | 鉴权 | 说明 |
|---|---|---|---|
| GET | `/api/notifications` | JWT | 当前用户通知分页 |
| GET | `/api/notifications/unread-count` | JWT | 未读数 |
| PUT | `/api/notifications/{notificationId}/read` | JWT | 单条已读 |
| PUT | `/api/notifications/read-all` | JWT | 全部已读 |

完整参数与 VO 字段见 [api.md](../api.md) §3.11。

## 8. 代码入口

| 层 | 文件 |
|---|---|
| Controller | `backend/src/main/java/com/example/backend/controller/NotificationController.java` |
| Service | `service/NotificationService.java`、`service/impl/NotificationServiceImpl.java` |
| 事件 | `event/NotificationCreateEvent.java`、`event/NotificationPublisher.java` |
| 枚举 | `common/NotificationType.java`、`common/NotificationTargetType.java` |
| 数据 | `entity/UserNotification.java`、`mapper/UserNotificationMapper.java`、`resources/mapper/UserNotificationMapper.xml` |
| DTO/VO | `dto/NotificationPageQuery.java`、`dto/NotificationRow.java`、`vo/NotificationVO.java`、`vo/UnreadCountVO.java` |
| 触发点 | `service/impl/VideoLikeServiceImpl.java`、`CommentServiceImpl.java`、`UserFollowServiceImpl.java` |
| 前端组件 | `frontend/src/components/layout/NotificationBell.tsx`、`frontend/src/pages/NotificationsPage.tsx` |
| 前端逻辑 | `frontend/src/lib/notification-state.ts` |
| 相关页面 | `frontend/src/components/video/CommentSection.tsx`、`frontend/src/layouts/RootLayout.tsx` |

## 9. 模块依赖

- 依赖账号模块：接收者/发送者用户身份与 JWT。
- 依赖互动模块：点赞、评论、回复、关注是触发源。
- 依赖视频模块：通知跳转与评论定位需要视频 ID。
- 与内容治理无直接依赖。

## 10. 当前限制

- 轮询实现，无 WebSocket/SSE，未读最多延迟 60 秒。
- 无通知删除、分类筛选、免打扰、消息偏好。
- 评论回复为平铺列表，不支持楼栋分页；父评论删除后回退“已注销用户”。
- 关联对象删除后不级联清理历史通知。
- 评论定位仅在目标评论位于当前分页时生效，不跨页跳转。
- 无通知已读时间字段，使用 `is_read` + `updated_at` 表达。

## 11. 改造注意事项

- 改为实时推送需新增 WebSocket/SSE 基础设施，并同步 `NotificationBell`、`NotificationsPage`、后端事件发布与连接管理。
- 修改通知类型需同步 `NotificationType`、`NotificationTargetType`、数据库注释、前端展示与跳转规则。
- 修改触发规则需同时检查点赞/评论/关注服务与测试，避免重复或漏通知。
- 增加通知删除/分类需要扩展 `user_notification` 与查询接口；当前 `is_deleted` 仅预留。
- 不要修改已应用的 `V16` 迁移；新增字段走 `V18+`。
