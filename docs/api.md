# 视频弹幕网站 API 参考

本文档依据当前 Controller、DTO/VO、`SecurityConfig` 与 OpenAPI 配置整理。接口的模块级调用流程见对应模块文档；本文档负责全局规范、接口分类与鉴权边界。

## 1. 全局约定

### 1.1 响应结构

```json
{
  "code": 0,
  "message": "success",
  "data": {}
}
```

- `code = 0` 表示成功；非 0 为业务错误。
- `data` 为业务数据，无数据时为 `null`。
- 响应不包含堆栈、SQL 错误、密码、Token、密钥等敏感信息。

### 1.2 数据类型与分页

- 数据库 `BIGINT` 主键在 JSON 中统一返回字符串。
- 分页响应：

```json
{
  "list": [],
  "page": 1,
  "size": 12,
  "total": 0,
  "hasMore": false
}
```

- 分页参数：`page >= 1`，`size` 通常 1–50；不同接口默认值见接口表。
- 时间字段为 `Asia/Shanghai` 的日期时间字符串。

### 1.3 错误码

| HTTP | 业务码 | 含义 |
|---|---|---|
| 200 | `0` | 成功 |
| 400 | `40001` | 参数错误 |
| 400 | `40002` | 昵称包含敏感词 |
| 400 | `40003` | 内容包含敏感词 |
| 401 | `40101` | 未登录 / Token 失效 / 凭据错误 |
| 403 | `40301` | 无权限或非资源所有者 |
| 404 | `40401` | 资源不存在 |
| 409 | `40901` | 用户名冲突 |
| 409 | `40902` | 昵称冲突 |
| 409 | `40903` | 资料版本冲突 |
| 409 | `40904` | 重复举报弹幕 |
| 409 | `40905` | 举报已完成审核 / 并发审核失败 |
| 413 | `41301` | 头像超过大小限制 |
| 415 | `41501` | 头像格式不支持 |
| 429 | `42901` | 弹幕发送过于频繁 |
| 500 | `50000` | 服务器异常 |

全局异常处理位于 `backend/src/main/java/com/example/backend/common/GlobalExceptionHandler.java`；认证失败与权限不足分别由 `security/RestAuthenticationEntryPoint.java`、`security/RestAccessDeniedHandler.java` 输出统一 JSON。

## 2. 鉴权边界

鉴权实现：`backend/src/main/java/com/example/backend/config/SecurityConfig.java`。

### 2.1 公开接口

| 规则 | 说明 |
|---|---|
| `OPTIONS /**` | CORS 预检全部放行 |
| `POST /api/auth/register`、`POST /api/auth/login` | 注册与登录 |
| `POST /api/auth/refresh`、`POST /api/auth/logout` | 刷新 Access Token、退出当前设备（Refresh Token 走 HttpOnly Cookie） |
| `POST /api/auth/password-reset/request`、`POST /api/auth/password-reset/confirm` | 密码找回（统一响应，避免账号枚举） |
| `GET /api/videos/**` | 视频列表、详情、处理状态、点赞/收藏/弹幕等 GET 状态查询 |
| `GET /api/video-categories` | 分类字典 |
| `GET /api/users/*/space`、`GET /api/users/*/videos` | 个人主页与用户投稿 |
| `POST /api/videos/*/play` | 播放量自增 |
| `/v3/api-docs/**`、`/swagger-ui/**`、`/swagger-ui.html`、`/error` | OpenAPI 与错误页 |

> `GET /api/videos/**` 是通配放行；同路径的 `POST`/`PUT`/`DELETE` 仍需登录。

### 2.2 需要登录

除上述公开接口外，全部需要 `Authorization: Bearer <Access Token>`。包括：当前用户、个人资料、密码修改、登录设备会话、头像历史、评论写操作、点赞/收藏写操作、我的收藏、上传、观看历史、关注/取关、关注/粉丝列表、我的投稿、投稿编辑/删除、通知、弹幕写操作与举报。

> Access Token 为短期 HS256 JWT（默认 900 秒，含 `sub/jti/sid/typ=access`）；Refresh Token 为不透明随机串，通过 `HttpOnly + SameSite` Cookie 下发。旧版无 `typ/sid` 的单 Token 会被拒绝，需要重新登录。

### 2.3 管理员

- `/api/admin/**` 要求 `ROLE_ADMIN` 或 `ROLE_SUPER_ADMIN`；`/api/admin/administrators/**` 仅要求 `ROLE_SUPER_ADMIN`。
- JWT 只保存 `userId`；`JwtAuthenticationFilter` 每次请求从 `app_user.role` 重建权限：所有用户授予 `ROLE_USER`，`ADMIN` 额外授予 `ROLE_ADMIN`，`SUPER_ADMIN` 同时授予 `ROLE_ADMIN` 与 `ROLE_SUPER_ADMIN`。
- 同一过滤器每次请求读取 `app_user.status`：`BANNED` 用户清空认证上下文，受保护接口返回 401，旧 JWT 立即失效；登录接口在密码正确后拒绝封禁账号，返回 403。
- 未登录返回 401 / `40101`；已登录无权限返回 403 / `40301`。请求参数、请求体或 JWT 内容不能改变服务端角色。

## 3. 接口分类

### 3.1 认证与当前用户

Controller：`controller/AuthController.java`、`controller/UserController.java`

| 方法 | 路径 | 鉴权 | 说明 |
|---|---|---|---|
| POST | `/api/auth/register` | 公开 | 注册并签发双 Token；body `{username,password,nickname?}` |
| POST | `/api/auth/login` | 公开 | 登录，返回 `AuthTokenVO{token,accessToken,expiresIn,refreshExpiresIn,user}`，Refresh Token 写入 HttpOnly Cookie |
| POST | `/api/auth/refresh` | 公开（Cookie） | 轮换 Refresh Token 并签发新 Access Token；旧 Refresh Token 立即失效 |
| POST | `/api/auth/logout` | 公开（可选 Bearer） | 撤销当前会话、将 Access Token 的 `jti` 加入黑名单并清除 Cookie |
| GET | `/api/users/me` | JWT | 当前用户，`UserVO` 含 `role` |

### 3.2 个人资料

Controller：`controller/ProfileController.java`

| 方法 | 路径 | 鉴权 | 说明 |
|---|---|---|---|
| GET | `/api/users/me/profile` | JWT | 资料详情，含 `bio` 与 `version` |
| PATCH | `/api/users/me/profile` | JWT | 修改昵称与个人简介，body `{nickname,version,bio?}`，乐观锁；`bio` 缺省不修改、空字符串清空，≤200 码点 |
| GET | `/api/users/me/nickname-availability` | JWT | 昵称可用性，`?nickname=` |
| POST | `/api/users/me/avatar` | JWT | multipart `file`，可带 `version`；JPG/PNG/WebP ≤ 5MB；新头像进入 PENDING 审核，审核通过后才成为当前头像 |
| GET | `/api/users/me/avatar-history` | JWT | 头像历史与审核状态 |
| POST | `/api/users/me/avatar-history/{historyId}/restore` | JWT | 恢复已通过审核的历史头像，body `{version}`，遵循乐观锁 |
| DELETE | `/api/users/me/avatar-history/{historyId}` | JWT | 删除非当前历史头像 |
| POST | `/api/users/me/password` | JWT | 修改密码，body `{currentPassword,newPassword}`；成功后撤销全部旧会话并重签当前设备令牌 |

### 3.2.1 登录设备会话

Controller：`controller/SessionController.java`

| 方法 | 路径 | 鉴权 | 说明 |
|---|---|---|---|
| GET | `/api/users/me/sessions` | JWT | 当前账号全部有效会话，标记 `current` |
| DELETE | `/api/users/me/sessions/current` | JWT | 退出当前设备并清除 Cookie |
| DELETE | `/api/users/me/sessions/others` | JWT | 退出其他所有设备，返回撤销数量 |
| DELETE | `/api/users/me/sessions/all` | JWT | 退出全部设备并清除 Cookie |
| DELETE | `/api/users/me/sessions/{sessionId}` | JWT | 退出指定设备；仅能操作本人会话 |

管理员人工头像审核：`GET /api/admin/users/{userId}/avatar-history`、`PUT /api/admin/users/{userId}/avatar-history/{historyId}/review`，body `{status: APPROVED|REJECTED, note?}`。

### 3.3 视频浏览、搜索、分类与播放

Controller：`controller/VideoController.java`、`controller/VideoCategoryController.java`

| 方法 | 路径 | 鉴权 | 说明 |
|---|---|---|---|
| GET | `/api/videos` | 公开 | 分页列表；`page,size,keyword?,categoryId?,sort?`；`sort` 为 `recommend`/`latest`/`most_played` |
| GET | `/api/videos/{id}` | 公开 | 详情；非 `COMPLETED` 或不存在返回 404 |
| POST | `/api/videos/{id}/play` | 公开 | 播放量原子 +1，返回 `{playCount}` |
| GET | `/api/videos/{id}/processing-status` | 公开 | 处理状态 `{status,error}` |
| GET | `/api/video-categories` | 公开 | 未删除分类，按 `sort_order` 排序 |

### 3.4 评论与回复

Controller：`controller/CommentController.java`

| 方法 | 路径 | 鉴权 | 说明 |
|---|---|---|---|
| GET | `/api/videos/{videoId}/comments` | 公开 | 评论分页，最新在前 |
| POST | `/api/videos/{videoId}/comments` | JWT | 发表评论或回复；body `{content,parentId?}` |
| DELETE | `/api/comments/{commentId}` | JWT | 删除本人评论（逻辑删除） |

### 3.5 点赞与收藏

Controller：`controller/LikeController.java`、`controller/FavoriteController.java`、`controller/FavoriteFolderController.java`

| 方法 | 路径 | 鉴权 | 说明 |
|---|---|---|---|
| GET | `/api/videos/{videoId}/like` | 公开（可选 JWT） | `{liked,likeCount}`；匿名时 `liked=false` |
| POST | `/api/videos/{videoId}/like` | JWT | 点赞，幂等 |
| DELETE | `/api/videos/{videoId}/like` | JWT | 取消点赞 |
| GET | `/api/videos/{videoId}/favorite` | 公开（可选 JWT） | `{favorited,favoriteCount,folderId}` |
| POST | `/api/videos/{videoId}/favorite?folderId=` | JWT | 收藏，幂等；缺省进入默认收藏夹 |
| PATCH | `/api/videos/{videoId}/favorite` | JWT | body `{folderId}`，移动收藏夹 |
| DELETE | `/api/videos/{videoId}/favorite` | JWT | 取消收藏 |
| GET | `/api/users/me/favorites` | JWT | 默认收藏夹分页 |
| GET | `/api/users/me/favorite-folders` | JWT | 收藏夹列表（含视频数量） |
| POST | `/api/users/me/favorite-folders` | JWT | 创建收藏夹，body `{name}` |
| GET/PATCH/DELETE | `/api/users/me/favorite-folders/{folderId}` | JWT | 详情、重命名、删除（收藏迁移到默认夹） |
| GET | `/api/users/me/favorite-folders/{folderId}/videos` | JWT | 收藏夹内视频分页 |

### 3.6 视频上传

Controller：`controller/VideoUploadController.java`

| 方法 | 路径 | 鉴权 | 说明 |
|---|---|---|---|
| POST | `/api/videos/upload/init` | JWT | 申请预签名直传，body `{filename,contentType,fileSize}` |
| POST | `/api/videos/upload/complete` | JWT | 确认上传并发布，body `{uploadId,title,description?,categoryId}` |
| DELETE | `/api/videos/upload/{uploadId}` | JWT | 取消本人上传任务 |

文件本体由前端 `PUT` 到预签名 URL 直传 MinIO，不经过后端 API。

### 3.7 弹幕

Controller：`controller/DanmakuController.java`

| 方法 | 路径 | 鉴权 | 说明 |
|---|---|---|---|
| GET | `/api/videos/{videoId}/danmaku` | 公开 | 时间窗查询；`fromMs?,toMs?,limit?`，窗口 ≤ 60s，`limit` ≤ 500 |
| POST | `/api/videos/{videoId}/danmaku` | JWT | 发送弹幕；`{content,timeOffsetMs,type,color,fontSize}` |
| DELETE | `/api/danmaku/{danmakuId}` | JWT | 删除本人弹幕 |
| POST | `/api/danmaku/{danmakuId}/report` | JWT | 举报弹幕；`{reason,description?}`，重复举报 409 / `40904` |

### 3.8 观看历史

Controller：`controller/WatchHistoryController.java`

| 方法 | 路径 | 鉴权 | 说明 |
|---|---|---|---|
| POST | `/api/videos/{videoId}/history` | JWT | 上报/更新进度，`{progressSeconds,durationSeconds}` |
| GET | `/api/users/me/history` | JWT | 历史分页 |
| GET | `/api/users/me/history/{videoId}` | JWT | 单条续播查询 |
| DELETE | `/api/users/me/history/{videoId}` | JWT | 删除单条 |
| DELETE | `/api/users/me/history` | JWT | 清空历史 |

### 3.9 个人主页与关注

Controller：`controller/UserSpaceController.java`、`controller/UserFollowController.java`

| 方法 | 路径 | 鉴权 | 说明 |
|---|---|---|---|
| GET | `/api/users/{userId}/space` | 公开（可选 JWT） | 主页聚合：资料、投稿数、关注数、粉丝数、`followed`、`self` |
| GET | `/api/users/{userId}/videos` | 公开 | 用户已发布视频分页 |
| POST | `/api/users/{userId}/follow` | JWT | 关注，幂等；禁止自关注 |
| DELETE | `/api/users/{userId}/follow` | JWT | 取消关注 |
| GET | `/api/users/me/following` | JWT | 我的关注分页 |
| GET | `/api/users/me/followers` | JWT | 我的粉丝分页 |

### 3.10 个人投稿管理

Controller：`controller/SubmissionController.java`

| 方法 | 路径 | 鉴权 | 说明 |
|---|---|---|---|
| GET | `/api/users/me/submissions` | JWT | 我的投稿分页；`page,size?,status?,keyword?` |
| PUT | `/api/videos/{videoId}` | JWT | 编辑本人投稿的标题/简介/分类 |
| DELETE | `/api/videos/{videoId}` | JWT | 删除本人投稿（逻辑删除并尽力清理媒体） |

`PUT/DELETE /api/videos/{videoId}` 与公开 `GET` 同路径，按 HTTP 方法区分鉴权。

### 3.11 站内通知

Controller：`controller/NotificationController.java`

| 方法 | 路径 | 鉴权 | 说明 |
|---|---|---|---|
| GET | `/api/notifications` | JWT | 当前用户通知分页，默认 `size=20` |
| GET | `/api/notifications/unread-count` | JWT | `{unreadCount}` |
| PUT | `/api/notifications/{notificationId}/read` | JWT | 单条已读，仅接收者可操作 |
| PUT | `/api/notifications/read-all` | JWT | 全部已读 |

### 3.12 管理员弹幕举报审核

Controller：`controller/AdminDanmakuReportController.java`

| 方法 | 路径 | 鉴权 | 说明 |
|---|---|---|---|
| GET | `/api/admin/danmaku-reports` | ROLE_ADMIN / ROLE_SUPER_ADMIN | 举报分页；`page,size,status?,reason?,keyword?` |
| GET | `/api/admin/danmaku-reports/{id}` | ROLE_ADMIN / ROLE_SUPER_ADMIN | 举报详情 |
| PUT | `/api/admin/danmaku-reports/{id}/review` | ROLE_ADMIN / ROLE_SUPER_ADMIN | 审核；body `{result,note?}`，`result` 取值 `APPROVED` 或 `REJECTED` |

审核采用带 `status='PENDING'` 条件的原子更新；`APPROVED` 在同一事务内逻辑删除弹幕，`REJECTED` 保留。

### 3.13 管理员后台概览

Controller：`controller/AdminDashboardController.java`、`controller/AdminAdministratorController.java`

| 方法 | 路径 | 鉴权 | 说明 |
|---|---|---|---|
| GET | `/api/admin/dashboard` | ROLE_ADMIN / ROLE_SUPER_ADMIN | 返回 `{stats,recentUsers,recentVideos,today}`；统计为全站未删除记录数，今日新增按 `Asia/Shanghai` 自然日计算；最近动态各 5 条 |
| GET | `/api/admin/administrators` | ROLE_SUPER_ADMIN | 只读管理员账号列表，仅返回 `id,username,nickname,role,createdAt` |

统计使用一条聚合 SQL 返回六项指标，最近用户与最近视频各一条查询；不返回密码哈希、JWT 等敏感字段。

### 3.14 管理员用户管理

Controller：`controller/AdminUserController.java`

| 方法 | 路径 | 鉴权 | 说明 |
|---|---|---|---|
| GET | `/api/admin/users` | ROLE_ADMIN / ROLE_SUPER_ADMIN | 用户分页；`page,size,uid?,nickname?,status?,sort?`；`status` 为 `ACTIVE`/`BANNED`，`sort` 为 `LATEST`/`OLDEST` |
| GET | `/api/admin/users/{id}` | ROLE_ADMIN / ROLE_SUPER_ADMIN | 用户详情，含投稿/评论/粉丝/关注统计、最近 10 条投稿与最近封禁信息 |
| POST | `/api/admin/users/{id}/ban` | ROLE_ADMIN / ROLE_SUPER_ADMIN | 封禁；body `{reason}` 必填且 ≤ 500 字符 |
| POST | `/api/admin/users/{id}/unban` | ROLE_ADMIN / ROLE_SUPER_ADMIN | 解封；body `{reason?}` 可选 |
| GET | `/api/admin/users/{id}/operations` | ROLE_ADMIN / ROLE_SUPER_ADMIN | 该用户操作记录分页；`page,size` |

操作管理员 ID 取自 JWT 认证上下文，请求体不接受管理员字段。管理员账号不可被封禁（403）；重复封禁/解封返回 409；目标用户不存在返回 404。当前仅支持永久封禁。

### 3.15 管理员评论管理

Controller：`controller/AdminCommentController.java`

| 方法 | 路径 | 鉴权 | 说明 |
|---|---|---|---|
| GET | `/api/admin/comments` | ROLE_ADMIN / ROLE_SUPER_ADMIN | 评论分页；`page,size,commentId?,userId?,videoId?,keyword?,status?,sort?`，`size` ≤50，`status` 取 `ACTIVE`/`DELETED`，`sort` 取 `asc`/`desc` |
| GET | `/api/admin/comments/{id}` | ROLE_ADMIN / ROLE_SUPER_ADMIN | 评论详情与上下文（父评论、最多 50 条直接回复） |
| DELETE | `/api/admin/comments/{id}` | ROLE_ADMIN / ROLE_SUPER_ADMIN | 删除评论；body `{ "reason": "必填，≤500 字" }` |
| GET | `/api/admin/comments/{id}/operations` | ROLE_ADMIN / ROLE_SUPER_ADMIN | 评论操作记录 |

删除复用 `video_comment.is_deleted` 逻辑删除与条件更新防并发，操作管理员取自 JWT；弹幕管理继续复用 §3.12 的 `/api/admin/danmaku-reports/**`。

### 3.16 管理员视频管理

Controller：`controller/AdminVideoController.java`

| 方法 | 路径 | 鉴权 | 说明 |
|---|---|---|---|
| GET | `/api/admin/videos` | ROLE_ADMIN / ROLE_SUPER_ADMIN | 视频分页；`page,size,videoId?,title?,userId?,reviewStatus?,visibilityStatus?,sort?`，`size` ≤50 |
| GET | `/api/admin/videos/{id}` | ROLE_ADMIN / ROLE_SUPER_ADMIN | 视频详情：资料、投稿用户、分类、审核/处理/可见状态、播放/点赞/收藏统计与清晰度列表 |
| POST | `/api/admin/videos/{id}/takedown` | ROLE_ADMIN / ROLE_SUPER_ADMIN | 下架；body `{reason}` 必填且 ≤ 500 字符 |
| POST | `/api/admin/videos/{id}/restore` | ROLE_ADMIN / ROLE_SUPER_ADMIN | 恢复；body `{reason?}` 可选 |
| GET | `/api/admin/videos/{id}/operations` | ROLE_ADMIN / ROLE_SUPER_ADMIN | 该视频下架/恢复操作记录分页 |

下架只切换 `video.visibility_status`（`VISIBLE` → `HIDDEN`），不删除视频记录与媒体文件；恢复不改变 `processing_status`、`review_status`。重复下架/恢复返回 409，视频不存在返回 404。公开侧（§3.3 列表/搜索/详情/播放量、清晰度、处理状态与 UP 主投稿）对 `HIDDEN` 或 `REJECTED` 视频统一返回 404。

### 3.17 文档与健康检查

| 方法 | 路径 | 鉴权 | 说明 |
|---|---|---|---|
| GET | `/v3/api-docs/**` | 公开 | OpenAPI 定义，Orval 生成源 |
| GET | `/swagger-ui/**`、`/swagger-ui.html` | 公开 | Swagger UI |

## 4. OpenAPI 与前端代码生成

### 4.1 后端 OpenAPI

- 配置：`backend/src/main/java/com/example/backend/config/OpenApiConfig.java`
- 地址：`http://localhost:8080/v3/api-docs`
- 安全方案：`bearerAuth`（HTTP Bearer JWT）

### 4.2 前端 Orval

- 配置：`frontend/orval.config.ts`
- 命令：在 `frontend/` 执行 `npm run api:generate`（后端必须运行）
- 输出：`frontend/src/api/generated/`
- 客户端：`react-query` + `axios`
- 请求 mutator：`frontend/src/lib/axios.ts` 的 `apiMutator`
- 生成目录按 tag 拆分，包括 `auth`、`user`、`profile`、`video`、`category`、`comment`、`like`、`favorite`、`upload`、`danmaku`、`history`、`space`、`follow`、`submission`、`notification`、`admin-danmaku-report`。
- F-27 的 `admin-dashboard`、`admin-administrator` 两个 tag 已出现在后端 OpenAPI，但本次未重新运行 Orval；前端暂由手写 `frontend/src/api/admin-dashboard.ts` 调用统一 `apiMutator`，后续可重新生成。

**禁止手工修改 `frontend/src/api/generated/`。**

### 4.3 修改后端接口后的流程

1. 修改 Controller/DTO/VO。
2. 启动后端，确认 `/v3/api-docs` 已更新。
3. 在 `frontend/` 执行 `npm run api:generate`。
4. 检查生成文件差异，调整调用方页面。
5. 不要手动编辑生成文件；不要提交与 OpenAPI 不一致的生成结果。

## 5. 前端请求约定

- 统一 Axios 实例：`frontend/src/lib/axios.ts`，baseURL 默认 `/api`。
- 请求拦截器为除 `/auth/*` 外的请求附加 `Authorization`。
- 响应拦截器校验 `code`，非 0 抛出 `ApiError`。
- 401 仅在受保护接口、且本地存在 Token 时清理登录态；登录/注册与公开视频接口的 401 不触发登出。
- 需要新增公开接口时，必须同时修改后端 `SecurityConfig`，并同步更新本文档与前端鉴权白名单。
