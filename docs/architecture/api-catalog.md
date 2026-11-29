# API 设计索引

> 依据：当前 Controller 注解（逐条核对）+ Service 实现 + 前端调用位置。OpenAPI 运行时定义：`GET /v3/api-docs`（springdoc），Orval 由此生成 `frontend/src/api/generated/`。
> 统一契约：响应 `{code,message,data}`，`code=0` 成功；ID 为字符串；分页 `PageResult{list,page,size,total,hasMore}`；分页参数 `page≥1`、`size 1–50`（MyBatis-Plus maxLimit=50）。
> 鉴权列：公开 = 匿名可访问；JWT = 需 `Authorization: Bearer`；公开(可选JWT) = 匿名可访问，带 token 时计算个性化字段。
> 错误码：40001 参数 / 40003 敏感词 / 40101 未认证 / 40301 无权限 / 40401 不存在 / 40901 用户名冲突 / 40902 昵称冲突 / 40903 乐观锁冲突 / 40904 重复举报 / 42901 频控 / 50000 内部。

## 1. 认证与当前用户（F-03）

| 方法 | 路径 | 功能 | 鉴权 | 请求 | 返回 data | Controller → Service | 前端调用 |
|---|---|---|---|---|---|---|---|
| POST | `/api/auth/register` | 注册并签发 JWT | 公开 | `{username,password,nickname?}` | `AuthTokenVO{token,user}` | `AuthController.register` → `AuthServiceImpl.register` | `RegisterPage` |
| POST | `/api/auth/login` | 登录（失败统一 40101） | 公开 | `{username,password}` | `AuthTokenVO` | `AuthController.login` → `AuthServiceImpl.login` | `LoginPage` |
| GET | `/api/users/me` | 当前用户 | JWT | — | `UserVO` | `UserController` → `AuthServiceImpl.currentUser` | `AuthContext` 会话恢复 |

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
| GET | `/api/videos/{videoId}/comments` | 评论分页（倒序） | 公开 | `page,size` | `PageResult<CommentVO>` | `CommentController` → `CommentServiceImpl.pageComments` | `CommentSection` |
| POST | `/api/videos/{videoId}/comments` | 发表评论（1–500） | JWT | `{content}` | `CommentVO` | `CommentController` → `CommentServiceImpl.createComment` | `CommentSection` |
| DELETE | `/api/comments/{commentId}` | 删除本人评论 | JWT | — | `null` | `CommentController` → `CommentServiceImpl.deleteComment` | `CommentSection` |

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
| POST | `/api/danmaku/{danmakuId}/report` | 举报弹幕（重复 40904） | JWT | `{reason(1–100),description?(≤500)}` | `null` | `DanmakuController` → `VideoDanmakuServiceImpl.reportDanmaku` | **无 UI（P1）** |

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

注意：`GET /api/videos/**` 通配使 like/favorite/danmaku/processing-status 的 GET 公开；它们的 POST/DELETE 因方法不匹配而受保护。新增公开读端点必须显式加 matcher（F-04 曾修复全方法放行漏洞）。

前端 401 清理白名单（`lib/auth-state.ts`）：`/users/**` + 评论/上传/点赞/收藏写方法。**弹幕发送、历史上报 POST 不在白名单**（已知不一致，见阶段二/七/八技术债）。