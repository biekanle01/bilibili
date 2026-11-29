# 账号模块

## 1. 模块职责

账号模块负责用户身份、认证安全与公开资料：

- 注册、登录、Access Token + Refresh Token 双 Token 认证。
- 多设备登录会话、当前设备识别、退出指定/其他/全部设备。
- 服务端登出与 Access Token 黑名单。
- 修改密码、密码找回（一次性摘要凭证）。
- 个人资料查询、昵称修改、个人简介、头像上传、头像历史、头像 CDN 与审核。
- 用户角色与账号状态的读取、鉴权来源、公开个人主页聚合。

不包含：邮箱/手机号注册、第三方登录、完整 RBAC。

## 2. 技术选型

| 技术 | 用途 |
|---|---|
| Spring Security | 安全过滤链、BCrypt、角色授权 |
| jjwt 0.12.6 | HS256 Access Token 签发与解析 |
| SHA-256 + SecureRandom | Refresh Token / 密码重置凭证摘要与随机生成 |
| BCrypt | 密码哈希，成本因子可配置 |
| MyBatis-Plus | 会话、黑名单、重置凭证、头像历史与 `app_user` 读写 |
| MinIO + 可选 CDN | 头像对象存储与统一 URL 构造 |
| React Context + TanStack Query | 前端登录态与服务器数据缓存 |
| Axios Interceptor | 自动携带 Access Token、并发单次刷新与失败登出 |

## 3. 实现机制

### 3.1 双 Token

- Access Token：HS256 JWT，`sub = userId`，包含 `jti`（唯一标识）、`sid`（会话标识）、`typ = access`；默认有效期 900 秒。
- Refresh Token：256 位安全随机串，不是 JWT；服务端只保存 SHA-256 摘要，客户端通过 `HttpOnly + SameSite` Cookie 持有。
- 普通 API 只接受 `typ = access` 的 Token；旧版无 `typ/sid` 的 Token 会被拒绝，需要重新登录。
- 登录响应 `AuthTokenVO{token,accessToken,expiresIn,refreshExpiresIn,user}`，其中 `token` 与 `accessToken` 同值以兼容旧前端。

### 3.2 刷新与轮换

- `POST /api/auth/refresh` 读取 Refresh Cookie，按摘要匹配 `user_session`。
- 每次刷新生成新 Refresh Token：当前摘要移入 `previous_refresh_token_hash`，新摘要写入 `refresh_token_hash`。
- 旧 Refresh Token 再次出现时视为重放，撤销整个会话（`status = REVOKED`），返回 401。
- 会话过期、被撤销、用户被封禁或逻辑删除时拒绝刷新。
- 前端 Axios 采用单次刷新协调，多个并发 401 共享同一个刷新请求，避免同一 Refresh Token 被并发轮换。

### 3.3 请求认证

`JwtAuthenticationFilter` 依次执行：

1. 校验签名、签发方、有效期、`typ = access`、`jti` 与 `sid`。
2. 查询 `token_blacklist`（内存缓存 + 数据库），已撤销直接拒绝。
3. 校验 `user_session` 会话状态与过期时间（30 秒本地缓存，撤销时立即失效）。
4. 从 `app_user` 读取账号状态与角色，封禁用户拒绝认证。
5. 授予 `ROLE_USER`；`ADMIN` 追加 `ROLE_ADMIN`，`SUPER_ADMIN` 追加 `ROLE_ADMIN` 与 `ROLE_SUPER_ADMIN`。

Controller 通过 `Authentication.getName()` 获取 `userId`；当前会话标识从 `AuthenticatedSession` 详情读取，不接受客户端传入用户 ID。

### 3.4 多设备会话

- `user_session` 保存 `session_id`、Refresh 摘要、设备描述、IP、登录/活跃/过期时间与状态。
- `session_id` 是服务端权威设备身份；`User-Agent` 解析出的 OS/浏览器只作展示，可伪造，不能作为可信设备身份。
- 查询与撤销均以当前认证 `userId` 为边界，无法操作他人会话。
- 过期/已撤销超过 30 天的会话由定时任务清理，减少 IP 等数据留存。

### 3.5 登出与黑名单

- `POST /api/auth/logout`：将当前 Access Token 的 `jti` 写入 `token_blacklist`（带自然过期时间），撤销会话并清除 Refresh Cookie。
- 撤销会话后，即使 Access Token 签名有效，过滤器也会因会话无效而拒绝。
- 黑名单与过期会话由定时任务清理。
- 单实例内内存缓存保证撤销后立即生效；多实例部署存在最多 30 秒的会话缓存窗口，需要强一致时应共享会话状态。

### 3.6 修改密码

- `POST /api/users/me/password`，校验当前密码 + 新密码复杂度（8–32 位，含字母和数字）。
- 新密码 BCrypt 哈希保存；成功后撤销该用户全部会话（含当前设备的旧 Refresh Token），随后为当前设备重建会话并签发新 Token。
- 当前密码错误返回 400 / `40005`；不返回密码哈希等敏感信息。

### 3.7 密码找回

- `POST /api/auth/password-reset/request`：按用户名生成一次性凭证，服务端仅保存摘要、过期时间与使用时间。
- 无论账号是否存在都返回一致结果，避免账号枚举；请求按 IP 限流，单用户窗口内次数超限时静默跳过。
- `POST /api/auth/password-reset/confirm`：校验摘要、过期、未使用，条件更新 `used_at` 保证一次性；成功后重置密码并撤销全部会话。
- 凭证发送通过 `PasswordResetNotifier` 抽象；项目当前未接入邮件/短信渠道，默认实现明确返回 `deliveryAvailable=false`，不伪造发送成功、不记录明文凭证、不提供绕过验证的后门。

### 3.8 头像：存储、CDN、审核与历史

- 对象 Key 固定为 `avatars/{userId}/{UUID}.{ext}`，不可变，避免不同头像共用 URL 导致 CDN 串图。
- URL 统一由 `AvatarUrlResolver` 构造：配置 `app.avatar.cdn-base-url` 时使用 CDN 根地址，否则回退 MinIO 公开地址；业务代码不再自行拼接。
- 上传校验：大小、魔数、真实解码（JDK ImageIO）、尺寸范围，并重新编码 JPEG/PNG 去除元数据；WebP 无解码插件时校验魔数并交由审核兜底。
- 新头像先写入 `user_avatar_history`（`PENDING`），不会立即替换当前头像；原头像继续可用。
- 审核通过后才条件更新 `app_user.avatar_url`（乐观锁）并标记 `is_current`；审核拒绝不影响原头像。
- 审核服务通过 `AvatarReviewService` 抽象：`manual`（默认待审核）、`http`（外部服务，失败降级为 PENDING）、`approve-all`（显式开启，不推荐）。管理员可通过 `/api/admin/users/{userId}/avatar-history/{historyId}/review` 人工审核。
- 历史头像可查询、恢复（仅 APPROVED，遵循 `version` 乐观锁）、删除（当前头像不可删除）；超出 `app.avatar.max-history-records` 的旧记录与对象会被清理。

### 3.9 昵称规范化

- 展示值：trim 后 2–16 个 Unicode 码点，保留大小写。
- 唯一值 `nickname_normalized`：NFKC → 空白折叠 → 小写；重新计算码点长度，上限 64。
- `V25` 将 `nickname_normalized` 扩容为 `VARCHAR(128)`，容纳兼容字符 NFKC 展开结果；唯一索引规则与查询使用同一规范化函数。
- 注册、昵称修改、昵称可用性检查统一走 `ProfileValidation.requireValidNormalized`。
- 启动时 `NicknameNormalizationBackfill` 幂等回填历史数据；若规范化冲突或超长，保留 id 最小者，其余改为 `u{id}`，不删除用户数据。

### 3.10 XSS 与渲染安全

- 前端未使用 `dangerouslySetInnerHTML`；昵称、简介、评论、视频标题等均通过 React 默认文本转义渲染。
- 弹幕渲染仅用 `innerHTML = ''` 清空容器，不注入用户内容。
- 用户可控 URL 统一经 `lib/safe-url.ts` 协议白名单（仅 http/https 与站内相对路径），用于头像、封面等 `src`。
- 后端不对用户输入做 HTML 实体编码后入库，避免双重编码；存储原始文本，由渲染层转义。

## 4. 前后端职责

| 职责 | 前端 | 后端 |
|---|---|---|
| 登录/注册 | 表单校验、错误展示、回跳 | 唯一性、BCrypt、会话创建、双 Token |
| 登录态 | Access Token 仅内存；401 单次刷新并重试；刷新失败统一登出 | 会话/黑名单校验 |
| 会话管理 | `/settings/sessions` 展示与退出 | 本人会话查询/撤销 |
| 资料编辑 | 防抖、乐观锁冲突刷新、头像裁剪与上传 | 校验、唯一性、审核、历史、对象存储 |
| 账号安全 | 修改密码、密码找回、登录设备入口 | 密码策略、会话撤销、一次性凭证 |

## 5. 数据流

```mermaid
sequenceDiagram
    participant FE as 前端
    participant AC as AuthController
    participant SS as SessionTokenService
    participant DB as user_session / app_user
    participant JWT as JwtService

    FE->>AC: POST /api/auth/login
    AC->>DB: 查询用户并校验 BCrypt
    AC->>SS: create(userId, device)
    SS->>DB: 写入会话（仅 Refresh 摘要）
    AC->>JWT: generateAccessToken(userId, sessionId)
    JWT-->>FE: {token,user} + HttpOnly Refresh Cookie
    FE->>FE: Access Token 仅存内存
    FE->>AC: POST /api/auth/refresh（Cookie）
    AC->>SS: rotate(refresh)
    SS->>DB: 轮换摘要 / 检测重放
    AC-->>FE: 新 Access Token + 新 Cookie
```

## 6. 数据结构

主要表：`app_user`、`user_session`、`token_blacklist`、`password_reset_token`、`user_avatar_history`。完整字段见 [database.md](../database.md) §4.2、§4.18。

关键字段：

- `app_user.nickname_normalized`：NFKC 唯一化结果，`VARCHAR(128)`。
- `user_session.refresh_token_hash` / `previous_refresh_token_hash`：Refresh Token 摘要与重放检测。
- `token_blacklist.jti`：已撤销 Access Token。
- `password_reset_token.token_hash` / `used_at`：一次性重置凭证。
- `user_avatar_history.review_status` / `is_current`：审核状态与当前头像标记。

## 7. API 接口

| 方法 | 路径 | 鉴权 |
|---|---|---|
| POST | `/api/auth/register` | 公开 |
| POST | `/api/auth/login` | 公开 |
| POST | `/api/auth/refresh` | 公开（HttpOnly Cookie） |
| POST | `/api/auth/logout` | 公开（可选 Bearer） |
| POST | `/api/auth/password-reset/request` | 公开 |
| POST | `/api/auth/password-reset/confirm` | 公开 |
| GET | `/api/users/me` | JWT |
| GET/PATCH | `/api/users/me/profile` | JWT |
| GET | `/api/users/me/nickname-availability` | JWT |
| POST | `/api/users/me/avatar` | JWT |
| GET | `/api/users/me/avatar-history` | JWT |
| POST | `/api/users/me/avatar-history/{historyId}/restore` | JWT |
| DELETE | `/api/users/me/avatar-history/{historyId}` | JWT |
| POST | `/api/users/me/password` | JWT |
| GET | `/api/users/me/sessions` | JWT |
| DELETE | `/api/users/me/sessions/current`、`/others`、`/all`、`/{sessionId}` | JWT |
| GET | `/api/admin/users/{userId}/avatar-history` | ADMIN |
| PUT | `/api/admin/users/{userId}/avatar-history/{historyId}/review` | ADMIN |

完整说明见 [api.md](../api.md) §3.1、§3.2、§3.2.1。

## 8. 配置项

| 配置 | 环境变量 | 说明 |
|---|---|---|
| `app.jwt.secret` | `JWT_SECRET` | 提供仅用于本地开发的默认值（≥32 字节）；**生产必须显式注入 `JWT_SECRET` 覆盖**，不得依赖默认值 |
| `app.jwt.expire-seconds` | `JWT_EXPIRE_SECONDS` | Access Token 有效期，默认 900 |
| `app.jwt.refresh-expire-seconds` | `JWT_REFRESH_EXPIRE_SECONDS` | Refresh Token 有效期，默认 1209600（14 天） |
| `app.auth.cookie.secure` | `AUTH_COOKIE_SECURE` | 生产 HTTPS 必须为 true |
| `app.auth.cookie.same-site` | `AUTH_COOKIE_SAME_SITE` | 默认 `Lax` |
| `app.password-reset.*` | `PASSWORD_RESET_*` | 凭证 TTL、限流窗口与次数、是否已接入发送渠道 |
| `app.avatar.cdn-base-url` | `AVATAR_CDN_BASE_URL` | 头像 CDN 根地址；为空回退 MinIO |
| `app.avatar.review-mode` | `AVATAR_REVIEW_MODE` | `manual`（默认）/`http`/`approve-all` |
| `app.avatar.review-endpoint` | `AVATAR_REVIEW_ENDPOINT` | 外部审核服务地址 |
| `app.avatar.max-history-records` | `AVATAR_MAX_HISTORY_RECORDS` | 头像历史配额，默认 20 |

## 9. 代码入口

| 层 | 文件 |
|---|---|
| Controller | `controller/AuthController.java`、`SessionController.java`、`PasswordController.java`、`PasswordResetController.java`、`ProfileController.java`、`AvatarHistoryController.java`、`AdminAvatarReviewController.java`、`UserController.java` |
| Service | `service/AuthService.java`、`SessionService.java`、`PasswordService.java`、`ProfileService.java`、`AvatarHistoryService.java`、`AvatarReviewService.java` 及 `service/impl/` |
| 安全 | `security/JwtService.java`、`SessionTokenService.java`、`SessionValidator.java`、`TokenBlacklistService.java`、`AuthCookieService.java`、`ClientInfoResolver.java`、`JwtAuthenticationFilter.java` |
| 配置 | `config/SecurityConfig.java`、`config/AvatarProperties.java`、`security/AuthCookieProperties.java`、`security/PasswordResetProperties.java`、`config/NicknameNormalizationBackfill.java` |
| 数据 | `entity/User*.java`、`entity/TokenBlacklistEntry.java`、`entity/PasswordResetToken.java`、`mapper/` |
| 公共校验 | `common/ProfileValidation.java`、`common/PasswordPolicy.java`、`common/ImageTypeDetector.java`、`common/ImageSanitizer.java` |
| 前端页面 | `pages/LoginPage.tsx`、`ProfilePage.tsx`、`SessionsPage.tsx`、`PasswordResetPage.tsx`、`SpacePage.tsx` |
| 前端认证 | `contexts/AuthContext.tsx`、`lib/auth-token.ts`、`lib/axios.ts`、`lib/refresh-coordinator.ts`、`lib/account-api.ts`、`lib/safe-url.ts` |

## 10. 当前限制

- 密码找回默认未接入邮件/短信渠道，`deliveryAvailable=false`；接入需实现 `PasswordResetNotifier`。
- 头像审核默认人工；WebP 无法用 JDK ImageIO 解码，仅能校验魔数并依赖审核服务。
- 会话缓存为进程内缓存，多实例部署撤销存在最多 30 秒窗口。
- CDN 仅提供统一 URL 规则与不可变 Key；如供应商需要主动刷新缓存，应另行接入。
- 管理员人工审核入口为 API，管理后台页面未单独建设。

## 11. 改造注意事项

- 修改认证会影响 `security/`、`SecurityConfig`、前端 `lib/axios.ts`、`auth-token.ts`、`AuthContext.tsx` 及所有模块的 `userId` 获取方式。
- 修改昵称规范化必须同步 `ProfileValidation`、前端 `profile-validation.ts`、`uk_user_nickname_normalized` 与回填逻辑；不要修改已应用迁移。
- 修改头像存储需同步 `StorageService`、`AvatarUrlResolver`、对象 Key 约定、历史清理与前端裁剪上传。
