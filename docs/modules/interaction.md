# 互动模块

## 1. 模块职责

互动模块统一承载用户对视频与用户的关系型操作：

- 视频评论与回复、评论删除。
- 视频点赞与取消点赞。
- 视频收藏、取消收藏、我的收藏列表。
- 用户关注、取消关注、我的关注、我的粉丝。
- 互动触发的站内通知事件发布（通知本身见[通知模块](./notification.md)）。

不包含：弹幕（见[弹幕模块](./danmaku.md)）、观看历史（见[观看历史模块](./history.md)）。

## 2. 技术选型

| 技术 | 用途 |
|---|---|
| MyBatis-Plus | 简单 CRUD 与逻辑删除 |
| 手写 Mapper XML | 收藏列表、关注/粉丝列表、评论列表等 JOIN 查询 |
| MySQL 唯一索引 + upsert | 点赞/收藏/关注的幂等关系 |
| React + TanStack Query | 互动按钮、乐观更新、缓存失效 |
| Spring 事务同步 | 通知在业务事务提交后创建 |

## 3. 实现机制

### 3.1 评论

- `GET /api/videos/{videoId}/comments`：分页、按创建时间倒序、平铺展示；不冗余昵称，按 `user_id` 批量查询作者。
- `POST /api/videos/{videoId}/comments`：内容 trim 后 1–500 字；`parentId` 可选，必须是同一视频下未删除的评论，否则 400。
- `DELETE /api/comments/{commentId}`：仅作者可删除，逻辑删除。
- 视频不存在或未删除校验失败返回 404 / `40401`。
- 回复评论的 `CommentVO` 含 `parentId`、`parentNickname`；父评论按主键批量回填。
- 创建评论后发布通知事件：顶层评论通知视频作者；回复只通知被回复评论作者。

### 3.2 点赞

- `video_like` 以 `(video_id, user_id)` 唯一。
- 点赞使用 `INSERT ... ON DUPLICATE KEY UPDATE is_deleted = 0`，重复点赞幂等且不新增记录。
- 取消点赞将 `is_deleted` 置 1；再次点赞恢复原记录。
- 状态查询返回 `{liked, likeCount}`；匿名用户 `liked = false`。
- 首次有效点赞且视频作者非空、非本人时发布通知。

### 3.3 收藏

- `video_favorite` 以 `(user_id, video_id)` 唯一，同一用户同一视频只有一条有效收藏关系。
- F-21 起收藏记录带 `folder_id`，收藏/移动收藏夹只更新 `folder_id`，不改变 `favoriteCount`。
- 每个用户一个默认收藏夹（`user_favorite_folder.is_default = 1`），新用户注册自动创建，历史用户由 `V18` 回填。
- 收藏使用 upsert，重复收藏幂等；再次收藏刷新 `created_at`。
- 取消收藏逻辑删除；`favoriteCount` 只统计未删除记录。
- 收藏夹名称 1–20 码点，同一用户规范化后不重名；默认夹不可删除/重命名。
- 删除普通收藏夹时，其中的有效收藏迁移到默认收藏夹后再删除收藏夹。
- 我的收藏列表默认查询默认收藏夹；指定收藏夹走 `/api/users/me/favorite-folders/{folderId}/videos`，均通过 JOIN 分页并按收藏时间倒序。

### 3.4 关注

- `user_follow` 方向：`follower_id`（发起者）→ `following_id`（被关注者）。
- `(follower_id, following_id)` 唯一，upsert 幂等；取消关注逻辑删除。
- 禁止关注自己：服务层校验 + 数据库 `CHECK`。
- 我的关注/粉丝列表使用 JOIN 与 `EXISTS` 计算关注状态，避免 N+1。
- 关注数、粉丝数实时 COUNT，过滤已注销用户。
- 首次有效关注通知被关注用户。

### 3.5 前端交互一致性

- 点赞、收藏、关注使用乐观更新，失败回滚并提示。
- 成功后失效相关 Query Key：视频详情、状态、列表、收藏页、主页统计、关注/粉丝列表。
- 未登录点击写操作跳转登录并回跳当前页面。
- 401 按 `lib/auth-state.ts` 白名单清理登录态（点赞/收藏/评论写操作在名单内）。

## 4. 前后端职责

| 职责 | 前端 | 后端 |
|---|---|---|
| 评论 | 列表、分页、发表、回复、删除、登录回跳 | 校验、父评论校验、逻辑删除、通知事件 |
| 点赞/收藏 | 按钮状态、计数、乐观更新 | 幂等 upsert、计数、通知事件 |
| 关注 | 关注按钮、主页统计、列表 | 自关注校验、幂等 upsert、统计、通知事件 |
| 列表 | 收藏/关注/粉丝分页与空态 | JOIN 查询、用户隔离、可见性过滤 |

## 5. 数据流

```mermaid
flowchart LR
    A[点赞/收藏/关注/评论请求] --> B[Controller]
    B --> C[Service 事务]
    C --> D[(关系表 / 评论表)]
    C -->|事务内发布事件| E[NotificationPublisher]
    E -->|afterCommit| F[创建通知]
    C --> G[返回状态与计数]
    G --> H[前端更新缓存]
```

## 6. 数据结构

主要表：

- `video_comment`：评论、`parent_comment_id` 回复关系。
- `video_like`：`(video_id, user_id)` 唯一，`is_deleted` 表示点赞状态。
- `video_favorite`：`(user_id, video_id)` 唯一，`created_at` 再次收藏刷新。
- `user_follow`：`(follower_id, following_id)` 唯一，CHECK 禁止自关注。

完整字段与索引见 [database.md](../database.md)。

## 7. API 接口

| 方法 | 路径 | 鉴权 | 说明 |
|---|---|---|---|
| GET | `/api/videos/{videoId}/comments` | 公开 | 评论分页 |
| POST | `/api/videos/{videoId}/comments` | JWT | 评论/回复 |
| DELETE | `/api/comments/{commentId}` | JWT | 删除本人评论 |
| GET | `/api/videos/{videoId}/like` | 公开（可选 JWT） | 点赞状态与数量 |
| POST | `/api/videos/{videoId}/like` | JWT | 点赞 |
| DELETE | `/api/videos/{videoId}/like` | JWT | 取消点赞 |
| GET | `/api/videos/{videoId}/favorite` | 公开（可选 JWT） | 收藏状态、数量与所在收藏夹 |
| POST | `/api/videos/{videoId}/favorite?folderId=` | JWT | 收藏，缺省进入默认收藏夹 |
| PATCH | `/api/videos/{videoId}/favorite` | JWT | 移动收藏到其他收藏夹 |
| DELETE | `/api/videos/{videoId}/favorite` | JWT | 取消收藏 |
| GET | `/api/users/me/favorites` | JWT | 默认收藏夹分页 |
| GET/POST | `/api/users/me/favorite-folders` | JWT | 收藏夹列表 / 创建 |
| GET/PATCH/DELETE | `/api/users/me/favorite-folders/{folderId}` | JWT | 详情 / 重命名 / 删除并迁移 |
| GET | `/api/users/me/favorite-folders/{folderId}/videos` | JWT | 收藏夹内视频分页 |
| POST | `/api/users/{userId}/follow` | JWT | 关注 |
| DELETE | `/api/users/{userId}/follow` | JWT | 取消关注 |
| GET | `/api/users/me/following` | JWT | 我的关注 |
| GET | `/api/users/me/followers` | JWT | 我的粉丝 |

完整说明见 [api.md](../api.md) §3.4、§3.5、§3.9。

## 8. 代码入口

| 层 | 文件 |
|---|---|
| Controller | `backend/src/main/java/com/example/backend/controller/CommentController.java`、`LikeController.java`、`FavoriteController.java`、`FavoriteFolderController.java`、`UserFollowController.java` |
| Service | `service/CommentService.java`、`VideoLikeService.java`、`VideoFavoriteService.java`、`UserFavoriteFolderService.java`、`UserFollowService.java` 及 `service/impl/` |
| 数据 | `mapper/VideoCommentMapper.java`、`VideoLikeMapper.java`、`VideoFavoriteMapper.java`、`UserFavoriteFolderMapper.java`、`UserFollowMapper.java` 及 `resources/mapper/*.xml` |
| 通知触发 | `service/impl/CommentServiceImpl.java`、`VideoLikeServiceImpl.java`、`UserFollowServiceImpl.java` |
| VO | `vo/CommentVO.java`、`LikeStatusVO.java`、`FavoriteStatusVO.java`、`UserSummaryVO.java` |
| 前端组件 | `frontend/src/components/video/CommentSection.tsx`、`VideoLikeButton.tsx`、`VideoFavoriteButton.tsx`、`components/favorite/FavoriteFolderSidebar.tsx`、`FavoriteFolderFormDialog.tsx`、`components/user/UserFollowButton.tsx` |
| 前端页面 | `frontend/src/pages/FavoritesPage.tsx`、`UserRelationsPage.tsx`、`SpacePage.tsx` |
| 前端逻辑 | `frontend/src/lib/favorite-state.ts`、`favorite-folder.ts`、`user-follow-state.ts`、`auth-state.ts` |

## 9. 模块依赖

- 依赖账号模块：所有写操作从 JWT 获取用户。
- 依赖视频模块：视频存在且 `COMPLETED` 才允许互动。
- 通知模块依赖本模块的点赞/评论/关注触发点。
- 个人主页依赖关注关系与视频投稿归属。

## 10. 当前限制

- 评论无楼中楼分页、评论点赞、@ 提及、图片/富文本、评论审核。
- 点赞/收藏无用户列表、防刷。
- 关注无互关标记、关注推荐、粉丝分组、拉黑、隐私设置。
- 计数为实时 COUNT，大 V/大数据量下存在性能压力。
- 评论列表父评论昵称实时查询，父评论删除后展示兜底文案。
- 取消点赞/关注不撤回历史通知。

## 11. 改造注意事项

- 修改关系表唯一键列序会影响主要查询与 upsert，需要评估索引。
- 评论回复层级扩展（楼中楼）会影响 `video_comment` 结构、列表查询、通知目标与前端展示。
- 修改通知触发规则必须同步[通知模块](./notification.md)与测试。
- 互动写操作变更会影响前端乐观更新、缓存 Key 与 401 清理白名单。
- 不要直接修改已应用的 `V5`/`V7`/`V8`/`V14`/`V16` 迁移。
