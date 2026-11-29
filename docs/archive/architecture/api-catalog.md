# API 设计索引

> 依据：当前 Controller 注解（逐条核对）+ Service 实现 + 前端调用位置。OpenAPI 运行时定义：`GET /v3/api-docs`（springdoc），Orval 由此生成 `frontend/src/api/generated/`。
> 统一契约：响应 `{code,message,data}`，`code=0` 成功；ID 为字符串；分页 `PageResult{list,page,size,total,hasMore}`；分页参数 `page≥1`、`size 1–50`（MyBatis-Plus maxLimit=50）。
> 鉴权列：公开 = 匿名可访问；JWT = 需 `Authorization: Bearer`；公开(可选JWT) = 匿名可访问，带 token 时计算个性化字段。
> 错误码：40001 参数 / 40003 敏感词 / 40101 未认证 / 40301 无权限 / 40401 不存在 / 40901 用户名冲突 / 40902 昵称冲突 / 40903 乐观锁冲突 / 40904 重复举报 / 40905 举报已完成审核 / 42901 频控 / 50000 内部。

## 1. 认证与当前用户（F-03）

| 方法 | 路径 | 功能 | 鉴权 | 请求 | 返回 data | Controller → Service | 前端调用 |
|---|---|---|---|---|---|---|---|
| POST | `/api/auth/register` | 注册并签发 JWT | 公开 | `{username,password,nickname?}` | `AuthTokenVO{token,user}` | `AuthController.register` → `AuthServiceImpl.register` | `RegisterPage` |
| POST | `/api/auth/login` | 登录（失败统一 40101） | 公开 | `{username,password}` | `AuthTokenVO` | `AuthController.login` → `AuthServiceImpl.login` | `LoginPage` |
| GET | `/api/users/me` | 当前用户 | JWT | — | `UserVO`（含 `role`：USER/ADMIN） | `UserController` → `AuthServiceImpl.currentUser` | `AuthContext` 会话恢复 |

## 2. 个人资料（F-06）

| 方法 | 路径 | 功能 | 鉴权 | 请求 | 返回 data | Controller → Service | 前端调用 |
|---|---|---|---|---|---|---|---|
| GET | `/api/users/me/profile` | 资料详情 | JWT | — | `UserProfileVO`（含 version） | `ProfileController.getProfile` → `ProfileServiceImpl.getProfile` | `ProfilePage` |
| PATCH | `/api/users/me/profile` | 改昵称（乐观锁，冲突 40903） | JWT | `{nickname,version}` | `UserProfileVO` | `ProfileController` → `ProfileServiceImpl.updateNickname` | `ProfilePage` 防抖保存 |
| GET | `/api/users/me/nickname-availability` | 昵称可用性 | JWT | `?nickname=` | `{available,reason:TAKEN/SENSITIVE/INVALID_FORMAT}` | `ProfileController` → `ProfileServiceImpl.checkNicknameAvailability` | `ProfilePage` 预检 |
| POST | `/api/users/me/avatar` | 头像上传（JPG/PNG/WebP≤5MB） | JWT | multipart `file`,`version?` | `AvatarUploadVO` | `ProfileController` → `ProfileServiceImpl.uploadAvatar` | `AvatarCropDialog` |

## 3. 视频浏览与播放（F-01/F-09/F-11）

| 方法 | 路径 | 功能 | 鉴权 | 请求 | 返回 data | Controller → Service | 前端调用 |
|---|---|---|---|---|---|---|---|
| GET | `/api/videos` | 列表/搜索/分类/排序 | 公开 | `page,size,keyword?,categoryId?,sort?(recommend/most_played)` | `PageResult<VideoListItemVO>` | `VideoController` → `VideoServiceImpl.pageVideos` → `VideoMapper.searchVideos` | `HomePage`、`SearchPage` |
| GET | `/api/videos/{id}` | 详情 | 公开 | — | `VideoDetailVO`（含 userId/videoUrl/处理状态） | `VideoController` → `VideoServiceImpl.getVideoDetail` | `VideoDetailPage` |
| POST | `/api/videos/{id}/play` | 播放量自增（仅 COMPLETED） | 公开 | — | `{playCount}` | `VideoController` → `VideoServiceImpl.incrementPlayCount` | `VideoDetailPage`（onceGuard） |
| GET | `/api/videos/{id}/processing-status` | 处理状态 | 公开 | — | `VideoProcessingStatusVO` | `VideoController` → `VideoServiceImpl.getProcessingStatus` | `VideoDetailPage` 轮询 |
| GET | `/api/video-categories` | 分类字典 | 公开 | — | `List<VideoCategoryVO>` | `VideoCategoryController` → `VideoCategoryServiceImpl.listCategories` | `HomePage` 导航、`SearchPage`、`UploadPage` |

## 4. 评论（F-04）

| 方法 | 路径 | 功能 | 鉴权 | 请求 | 返回 data | Controller → Service | 前端调用 |
|---|---|---|---|---|---|---|---|
| GET | `/api/videos/{videoId}/comments` | 评论分页（倒序，平铺含回复） | 公开 | `page,size` | `PageResult<CommentVO>`（含 `parentId`/`parentNickname`） | `CommentController` → `CommentServiceImpl.pageComments` | `CommentSection` |
| POST | `/api/videos/{videoId}/comments` | 发表评论/回复（1–500） | JWT | `{content,parentId?}` | `CommentVO` | `CommentController` → `CommentServiceImpl.createComment` | `CommentSection` |
| DELETE | `/api/comments/{commentId}` | 删除本人评论 | JWT | — | `null` | `CommentController` → `CommentServiceImpl.deleteComment` | `CommentSection` |

`parentId` 可选且为正整数：为空表示顶层评论；非空表示回复指定评论，父评论不存在或跨视频返回 40001。创建评论会按 F-17 规则在事务提交后发布通知。

## 5. 点赞（F-07）

| 方法 | 路径 | 功能 | 鉴权 | 请求 | 返回 data | Controller → Service | 前端调用 |
|---|---|---|---|---|---|---|---|
| GET | `/api/videos/{videoId}/like` | 点赞状态+计数 | 公开(可选JWT) | — | `LikeStatusVO{liked,likeCount}` | `LikeController` → `VideoLikeServiceImpl.getStatus` | `VideoDetailPage` |
| POST | `/api/videos/{videoId}/like` | 点赞（幂等） | JWT | — | `LikeStatusVO` | `LikeController` → `VideoLikeServiceImpl.like` | `VideoDetailPage` |
| DELETE | `/api/videos/{videoId}/like` | 取消点赞 | JWT | — | `LikeStatusVO` | `LikeController` → `VideoLikeServiceImpl.unlike` | `VideoDetailPage` |

## 6. 收藏（F-08）

| 方法 | 路径 | 功能 | 鉴权 | 请求 | 返回 data | Controller → Service | 前端调用 |
|---|---|---|---|---|---|---|---|
| GET | `/api/videos/{videoId}/favorite` | 收藏状态+计数 | 公开(可选JWT) | — | `FavoriteStatusVO` | `FavoriteController` → `VideoFavoriteServiceImpl.getStatus` | `VideoDetailPage` |
| POST | `/api/videos/{videoId}/favorite` | 收藏（幂等） | JWT | — | `FavoriteStatusVO` | `FavoriteController` → `VideoFavoriteServiceImpl.favorite` | `VideoDetailPage` |
| DELETE | `/api/videos/{videoId}/favorite` | 取消收藏 | JWT | — | `FavoriteStatusVO` | `FavoriteController` → `VideoFavoriteServiceImpl.unfavorite` | `VideoDetailPage` |
| GET | `/api/users/me/favorites` | 我的收藏分页 | JWT | `page,size` | `PageResult<VideoListItemVO>` | `FavoriteController` → `VideoFavoriteServiceImpl.pageFavorites` | `FavoritesPage` |

## 7. 视频上传（F-10）

| 方法 | 路径 | 功能 | 鉴权 | 请求 | 返回 data | Controller → Service | 前端调用 |
|---|---|---|---|---|---|---|---|
| POST | `/api/videos/upload/init` | 申请预签名直传凭证 | JWT | `{filename,contentType,fileSize}` | `UploadInitVO{uploadId,uploadUrl,objectKey,expiresAt}` | `VideoUploadController` → `VideoUploadTaskServiceImpl.initUpload` | `UploadPage` |
| POST | `/api/videos/upload/complete` | 确认上传并发布 | JWT | `{uploadId,title,description?,categoryId}` | `UploadCompleteVO{videoId}` | `VideoUploadController` → `VideoUploadTaskServiceImpl.completeUpload` | `UploadPage` |
| DELETE | `/api/videos/upload/{uploadId}` | 取消上传任务 | JWT | — | `null` | `VideoUploadController` → `VideoUploadTaskServiceImpl.cancelUpload` | `UploadPage` |

> 文件本体由前端 XHR **PUT 到预签名 URL 直传 MinIO**，不经后端 API。

## 8. 弹幕（F-13）

| 方法 | 路径 | 功能 | 鉴权 | 请求 | 返回 data | Controller → Service | 前端调用 |
|---|---|---|---|---|---|---|---|
| GET | `/api/videos/{videoId}/danmaku` | 时间窗弹幕 | 公开 | `fromMs?,toMs?(窗口≤60s),limit?(≤500)` | `DanmakuSegmentVO{fromMs,toMs,hasMore,list}` | `DanmakuController` → `VideoDanmakuServiceImpl.pageDanmaku` | `useDanmakuData` |
| POST | `/api/videos/{videoId}/danmaku` | 发送弹幕（频控/敏感词） | JWT | `{content,timeOffsetMs,type,color,fontSize}` | `DanmakuVO` | `DanmakuController` → `VideoDanmakuServiceImpl.createDanmaku` | `DanmakuComposer` |
| DELETE | `/api/danmaku/{danmakuId}` | 删除本人弹幕 | JWT | — | `null` | `DanmakuController` → `VideoDanmakuServiceImpl.deleteDanmaku` | `DanmakuControls` |
| POST | `/api/danmaku/{danmakuId}/report` | 举报弹幕（重复 40904） | JWT | `{reason(1–100),description?(≤500)}` | `null` | `DanmakuController` → `VideoDanmakuServiceImpl.reportDanmaku` | **无 UI**（`useDanmakuData` 暴露 `reportDanmaku`，无组件调用） |

> 举报记录由 F-18 的管理员审核接口处理，见 §15。

## 9. 观看历史（F-14）

| 方法 | 路径 | 功能 | 鉴权 | 请求 | 返回 data | Controller → Service | 前端调用 |
|---|---|---|---|---|---|---|---|
| POST | `/api/videos/{videoId}/history` | 上报/更新进度 | JWT | `{progressSeconds,durationSeconds}` | `null` | `WatchHistoryController` → `VideoWatchHistoryServiceImpl.saveProgress` | `useWatchHistorySync` |
| GET | `/api/users/me/history` | 历史分页 | JWT | `page,size` | `PageResult<WatchHistoryItemVO>` | `WatchHistoryController` → `VideoWatchHistoryServiceImpl.pageHistory` | `HistoryPage` |
| GET | `/api/users/me/history/{videoId}` | 单条续播查询 | JWT | — | `WatchHistoryItemVO` | `WatchHistoryController` → `VideoWatchHistoryServiceImpl.getHistory` | `useWatchHistorySync` |
| DELETE | `/api/users/me/history/{videoId}` | 删除单条 | JWT | — | `null` | `WatchHistoryController` → `VideoWatchHistoryServiceImpl.deleteHistory` | `HistoryPage` |
| DELETE | `/api/users/me/history` | 清空历史 | JWT | — | `null` | `WatchHistoryController` → `VideoWatchHistoryServiceImpl.clearHistory` | `HistoryPage` |

## 10. 个人主页与关注（F-15）

| 方法 | 路径 | 功能 | 鉴权 | 请求 | 返回 data | Controller → Service | 前端调用 |
|---|---|---|---|---|---|---|---|
| GET | `/api/users/{userId}/space` | 主页聚合 | 公开(可选JWT) | — | `SpaceProfileVO{id,nickname,avatarUrl,bio,createdAt,videoCount,followingCount,followerCount,followed,self}` | `UserSpaceController` → `UserSpaceServiceImpl.getSpaceProfile` | `SpacePage` |
| GET | `/api/users/{userId}/videos` | 投稿分页（COMPLETED，时间倒序） | 公开 | `page,size` | `PageResult<VideoListItemVO>` | `UserSpaceController` → `UserSpaceServiceImpl.pageUserVideos` | `SpacePage` |
| POST | `/api/users/{userId}/follow` | 关注（幂等，禁自关注） | JWT | — | `null` | `UserFollowController` → `UserFollowServiceImpl.follow` | `SpacePage`、`UserRelationsPage` |
| DELETE | `/api/users/{userId}/follow` | 取消关注 | JWT | — | `null` | `UserFollowController` → `UserFollowServiceImpl.unfollow` | 同上 |
| GET | `/api/users/me/following` | 我的关注分页 | JWT | `page,size` | `PageResult<UserSummaryVO>` | `UserFollowController` → `UserFollowServiceImpl.pageFollowing` | `UserRelationsPage` |
| GET | `/api/users/me/followers` | 我的粉丝分页 | JWT | `page,size` | `PageResult<UserSummaryVO>` | `UserFollowController` → `UserFollowServiceImpl.pageFollowers` | `UserRelationsPage` |

## 11. 文档与工具

| 方法 | 路径 | 功能 | 鉴权 | 说明 |
|---|---|---|---|---|
| GET | `/v3/api-docs/**` | OpenAPI 定义 | 公开 | Orval 生成源（`npm run api:generate`） |
| GET | `/swagger-ui/**`、`/swagger-ui.html` | API 文档 UI | 公开 | springdoc |

## 12. 鉴权边界说明（SecurityConfig）

公开 matcher：`OPTIONS /**`；`/api/auth/register|login`；`GET /api/videos/**`；`GET /api/video-categories`；`GET /api/users/*/space`、`GET /api/users/*/videos`；`POST /api/videos/*/play`；OpenAPI/error。**其余全部 authenticated**。

管理员边界：`/api/admin/**` 使用 `hasRole("ADMIN")`（F-18），位于 `OPTIONS /**` 放行之后、其他鉴权规则之前（与公开路径无交集，顺序不影响结果）；JWT 只携带 `userId`，`JwtAuthenticationFilter` 每次请求按 `app_user.role` 授予 `ROLE_USER`，`ADMIN` 额外授予 `ROLE_ADMIN`。未登录 401 / `40101`，已登录非管理员 403 / `40301`。新增管理端点放在 `/api/admin/**` 下即自动受保护。

注意：`GET /api/videos/**` 通配使 like/favorite/danmaku/processing-status 的 GET 公开；它们的 POST/DELETE 因方法不匹配而受保护。新增公开读端点必须显式加 matcher（F-04 曾修复全方法放行漏洞）。

前端 401 清理白名单（`lib/auth-state.ts`）：`/users/**`、`/notifications/**`（F-17 新增）、非 GET 的 `/comments/**`、`/videos/upload/**`、`/videos/*/like`、`/videos/*/favorite`、`/videos/*/comments`。**弹幕发送、历史上报 POST 不在白名单**（已知不一致，见阶段二/七/八技术债）。

## 13. 个人投稿管理（F-16）

> 为保持 §12「鉴权边界」锚点不变，F-16/F-17/F-18 的端点表附在 §12 之后；并非安全边界定义顺序。

| 方法 | 路径 | 功能 | 鉴权 | 请求 | 返回 data | Controller → Service | 前端调用 |
|---|---|---|---|---|---|---|---|
| GET | `/api/users/me/submissions` | 我的投稿分页（含未完成投稿） | JWT | `page,size?,status?,keyword?`（`size` 默认 10、上限 50；`status` PENDING/PROCESSING/COMPLETED/FAILED；`keyword` 仅匹配标题，≤100） | `PageResult<VideoManagementVO>` | `SubmissionController.listMySubmissions` → `VideoManagementServiceImpl.pageMyVideos` → `VideoMapper.selectManagedVideos` | `MySubmissionsPage` |
| PUT | `/api/videos/{videoId}` | 编辑本人投稿（标题/简介/分类） | JWT | `{title(≤120),description?(≤2000),categoryId}` | `VideoManagementVO` | `SubmissionController.updateMyVideo` → `VideoManagementServiceImpl.updateVideo` | `MySubmissionsPage` 编辑 Dialog |
| DELETE | `/api/videos/{videoId}` | 删除本人投稿（逻辑删除+清理独占媒体） | JWT | — | `null` | `SubmissionController.deleteMyVideo` → `VideoManagementServiceImpl.deleteVideo` | `MySubmissionsPage` 二次确认 |

规则：所有权按 `video.user_id` 校验，他人投稿 403 / `40301`，不存在或已删除 404 / `40401`；`PROCESSING` 状态拒绝编辑 400 / `40001`；标题或简介命中敏感词 400 / `40003`；分类必须存在。`VideoManagementVO` 字段：`id`、`title`、`description`、`coverUrl`、`durationSec`、`playCount`、`likeCount`、`categoryId`、`processingStatus`、`processingError`、`createdAt`。

注意：`PUT/DELETE /api/videos/{videoId}` 与同路径的 GET 详情共用 URI，鉴权按 HTTP 方法区分（GET 公开、写方法需 JWT）。

## 14. 站内通知（F-17）

| 方法 | 路径 | 功能 | 鉴权 | 请求 | 返回 data | Controller → Service | 前端调用 |
|---|---|---|---|---|---|---|---|
| GET | `/api/notifications` | 当前用户通知分页 | JWT | `page,size`（默认 20，1–50） | `PageResult<NotificationVO>` | `NotificationController.listNotifications` → `NotificationServiceImpl.pageNotifications` → `UserNotificationMapper.selectPageByRecipient` | `NotificationsPage` |
| GET | `/api/notifications/unread-count` | 当前用户未读数 | JWT | — | `UnreadCountVO{unreadCount}` | `NotificationController.getUnreadCount` → `NotificationServiceImpl.countUnread` | `NotificationBell`（60s 轮询） |
| PUT | `/api/notifications/{notificationId}/read` | 单条已读 | JWT | — | `null` | `NotificationController.markRead` → `NotificationServiceImpl.markRead` | `NotificationsPage` |
| PUT | `/api/notifications/read-all` | 全部已读 | JWT | — | `null` | `NotificationController.markAllRead` → `NotificationServiceImpl.markAllRead` | `NotificationsPage` |

`NotificationVO` 字段：`id`、`type`（VIDEO_LIKE/VIDEO_COMMENT/COMMENT_REPLY/USER_FOLLOW）、`targetType`（VIDEO/COMMENT/USER）、`targetId`、`videoId`、`senderId`、`senderNickname`、`senderAvatarUrl`、`content`、`read`、`createdAt`。错误：他人通知 403 / `40301`，通知不存在 404 / `40401`，分页参数越界 400 / `40001`。

相关变更：`POST /api/videos/{videoId}/comments` 增加可选 `parentId`（§4）；`UserVO` 增加 `role`（§1）。通知由点赞/评论/关注业务在事务提交后创建，详见 [阶段十](./phases/phase-10-notification.md)。

## 15. 管理员弹幕举报审核（F-18）

| 方法 | 路径 | 功能 | 鉴权 | 请求 | 返回 data | Controller → Service | 前端调用 |
|---|---|---|---|---|---|---|---|
| GET | `/api/admin/danmaku-reports` | 举报分页 | ROLE_ADMIN | `page,size`（默认 20，1–50）、`status?`（PENDING/APPROVED/REJECTED）、`reason?`（≤100，精确匹配）、`keyword?`（≤100，匹配弹幕内容/视频标题/举报人昵称） | `PageResult<AdminDanmakuReportVO>` | `AdminDanmakuReportController.listReports` → `AdminDanmakuReportServiceImpl.pageReports` → `VideoDanmakuReportMapper.selectReportPage` | `AdminDanmakuReportsPage` |
| GET | `/api/admin/danmaku-reports/{id}` | 举报详情 | ROLE_ADMIN | — | `AdminDanmakuReportVO` | `AdminDanmakuReportController.getReport` → `AdminDanmakuReportServiceImpl.getReport` | `AdminDanmakuReportDetailPage` |
| PUT | `/api/admin/danmaku-reports/{id}/review` | 审核举报 | ROLE_ADMIN | `{result:APPROVED\|REJECTED,note?(≤500)}` | `AdminDanmakuReportVO`（审核后） | `AdminDanmakuReportController.reviewReport` → `AdminDanmakuReportServiceImpl.review` | `AdminDanmakuReportDetailPage` 二次确认 |

`AdminDanmakuReportVO` 字段：`id`、`danmakuId`、`reporterUserId`、`reporterNickname`、`reporterAvatarUrl`、`danmakuContent`、`danmakuAuthorId`、`danmakuDeleted`、`videoId`、`videoTitle`、`videoCoverUrl`、`reason`、`description`、`status`、`createdAt`、`reviewerUserId`、`reviewerNickname`、`reviewedAt`、`reviewNote`。

错误与并发：不存在 404 / `40401`；已审核或条件更新影响 0 行 409 / `40905`；请求体 `result` 非法或 `note` 超长 400 / `40001`。审核人取自 JWT，`APPROVED` 在同一事务内逻辑删除弹幕，`REJECTED` 保留。鉴权与角色来源见 §12。