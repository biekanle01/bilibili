# `docs/implemented-features.md` 的 F-17 更新建议

> **已整合，保留作历史记录**：F-17 内容已写入 [docs/implemented-features.md](./implemented-features.md) §1.1、§5、§6、§23。本文件不再代表待办事项，仅保留并行开发期的合并建议。

## 1. 功能总览新增行

```markdown
| F-17 | 站内通知 | 已完成 | 视频点赞/评论/回复/关注通知、未读徽标与轮询、通知分页、单条与全部已读、评论回复与定位 |
```

## 2. 数据库章节新增

迁移表：

```markdown
| `V16__create_user_notification_and_comment_reply.sql` | `user_notification` 通知表与接收者列表/未读索引、`video_comment.parent_comment_id` 回复关系 |
```

数据表说明：

```markdown
- `user_notification`：接收者、触发用户、通知类型、关联对象类型与 ID、关联视频 ID、内容摘要、已读状态、时间、逻辑删除；按 `(recipient_id, is_deleted, created_at DESC, id DESC)` 分页，按 `(recipient_id, is_deleted, is_read)` 统计未读。
- `video_comment.parent_comment_id`：顶层评论为空，回复评论指向被回复评论 ID。
```

## 3. 正文新增章节

```markdown
## 23. 站内通知（F-17）

### 23.1 接口

| 方法 | 路径 | 鉴权 | 说明 |
|---|---|---|---|
| GET | `/api/notifications?page=1&size=20` | Bearer JWT | 当前用户通知分页，`size` 1–50 |
| GET | `/api/notifications/unread-count` | Bearer JWT | 当前用户未读数量 |
| PUT | `/api/notifications/{notificationId}/read` | Bearer JWT | 单条标记已读 |
| PUT | `/api/notifications/read-all` | Bearer JWT | 当前用户全部标记已读 |

`POST /api/videos/{videoId}/comments` 请求体新增可选 `parentId`，用于回复评论；评论 VO 新增 `parentId`、`parentNickname`。

### 23.2 规则

- 通知类型：`VIDEO_LIKE`、`VIDEO_COMMENT`、`COMMENT_REPLY`、`USER_FOLLOW`。
- 点赞：首次有效点赞通知视频作者；重复点赞不重复通知；点自己视频、作者为空不通知。
- 评论：顶层评论通知视频作者；评论自己的视频不通知。
- 回复：只通知被回复评论作者；回复自己的评论不通知；父评论不存在或跨视频返回 400。
- 关注：首次有效关注通知被关注用户；重复关注不重复通知；禁止关注自己。
- 取消点赞/关注不撤回历史通知。
- 所有读写仅使用 JWT 当前用户 ID；操作他人通知返回 403，通知不存在返回 404。
- 通知由 `NotificationPublisher` 在事务提交后创建，回滚不创建；创建失败记录错误日志，不影响原业务。

### 23.3 前端

- Header 登录后显示通知铃铛；未读 0 不显示数字，超过 99 显示 `99+`，60 秒轮询。
- `/notifications` 支持分页、未读高亮、单条已读、全部已读、空态/加载/错误重试与移动端适配。
- 视频类通知跳转 `/video/{videoId}`；评论回复跳转 `/video/{videoId}?commentId={commentId}` 并定位高亮；关注通知跳转 `/space/{userId}`。
- 关联对象缺失时展示“关联内容已删除”或落入详情页 404，不崩溃。
- 评论区新增回复入口与“回复 @昵称”展示。
```

## 4. 测试与验证章节新增

```markdown
- 后端新增通知服务、通知控制器、事务提交/回滚、点赞/评论/回复/关注触发与去重测试；`mvn test` 320 个用例通过。
- 前端新增通知跳转/未读徽标/已读状态纯函数测试；`npm run test` 188 个用例通过；`npm run lint` 0 error；`npm run build` 通过。
- 使用独立数据库 `bilibili_f17_notification` 完成真实接口冒烟：四类通知均生成、重复点赞/关注不重复、用户数据隔离、越权 403、单条与全部已读生效。
```

## 5. 已知限制章节追加

```markdown
- 通知采用轮询，无 WebSocket/SSE 实时推送；无通知删除、分类筛选与免打扰设置。
- 评论回复为平铺列表展示，不做楼栋分页。
- 关联对象删除后不级联删除历史通知。
```
