# 阶段十：站内通知（F-17）

> 本文只描述 F-17 新增结构，不覆盖共享的 `database-design.md` / `api-catalog.md`，避免与并行开发的 F-18 文档冲突。

## 1. 迁移

`V16__create_user_notification_and_comment_reply.sql`：

- 新建 `user_notification`。
- `video_comment` 增加 `parent_comment_id BIGINT NULL`。

集成顺序：F-16 `V15` → F-17 `V16` → F-18 `V17`。

## 2. 表结构

### 2.1 `user_notification`

| 字段 | 类型 | 约束/默认 | 含义 |
|---|---|---|---|
| id | BIGINT | PK AUTO_INCREMENT | 主键 |
| recipient_id | BIGINT | NOT NULL | 通知接收者 |
| sender_id | BIGINT | NOT NULL | 触发通知的用户 |
| type | VARCHAR(30) | NOT NULL | 通知类型枚举名 |
| target_type | VARCHAR(20) | NOT NULL | VIDEO/COMMENT/USER |
| target_id | BIGINT | NOT NULL | 关联对象 ID |
| video_id | BIGINT | NULL | 评论回复定位视频 |
| content | VARCHAR(500) | NULL | 评论/回复摘要 |
| is_read | TINYINT | NOT NULL DEFAULT 0 | 0 未读 / 1 已读 |
| created_at | DATETIME | NOT NULL DEFAULT CURRENT_TIMESTAMP | 创建时间 |
| updated_at | DATETIME | NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP | 更新时间 |
| is_deleted | TINYINT | NOT NULL DEFAULT 0 | 逻辑删除 |

索引：

- `idx_notification_recipient_list (recipient_id, is_deleted, created_at DESC, id DESC)`
- `idx_notification_recipient_unread (recipient_id, is_deleted, is_read)`

全库无外键；接收者、触发者、业务对象一致性由业务层保证。

### 2.2 `video_comment.parent_comment_id`

- 可空；顶层评论为 NULL，回复评论指向被回复评论主键。
- 不新增索引：当前只按主键读取父评论，列表仍走原有 `(video_id, is_deleted, created_at DESC, id DESC)`。

## 3. API 目录（增量）

| 方法 | 路径 | 鉴权 | 说明 |
|---|---|---|---|
| GET | `/api/notifications` | Bearer JWT | 当前用户通知分页 |
| GET | `/api/notifications/unread-count` | Bearer JWT | 当前用户未读数量 |
| PUT | `/api/notifications/{notificationId}/read` | Bearer JWT | 单条已读 |
| PUT | `/api/notifications/read-all` | Bearer JWT | 全部已读 |
| POST | `/api/videos/{videoId}/comments` | Bearer JWT | 请求体新增可选 `parentId`，用于回复评论 |

通知列表返回触发用户公开昵称、头像与业务关联 ID，不返回接收者 ID、逻辑删除等内部字段。

## 4. 事务与可靠性

`NotificationPublisher.publishAfterCommit(event)`：

1. 若当前事务同步处于激活状态，注册 `afterCommit` 回调。
2. 事务提交后调用 `NotificationService.createNotification`。
3. 事务回滚不执行回调。
4. 通知创建异常捕获并记录 `ERROR` 日志，不影响原业务。

`NotificationService.createNotification` 在接收者与触发者相同时直接返回。

## 5. 前端结构

| 文件 | 作用 |
|---|---|
| `src/components/layout/NotificationBell.tsx` | Header 未读徽标与入口 |
| `src/pages/NotificationsPage.tsx` | `/notifications` 通知列表、分页、已读操作 |
| `src/lib/notification-state.ts` | 跳转链接、动作文案、徽标、已读状态纯函数 |
| `src/components/video/CommentSection.tsx` | 回复入口、父评论展示、通知定位高亮 |

Query：

- 列表：`GET /notifications` 分页 Query，`staleTime` 15s。
- 未读：独立 Query，Key 附带当前用户 ID，60s 轮询。
- Mutation：单条已读、全部已读，先乐观更新列表与未读徽标，失败失效缓存回滚。
