# 阶段二：账号体系与个人资料（F-03、F-06）

> 信息源标注：【原始设计】= Git 历史 PRD 可证；【实际实现】= 当前代码；【事后分析】= 推断。
> F-03 有完整原始 PRD（v2.1，已确认决策记录）；**F-06 原始设计资料缺失，根据当前代码反向还原**。
> 时间顺序说明：F-04 评论（01:02）实际提交于 F-03（00:11）与 F-06（01:28）之间；本阶段按业务域分组，不按提交时序。

## 1. 阶段基本信息

| 项目 | 内容 |
|---|---|
| 阶段编号 | 阶段二 |
| 阶段名称 | 账号体系与个人资料 |
| 涉及功能 | F-03（登录注册与身份认证）、F-06（个人资料管理） |
| 开发时间 | F-03：2026-11-29 00:11；F-06：2026-11-29 01:28（PRD v2.1 落款 11-28） |
| 当前状态 | 均已实现 |
| 关联 Git Commit | `2cf24f9`（登录注册，同时删除 CLAUDE.md/.claude 工作流文件、新增账号 PRD）；`6615bd7`（个人资料，57 文件 +3923 行） |
| 关联数据库迁移 | `V4__create_user_table.sql`（F-03）；`V6__add_user_profile_fields.sql`（F-06）；`app_user.bio` 实际由 V14（F-15）追加 |
| 关联技术文档 | 账号 PRD：`git show f7db646^:docs/prd-user-account.md`（v2.1）；现行记录：[implemented-features.md](../../../implemented-features.md) §4、§12 |

## 2. 阶段目标与业务背景

- F-03 解决"谁在操作"：评论、点赞、收藏、上传、弹幕、历史、关注全部需要可信身份。它是阶段三及之后所有写操作的前置。
- F-06 解决"用户长什么样"：昵称唯一化与头像，为 F-15 个人主页提供展示数据。
- 与前置阶段关系：复用阶段一的 `ApiResponse/ErrorCode/GlobalExceptionHandler`、axios 封装与 MinIO 存储（头像）。
- 为后续提供：`SecurityConfig` 鉴权链、`@AuthenticationPrincipal` 取当前用户、前端 `AuthContext` 与 401 处理约定。

## 3. 原始设计方案

### 3.1 F-03【原始设计】（账号 PRD v2.1，含"已确认决策"章节）

- 认证方案：**无状态 JWT（HS256）**，明确否决 Session+Redis（PRD 记录：MVP 不引入 Redis，水平扩展简单）。Token 有效期 24h，**不做 refresh token**（过期重新登录）。
- 密码：BCrypt，强度 10 可配置；用户名 4–20 位 `[a-zA-Z0-9_]`；密码 8–32 位且含字母+数字。
- 登录失败统一 `40101`，不区分"用户不存在/密码错误"（防枚举）。
- 昵称：默认取用户名，1–20 字符（**此为当时设计，F-06 已改写**）。
- 不做：邮箱/手机、验证码、角色权限、第三方登录、注销。
- 安全决策 Q-06（已确认）：**`JWT_SECRET` 必须环境变量注入，缺失/弱密钥启动失败，禁止在 application.yaml 写默认回退值**。
- 前端约定：token 存 localStorage（PRD 记录接受 XSS 风险换取实现简单）；`PROTECTED_URL_PREFIXES=['/api/users']` 的 401 才清除登录态。
- 数据库：`app_user`（username 唯一、password_hash、nickname、created_at、is_deleted）。

### 3.2 F-06【原始设计资料缺失，根据当前代码反向还原】

Git 历史中不存在 F-06 PRD。从 V6 迁移与代码可还原的设计意图（标注为推断）：

- 昵称要全局唯一且"看起来相同就算相同"→ 引入 `nickname_normalized`（NFKC+小写+空白折叠）唯一索引。
- 并发改资料不能互相覆盖 → `version` 乐观锁。
- 头像走已有 MinIO 通道，限制类型/大小，前端裁剪。
- 【事后分析】选择乐观锁而非悲观锁，推测因资料修改冲突率低、避免行锁开销。

## 4. 实际技术实现【实际实现】

### 4.1 F-03 后端

| 组件 | 路径（`backend/src/main/java/com/example/backend/`） | 职责 |
|---|---|---|
| `AuthController` | `controller/AuthController.java` | `POST /api/auth/register`、`POST /api/auth/login` |
| `UserController` | `controller/UserController.java` | `GET /api/users/me` |
| `AuthServiceImpl` | `service/impl/AuthServiceImpl.java` | `register`（`@Transactional`）、`login`、`currentUser` |
| `JwtService` | `security/JwtService.java` | HS256 签发/解析；claims：`sub`=userId、`username`、`iat`、`exp` |
| `JwtProperties` | `security/JwtProperties.java` | 启动校验：secret ≥32 字节且非全相同字符；`expireHours` 默认 24 |
| `JwtAuthenticationFilter` | `security/JwtAuthenticationFilter.java` | 解析 Bearer → 查 `app_user` → 填充 SecurityContext；无效 token 不直接拒绝，交由授权规则决定 |
| `SecurityConfig` | `config/SecurityConfig.java` | STATELESS、CSRF 关闭；公开：auth、`GET /api/videos/**`、`GET /api/video-categories`、`GET /api/users/*/space|videos`（F-15 追加）、`POST /api/videos/*/play`、OpenAPI；其余 `authenticated()` |
| `RestAuthenticationEntryPoint` | `security/RestAuthenticationEntryPoint.java` | 未认证访问受保护端点 → 401 JSON `{code:40101}` |

注册流程（`AuthServiceImpl.register`）：校验用户名/密码格式 → 昵称默认 `username` 截断 16 位 → **`ProfileValidation.requireValidNickname`（2–16 码点）+ 敏感词 + 唯一性校验（F-06 叠加）** → BCrypt → insert → 签发 JWT。用户名/昵称冲突分别 `40901`/`40902`。

### 4.2 F-06 后端

| 组件 | 职责 |
|---|---|
| `ProfileController`（`/api/users/me`） | `GET /profile`、`PATCH /profile`（body `{nickname, version}`）、`GET /nickname-availability`（返回 `{available, reason: TAKEN/SENSITIVE/INVALID_FORMAT}`）、`POST /avatar`（multipart） |
| `ProfileServiceImpl` | `updateNickname`（`@Transactional`，`userMapper.updateNickname(userId, nickname, normalized, version)` 乐观锁，冲突 `40903`）；`uploadAvatar`（**无 `@Transactional`**：存储操作在事务外，DB 失败时尽力删除新对象）；`checkNicknameAvailability` |
| `ProfileValidation`（`common/`） | NFKC 规范化 + 小写 + 空白折叠；2–16 Unicode 码点 |
| `SensitiveWordChecker`（`common/`） | 内置敏感词库，注册/改昵称/弹幕共用 |
| `ImageTypeDetector`（`common/`） | 魔数识别 JPG/PNG/WebP，拒绝伪装扩展名 |

头像对象键 `avatars/{userId}/{uuid}.{ext}`，≤5MB（multipart 上限 5MB/请求 6MB，application.yaml）。旧头像尽力删除。

### 4.3 前端

- `contexts/AuthContext.tsx`：挂载时若有 token 调 `GET /users/me` 恢复会话；提供 login/logout/register。
- `pages/LoginPage.tsx`、`RegisterPage.tsx`、`ProfilePage.tsx`、`components/profile/AvatarCropDialog.tsx`。
- `lib/auth-token.ts`（localStorage 键 `bilibili:auth-token`）、`lib/auth-state.ts`（`isProtectedAuthUrl`/`shouldClearAuthOn401`）、`lib/auth-redirect.ts`（安全回跳）、`lib/auth-validation.ts`、`lib/profile-validation.ts`、`lib/profile-upload.ts`、`lib/profile-state.ts`。
- 昵称防抖自动保存 + 可用性预检；头像裁剪→上传进度→失败重试。
- 401 处理（`lib/axios.ts` 拦截器）：仅当请求命中保护白名单才清 token 跳登录。**实际白名单**：`/users/**` 全部 + 评论/上传/点赞/收藏的写方法（`auth-state.ts`）。弹幕发送、历史上报的 POST **不在白名单**（见 §8）。

### 4.4 数据库

- V4 `app_user`：`id`、`username VARCHAR(20)`（保留大小写展示）、`username_normalized VARCHAR(20) utf8mb4_bin UNIQUE`（trim+小写，登录名唯一性依据）、`password_hash VARCHAR(100)`、`nickname VARCHAR(20)`、`avatar_url VARCHAR(500) NULL`（P0 固定 NULL，F-06 启用）、`created_at/updated_at`、`is_deleted`。
- V6：`nickname_normalized VARCHAR(20)`（先 NULL 回填 `LOWER(TRIM(nickname))`，历史重名保留最小 id 其余改 `u{id}`，再置 NOT NULL + `uk_user_nickname_normalized` 唯一）、`version INT NOT NULL DEFAULT 0`。
- `bio VARCHAR(200)` 由 **V14（F-15）** 追加，当前**只读展示，无编辑 API**（implemented-features §6 明确）。

## 5. 核心业务流程

### 5.1 登录与鉴权请求

```mermaid
sequenceDiagram
    participant FE as 前端(AuthContext/axios)
    participant SC as SecurityFilterChain
    participant F as JwtAuthenticationFilter
    participant C as Controller
    FE->>SC: POST /api/auth/login {username,password}
    SC->>C: 公开放行
    C-->>FE: {token, user}（失败统一 40101）
    FE->>FE: localStorage 存 token
    FE->>SC: GET /api/users/me (Bearer)
    SC->>F: 解析 token→查 app_user→SecurityContext
    F->>C: 已认证
    C-->>FE: UserVO
    Note over FE,SC: 受保护端点无/坏 token → EntryPoint 401 JSON
```

### 5.2 昵称修改（乐观锁）

```mermaid
flowchart TD
    A[ProfilePage 防抖触发] --> B[GET nickname-availability 预检]
    B -->|TAKEN/SENSITIVE/INVALID_FORMAT| E[就地提示,不提交]
    B -->|available| C[PATCH /users/me/profile<br/>nickname+version]
    C --> D{UPDATE ... WHERE version=?}
    D -->|影响行数 1| F[返回新 profile, version+1]
    D -->|影响行数 0| G[409/40903 → 前端拉最新资料重试]
```

## 6. 关键设计决策与技术选型

| 决策 | 依据 | 性质 |
|---|---|---|
| 无状态 JWT 而非 Session+Redis | 账号 PRD 明确否决 Redis | 【原始设计】 |
| 24h 过期、无 refresh token | PRD 已确认 | 【原始设计】 |
| 登录失败统一 40101 防枚举 | PRD 已确认 | 【原始设计】 |
| token 存 localStorage | PRD 记录接受 XSS 风险 | 【原始设计】；生产化应改 HttpOnly Cookie（roadmap 已列） |
| 昵称规范化唯一索引 + 乐观锁 | V6 迁移与代码 | F-06 无 PRD，【事后分析】还原意图 |
| 头像上传不加事务 | `ProfileServiceImpl.uploadAvatar` 无 `@Transactional` | 【事后分析】避免存储 IO 占用 DB 事务，失败补偿删对象 |
| 401 白名单清理登录态 | PRD 提出雏形，代码扩展 | 演进：实际白名单大于 PRD 描述 |

## 7. 原始设计与实际实现的差异

| 对比项目 | 原始设计 | 实际实现 | 差异原因 |
|---|---|---|---|
| **JWT 密钥回退** | PRD Q-06/7.2 与 implemented-features §4.2/§8：必须 env 注入，缺失启动失败，**禁止 yaml 默认值** | `application.yaml` 存在 `${JWT_SECRET:f07-local-test-secret-0123456789abcdef}`；`JwtProperties` 只校验长度/非全同字符，**该默认值可通过校验**，未设 env 也能启动 | **已确认差异**，违反原始安全决策；见 §8 与 [ADR-003](../decisions/ADR-003-stateless-jwt-auth.md) |
| 昵称规则 | 1–20 字符，默认=username，无唯一约束 | 2–16 码点、NFKC 规范化唯一、敏感词、注册即校验（40902） | F-06 演进并回改 F-03 注册逻辑 |
| 401 清理白名单 | `['/api/users']` | `/users/**` + 评论/上传/点赞/收藏写方法；弹幕/历史写不在内 | 随互动功能扩展；implemented-features §4.3 描述滞后 |
| bio 字段 | F-06 常被理解为含简介编辑 | bio 由 V14（F-15）追加，仅主页展示，无编辑入口 | 功能归属与直觉不同，已确认 |
| V6 回填规范化 | —（PRD 未涉及） | SQL 用 `LOWER(TRIM())`，Java 用 NFKC+空白折叠 | 历史回填与运行期算法不完全一致，极端空白字符可能产生差异（潜在） |

## 8. 当前架构限制与技术债务

**已确认：**

1. **JWT 默认密钥回退**（最高优先级安全债）：yaml 默认值可通过启动校验，与 PRD/功能文档双重冲突。任何部署若漏配 `JWT_SECRET` 将使用公开在源码里的密钥。修复方向：删除回退值或在 `JwtProperties` 拒绝已知占位值（需改代码，本次不动）。
2. token 存 localStorage：XSS 可窃取（PRD 已接受，生产化必改）。
3. 无角色字段：`app_user` 无 role，管理员能力（弹幕审核、举报处理）无法实现（F-13 PRD 明确列为 P1 前置）。
4. 无注销/改密/邮箱：账号生命周期不完整（PRD 明确非目标）。
5. 弹幕/历史写操作 401 不清登录态：token 过期后发弹幕失败但 Header 仍显示已登录，状态不一致（`auth-state.ts` 白名单未覆盖）。
6. bio 无编辑入口：字段存在但产品闭环缺失。

**潜在风险（未验证）：**

- `nickname_normalized VARCHAR(20)`：NFKC 可能扩长（如合字 ﷺ 展开），16 码点昵称规范化后理论上可能超 20 字符导致 DB 报错。
- 头像上传"DB 失败删新对象"为尽力而为，进程崩溃可能留孤儿对象（无对账任务）。

## 9. 后续升级与改造指南

**先读文件：**

1. `config/SecurityConfig.java` —— 任何新端点的公开/受保护属性都在这里决定；**新增公开 GET 必须显式加 matcher**（F-04 曾修复过 `/api/videos/**` 全方法放行的漏洞）。
2. `security/JwtService.java`、`JwtProperties.java`、`JwtAuthenticationFilter.java` —— 改认证机制的全链路。
3. `service/impl/AuthServiceImpl.java`、`ProfileServiceImpl.java`、`common/ProfileValidation.java`。
4. 前端 `contexts/AuthContext.tsx`、`lib/auth-state.ts`、`lib/axios.ts`。

**影响面：**

- 改 JWT 结构/过期策略 → 所有受保护接口、前端恢复逻辑、`JwtServiceTest` 等 6 个安全测试类。
- 改昵称规则 → 注册（F-03）、资料页（F-06）、空间页展示（F-15）、弹幕/评论敏感词共用 `SensitiveWordChecker`；需评估 `nickname_normalized` 长度与历史数据重算（新迁移）。
- 加角色字段 → 新迁移 + `SecurityConfig` 授权规则 + 管理端 API；影响 F-13 举报处理落地。
- 改 401 白名单 → `auth-state.test.ts` 必须同步；注意弹幕/历史是否纳入。
- 任何 `app_user` 字段变更 → 新迁移（V15+）+ CodeGenerator + Orval。

**升级前重点验证：** 注册/登录/恢复会话、401 跳转与回跳、昵称并发修改、头像上传失败重试、所有受保护端点匿名访问返回 401 JSON。

## 10. 关联关系

- 前置：阶段一（响应规范、存储）。
- 为后续提供：F-04/F-07/F-08/F-10/F-13/F-14/F-15 的全部写操作鉴权；F-15 主页展示数据（nickname/avatar/bio）。
- 直接耦合：F-06 修改了 F-03 注册校验；F-15 的 `UserSpaceServiceImpl` 直读 `app_user`；弹幕/评论共用敏感词库。
- 修改必须同步考虑：动 `SecurityConfig` 必须回归全部公开端点（视频 GET、play、分类、空间）与全部写端点。

## 11. 验证与测试情况

| 测试 | 覆盖 |
|---|---|
| `AuthServiceImplTest`、`AuthControllerTest` | 注册/登录/重复用户名/统一 40101 |
| `JwtServiceTest`、`JwtPropertiesTest`、`JwtAuthenticationFilterTest`、`RestAuthenticationEntryPointTest` | 签发解析、密钥校验、过滤器、401 JSON |
| `UserControllerTest` | /users/me |
| `ProfileServiceImplTest`、`ProfileControllerTest`、`AvatarUploadTest`、`NicknameAvailabilityTest`、`ProfileValidationTest` | 乐观锁冲突、头像类型/大小、昵称可用性、规范化 |
| 前端 `auth-token/auth-state/auth-redirect/auth-validation/profile-validation/profile-upload/profile-state.test.ts` | token 存取、401 白名单、回跳安全、校验、上传纯逻辑 |

- 历史结果见 implemented-features §4.4/§12.4（本次未重新执行）；当前全量基线：后端 283 / 前端 177（roadmap F-15 节点记录）。
- 未覆盖：JWT 默认回退值的安全回归（现有 `JwtPropertiesTest` 不拒绝该占位值）；头像孤儿对象补偿。
- 人工验收：漏配 `JWT_SECRET` 时的启动行为（当前会成功启动——与文档预期不符，需用户知悉）。