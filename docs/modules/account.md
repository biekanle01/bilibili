# 账号模块

## 1. 模块职责

账号模块负责用户身份与公开资料：

- 用户注册、登录与 JWT 签发。
- 当前用户信息读取与会话恢复。
- 个人资料查询、昵称修改、个人简介编辑、昵称可用性检查、头像上传。
- 用户角色（`USER` / `ADMIN`）的读取与鉴权来源。
- 公开个人主页聚合（资料、投稿数、关注数、粉丝数、是否已关注）。

不包含：密码找回、修改密码、邮箱/手机号注册、第三方登录、完整 RBAC。

## 2. 技术选型

| 技术 | 用途 |
|---|---|
| Spring Security | 安全过滤链、BCrypt、角色授权 |
| jjwt 0.12.6 | HS256 JWT 签发与解析 |
| BCrypt | 密码哈希，成本因子可配置 |
| MyBatis-Plus | `app_user` 读写与乐观锁 |
| MinIO | 头像对象存储 |
| React Context | 前端登录态管理 |
| TanStack Query | 当前用户/资料查询 |

## 3. 实现机制

### 3.1 注册与登录

- 注册：校验用户名（4–20 位、字母开头、字母/数字/下划线）、密码（8–32 位、至少字母和数字）、昵称；密码 BCrypt 哈希后写入 `app_user`；注册固定写入 `role = USER`。
- 登录：按 `username_normalized` 查询用户，BCrypt 校验密码；用户不存在与密码错误统一返回 401 / `40101`。
- 成功返回 `AuthTokenVO{token,user}`。
- JWT：HS256，`sub = userId`，`iss` 可配置，默认有效期 86400 秒；无刷新 Token、无黑名单。

### 3.2 请求认证

- `JwtAuthenticationFilter` 从 `Authorization: Bearer` 解析 Token。
- 校验签名、签发方、过期时间后得到 `userId`，查询 `app_user`。
- 授予 `ROLE_USER`；`role = ADMIN` 时额外授予 `ROLE_ADMIN`。
- 用户不存在或已逻辑删除时不建立认证。
- Controller 通过 `Authentication.getName()` 获取 `userId`，不接受客户端传入用户 ID。

### 3.3 个人资料

- 昵称：2–16 个 Unicode 码点，NFKC + 小写 + 空白折叠后写入 `nickname_normalized`，唯一索引保证不重复；敏感词由 `SensitiveWordChecker` 校验。
- 昵称、个人简介与头像都使用 `app_user.version` 乐观锁；并发修改返回 409 / `40903`。
- 个人简介：trim 后最多 200 个 Unicode 码点，空字符串表示清空；复用 `PATCH /api/users/me/profile`，`bio` 缺省表示不修改。
- 头像：multipart 上传，按文件魔数校验 JPG/PNG/WebP，默认上限 5MB；对象键 `avatars/{userId}/{UUID}.{ext}`；成功后尽力删除旧头像。
- 头像存储失败不影响既有头像；版本冲突时删除新上传对象。

### 3.4 公开个人主页

- `UserSpaceServiceImpl` 聚合用户公开资料、注册时间、投稿数、关注数、粉丝数、访问者是否已关注、是否本人。
- 投稿数只统计 `COMPLETED` 且未删除的视频。
- 主页与投稿列表允许匿名访问；可选 JWT 用于计算 `followed`。
- 关注关系本身的实现在[互动模块](./interaction.md)。

## 4. 前后端职责

| 职责 | 前端 | 后端 |
|---|---|---|
| 注册/登录表单 | 校验、提交、错误展示、登录后回跳 | 唯一性校验、密码哈希、JWT 签发 |
| 登录态 | `localStorage` 保存 Token，刷新时调用 `/api/users/me` 恢复 | 无状态认证，不保存会话 |
| 资料编辑 | 防抖、乐观锁冲突处理、头像裁剪与上传进度 | 参数校验、唯一性、敏感词、乐观锁、对象存储 |
| 个人主页 | 展示资料与统计、关注入口、投稿列表 | 聚合查询、用户存在性校验 |

## 5. 数据流

```mermaid
sequenceDiagram
    participant FE as 前端
    participant AC as AuthController
    participant AS as AuthServiceImpl
    participant DB as app_user
    participant JWT as JwtService

    FE->>AC: POST /api/auth/register 或 /login
    AC->>AS: register/login
    AS->>DB: 查询/写入用户
    AS->>JWT: generateToken(userId)
    JWT-->>FE: {token, user}
    FE->>FE: localStorage 保存 token
    FE->>FE: 后续请求附带 Bearer Token
```

## 6. 数据结构

主要表：`app_user`。完整字段与索引见 [database.md](../database.md)。

关键字段：

- `username_normalized`：大小写不敏感唯一登录名。
- `nickname_normalized`：昵称唯一性依据。
- `password_hash`：BCrypt。
- `avatar_url`、`bio`、`role`、`version`。
- `is_deleted`：逻辑删除，注销后不可登录。

## 7. API 接口

| 方法 | 路径 | 鉴权 |
|---|---|---|
| POST | `/api/auth/register` | 公开 |
| POST | `/api/auth/login` | 公开 |
| GET | `/api/users/me` | JWT |
| GET | `/api/users/me/profile` | JWT |
| PATCH | `/api/users/me/profile` | JWT |
| GET | `/api/users/me/nickname-availability` | JWT |
| POST | `/api/users/me/avatar` | JWT |
| GET | `/api/users/{userId}/space` | 公开（可选 JWT） |

完整说明见 [api.md](../api.md) §3.1、§3.2、§3.9。

## 8. 代码入口

| 层 | 文件 |
|---|---|
| Controller | `backend/src/main/java/com/example/backend/controller/AuthController.java`、`UserController.java`、`ProfileController.java`、`UserSpaceController.java` |
| Service | `service/AuthService.java`、`service/ProfileService.java`、`service/UserSpaceService.java` 及 `service/impl/` |
| 安全 | `security/JwtService.java`、`JwtProperties.java`、`JwtAuthenticationFilter.java`、`SecurityProperties.java`、`RestAuthenticationEntryPoint.java`、`RestAccessDeniedHandler.java` |
| 配置 | `config/SecurityConfig.java`、`config/OpenApiConfig.java` |
| 数据 | `entity/User.java`、`mapper/UserMapper.java` |
| 公共校验 | `common/ProfileValidation.java`、`common/SensitiveWordChecker.java`、`common/ImageTypeDetector.java` |
| 前端页面 | `frontend/src/pages/LoginPage.tsx`、`ProfilePage.tsx`、`SpacePage.tsx` |
| 前端登录态 | `frontend/src/contexts/AuthContext.tsx`、`lib/auth-token.ts`、`auth-state.ts`、`auth-redirect.ts`、`auth-validation.ts` |
| 前端资料 | `frontend/src/components/profile/AvatarCard.tsx`、`AvatarCropDialog.tsx`、`NicknameField.tsx`、`BioField.tsx`、`lib/profile-validation.ts`、`profile-bio.ts`、`profile-upload.ts`、`profile-state.ts` |
| 前端用户展示 | `frontend/src/components/user/UserAvatar.tsx` |

## 9. 模块依赖

- 被所有需要登录的模块依赖：JWT 用户身份是写操作与所有权校验的唯一来源。
- 依赖 MinIO：头像上传。
- 个人主页依赖视频模块的投稿归属与 `COMPLETED` 可见性，依赖互动模块的关注关系。
- 管理员能力依赖本模块的 `app_user.role`，见[内容治理模块](./moderation.md)。

## 10. 当前限制

- 无刷新 Token、多设备会话、服务端登出、Token 黑名单。
- 无密码找回、修改密码、邮箱/手机号、验证码、第三方登录。
- 无头像历史、头像 CDN、头像内容审核。
- Token 保存在 `localStorage`，存在 XSS 窃取风险。
- `application.yaml` 提供了本地 JWT 回退密钥；未注入 `JWT_SECRET` 时应用仍可启动，生产环境必须显式覆盖。
- 昵称 NFKC 规范化后可能超过 `VARCHAR(20)`，属于潜在边界问题。

## 11. 改造注意事项

- 更换认证方案会影响 `security/`、`SecurityConfig`、前端 `lib/axios.ts`、`auth-token.ts`、`auth-state.ts` 以及所有模块的 `userId` 获取方式。
- 修改角色模型会影响 `JwtAuthenticationFilter`、`SecurityConfig` 的 `/api/admin/**` matcher 与前端路由守卫。
- 修改昵称/用户名规范化规则需同步 `app_user` 唯一索引、`V6` 回填逻辑与前端校验；不要直接修改已应用迁移。
- 修改头像存储需同步 `StorageService`、对象键约定、旧头像清理与前端裁剪上传逻辑。
