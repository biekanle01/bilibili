# F-17 站内通知系统

| 项目 | 内容 |
|---|---|
| 功能编号 | F-17 |
| 状态 | 已实现（MVP） |
| 分支 | `feature/F-17-notification` |
| 数据库迁移 | `V16__create_user_notification_and_comment_reply.sql` |
| 前端路由 | `/notifications` |
| 依赖功能 | F-04 评论、F-07 点赞、F-15 关注 |

## 1. 目标与范围

第一期支持四类站内通知：

- 视频点赞通知：`VIDEO_LIKE`
- 视频评论通知：`VIDEO_COMMENT`
- 评论回复通知：`COMMENT_REPLY`
- UP 主关注通知：`USER_FOLLOW`

不包含 WebSocket 实时推送；采用 TanStack Query 轮询与页面重新进入时刷新未读数。通知创建失败不影响点赞、评论、关注等原业务。

## 2. 数据模型

### 2.1 `user_notification`

| 字段 | 类型 | 说明 |
|---|---|---|
| `id` | `BIGINT` PK AUTO_INCREMENT | 通知 ID |
| `recipient_id` | `BIGINT NOT NULL` | 接收者用户 ID |
| `sender_id` | `BIGINT NOT NULL` | 触发用户 ID |
| `type` | `VARCHAR(30) NOT NULL` | `VIDEO_LIKE` / `VIDEO_COMMENT` / `COMMENT_REPLY` / `USER_FOLLOW` |
| `target_type` | `VARCHAR(20) NOT NULL` | `VIDEO` / `COMMENT` / `USER` |
| `target_id` | `BIGINT NOT NULL` | 关联对象 ID |
| `video_id` | `BIGINT NULL` | 评论回复定位视频所需 |
| `content` | `VARCHAR(500) NULL` | 评论/回复摘要；点赞、关注为空 |
| `is_read` | `TINYINT NOT NULL DEFAULT 0` | 0 未读 / 1 已读 |
| `created_at` | `DATETIME` | 创建时间 |
| `updated_at` | `DATETIME` | 更新时间 |
| `is_deleted` | `TINYINT NOT NULL DEFAULT 0` | 逻辑删除 |

索引：

- `idx_notification_recipient_list (recipient_id, is_deleted, created_at DESC, id DESC)`：接收者通知分页。
- `idx_notification_recipient_unread (recipient_id, is_deleted, is_read)`：未读数量统计。

通知只保存业务关联 ID，不保存前端跳转 URL。评论回复额外保存 `video_id`，避免通知列表逐条反查评论所属视频。

### 2.2 评论回复扩展

`video_comment` 新增：

- `parent_comment_id BIGINT NULL`：为空表示顶层评论，非空表示回复的评论 ID。
- Entity 使用 `@TableField("parent_comment_id")` 映射 `parentId`。

## 3. 通知触发规则

| 场景 | 接收者 | 触发条件 | 关联对象 |
|---|---|---|---|
| 点赞视频 | 视频作者 | 首次有效点赞；已点赞重复点击不触发；作者为空或点自己视频不触发 | `target_type=VIDEO`，`target_id=videoId` |
| 评论视频 | 视频作者 | 顶层评论；评论自己的视频不触发 | `target_type=VIDEO`，`target_id=videoId` |
| 回复评论 | 被回复评论作者 | 回复他人评论；回复自己评论不触发；MVP 不再额外通知视频作者 | `target_type=COMMENT`，`target_id=新回复评论 ID`，`video_id=videoId` |
| 关注用户 | 被关注用户 | 首次有效关注；重复关注不触发；不能关注自己 | `target_type=USER`，`target_id=关注者用户 ID` |

取消点赞、取消关注不撤回历史通知；再次点赞/关注按新的有效互动创建新通知。

## 4. API

| 方法 | 路径 | 鉴权 | 说明 |
|---|---|---|---|
| GET | `/api/notifications?page=1&size=20` | Bearer JWT | 当前用户通知分页，`size` 1–50，按创建时间倒序 |
| GET | `/api/notifications/unread-count` | Bearer JWT | 返回 `{ "unreadCount": number }` |
| PUT | `/api/notifications/{id}/read` | Bearer JWT | 单条标记已读，仅接收者可操作 |
| PUT | `/api/notifications/read-all` | Bearer JWT | 当前用户全部未读标记已读 |

响应沿用 `ApiResponse` 与统一错误码：

- 通知不存在：404 / `40401`
- 操作他人通知：403 / `40301`
- 未登录：401 / `40101`
- 参数越界：400 / `40001`

通知列表 VO 字段：`id`、`type`、`targetType`、`targetId`、`videoId`、`senderId`、`senderNickname`、`senderAvatarUrl`、`content`、`read`、`createdAt`。发送者已注销时昵称为空，前端展示“已注销用户”。

## 5. 权限与事务

- 所有用户 ID 均从 JWT `Authentication.getName()` 获取，不接受客户端传入。
- 列表、未读数、单条已读、全部已读全部按当前用户隔离。
- 单条已读先校验接收者，再执行条件更新；操作他人通知返回 403。
- 通知创建通过 `NotificationPublisher` 注册 `TransactionSynchronization.afterCommit`：
  - 原业务事务提交后才插入通知；
  - 原业务事务回滚时不创建通知；
  - 通知创建异常只记录 `ERROR` 日志，不向主流程传播；
  - 创建入口同时跳过接收者与触发者相同的事件。

## 6. 前端

- Header 新增通知铃铛入口，仅登录展示；未读数 0 不展示徽标，超过 99 展示 `99+`，60 秒轮询一次。
- `/notifications` 页面：分页、未读高亮、单条标记已读、全部标记已读、空态/加载/错误/重试、移动端适配。
- 点击通知：
  - `VIDEO`：`/video/{videoId}`
  - `COMMENT`：`/video/{videoId}?commentId={commentId}`，详情页评论区滑动定位并高亮；目标不在当前页时提示可能已删除或位于其他分页
  - `USER`：`/space/{userId}`
- 关联对象缺失或已删除时仍可标记已读，页面展示“关联内容已删除”或自然落入视频/用户 404 处理，不崩溃。
- 通知未读数 Query Key 附带当前用户 ID，避免切换账号复用缓存；Mutation 使用乐观更新立即改变列表与未读徽标，失败回滚并失效缓存。
- 评论区新增“回复”入口与“回复 @昵称”展示；未登录不展示回复按钮。

## 7. 测试

后端新增/覆盖：

- 通知创建字段落库、自己通知自己跳过。
- 点赞首次/重复/自己的视频/无作者视频。
- 评论自己的视频不通知、评论他人视频通知作者。
- 回复他人只通知被回复评论作者、回复自己不通知、父评论不存在或跨视频拒绝。
- 关注首次/重复通知。
- 通知分页映射、未读数、单条已读、越权 403、不存在 404、全部已读。
- 事务提交后创建、事务回滚不创建、通知失败不传播。
- 通知接口当前用户隔离与参数校验。

前端新增/覆盖：通知跳转链接、动作文案、未读徽标、单条/全部已读状态更新、发送者兜底昵称、通知接口 401 清理登录态。

验证结果：后端 `mvn test` 320 个用例通过；前端 `npm run test` 188 个用例通过、`npm run lint` 0 error、`npm run build` 通过。独立数据库 `bilibili_f17_notification` 真实接口冒烟验证：四类通知生成、重复点赞/关注不重复、用户隔离、越权 403、单条与全部已读生效。

## 8. 已知限制

- 无 WebSocket / SSE 实时推送，未读数最多延迟 60 秒。
- 无通知删除、通知分类筛选、免打扰设置。
- 评论回复采用平铺列表展示，不做楼中楼分页。
- 回复通知默认只通知被回复评论作者，不额外通知视频作者，避免重复通知。
- 关联对象删除后不级联删除历史通知。

## 9. 集成分支注意事项

- 本分支从 `master`（V14）创建，使用预留迁移版本 **V16**。
- F-16 分支已占用 **V15**，F-18 预留 **V17**；集成时须按 V15、V16、V17 的顺序合并并执行迁移。
- 未在共享开发数据库执行 V16；本地验证使用独立数据库 `bilibili_f17_notification`。
