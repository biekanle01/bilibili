# PRD：账号体系（MVP P1-1）

| 项目 | 内容 |
|---|---|
| 文档版本 | v2.1 |
| 日期 | 2026-11-28 |
| 状态 | 已确认（按默认方案实现） |
| 范围 | P1-1（注册、登录、当前用户、前端登录态） |
| 关联文档 | [主 PRD](./prd-mvp-video-browse-play.md)、[MinIO PRD](./prd-minio-media-storage.md) |
| 位置 | `docs/prd-user-account.md` |

**修订记录**

| 版本 | 变更 |
|---|---|
| v1.0 | 初稿：范围、三个接口、用户表、前端登录态 |
| v2.0 | 补齐用户名规范化与唯一性、JWT 生命周期与密钥校验、前端三态状态机与 401 判定、数据库迁移与索引细节、错误码与测试用例；消除原文 `[Assumption, TBD]` 歧义 |
| v2.1 | 确认第 11 章全部默认方案；同步依赖与 Orval 生成状态 |

> 术语：本文“访客”指未登录用户，“登录用户”指已通过认证的用户。“P0”指本次 P1-1 批次内必须交付的范围（沿用原文编号习惯）。

---

## 1. 背景与目标

视频浏览、播放与 MinIO 媒体存储已完成。下一步要支持评论、弹幕、点赞、收藏等互动能力，这些能力都需要稳定的用户身份。当前项目没有账号体系，无法区分访客与内容贡献者。

本次目标：

1. 访客仍可匿名浏览列表、查看详情、播放视频，不因未登录被阻断。
2. 新用户可注册，已有用户可登录，登录后刷新页面仍保持登录态。
3. 登录用户可获取自己的基础信息，为后续评论、弹幕、点赞等能力提供身份基础。
4. 密码不以明文存储；错误提示不泄露账号是否存在。
5. 本阶段产出的用户身份（`userId`）可被后续模块直接复用。

---

## 2. 范围与 Non-goals

### 2.1 P0 必须包含

- 用户表与 Flyway `V4` 迁移（不得修改 V1–V3）。
- 注册、登录、当前用户信息三个接口。
- 用户名规范化 + 数据库唯一索引保证大小写不敏感唯一。
- 密码 BCrypt 哈希存储，成本因子可配置。
- JWT 签发与校验；Spring Security 无状态鉴权，不引入 Redis。
- 前端登录 / 注册页面、Header 用户区、登录态 Context。
- Token 持久化、请求自动携带、按接口白名单清理登录态。
- 后端单元测试与前端纯逻辑测试。

### 2.2 明确不做（Non-goals）

- 刷新 Token、多设备会话管理、服务端强制登出、Token 黑名单。
- 邮箱 / 手机号注册、验证码、找回密码、修改密码。
- 第三方登录（GitHub、微信等）、OAuth2。
- 角色权限（RBAC）、后台管理、封禁与申诉。
- 头像上传、昵称修改、个人主页。
- 登录失败次数限制、验证码、风控体系。
- 用户注销 / 删除入口（表保留 `is_deleted`，但本阶段无入口）。
- 修改首页、视频详情页、404 页的现有结构与交互。

> 边界判定：任何需求若不能服务于“匿名可看、登录可识别、刷新仍在线”，一律不进入本次 P0。

---

## 3. 角色与用户对象

### 3.1 角色

| 角色 | 描述 | 本次能力 |
|---|---|---|
| 访客 | 未登录用户 | 浏览列表、查看详情、播放视频；可进入登录 / 注册 |
| 登录用户 | 已注册并登录 | 拥有固定身份；可获取本人信息；后续互动能力的基础 |

### 3.2 用户对象

| 字段 | 类型 | 规则 |
|---|---|---|
| id | bigint | 主键自增；JSON 中以字符串返回，避免 JS 精度丢失 |
| username | varchar(20) | 登录名；保留用户输入大小写，仅用于展示；4–20 位，字母开头，仅字母 / 数字 / 下划线 |
| usernameNormalized | — | 内部字段，`username` 经 `trim` + `toLowerCase(Locale.ROOT)`；唯一性依据；**不对外返回** |
| password | — | 仅注册 / 登录请求内出现，绝不返回、绝不记录日志、绝不入库 |
| passwordHash | varchar(100) | BCrypt 哈希，仅服务端保存；**不对外返回** |
| nickname | varchar(20) | 默认等于注册时的 `username`；1–20 字符，允许中文 |
| avatarUrl | varchar(500) | 可为空；P0 固定为 `null`，前端显示默认占位，不提供上传 |
| createdAt | datetime | 注册时间，数据库默认 `CURRENT_TIMESTAMP` |
| updatedAt | datetime | 最近更新时间，数据库自动维护 |
| isDeleted | tinyint | 逻辑删除；P0 不提供删除入口；**不对外返回** |

对外返回的用户信息 DTO（`UserVO`）仅包含：`id`、`username`、`nickname`、`avatarUrl`、`createdAt`。
禁止返回：`passwordHash`、`usernameNormalized`、`isDeleted`、`updatedAt`。

---

## 4. 功能需求

### FR-01 注册

**入口：** 访客在 `/login` 页面切换到「注册」。

**字段与校验（后端为准，前端同规则用于即时提示）：**

| 字段 | 必填 | 规则 | 错误提示 |
|---|---|---|---|
| username | 是 | 先 `trim`；匹配 `^[A-Za-z][A-Za-z0-9_]{3,19}$`（4–20 位，字母开头）；不区分大小写唯一 | 用户名格式不正确 / 用户名已存在 |
| password | 是 | 8–32 个可见 ASCII 字符（`0x21`–`0x7E`，不含空格），至少包含一个字母和一个数字 | 密码需 8–32 位，且同时包含字母和数字 |
| confirmPassword | 是 | 与 password 完全一致（**仅前端校验**，不提交后端） | 两次输入的密码不一致 |
| nickname | 否 | `trim` 后 1–20 字符；为空或未提交时默认使用 `username` 原值 | 昵称长度需为 1–20 字符 |

**处理规则：**

1. 后端先做格式校验，再计算 `usernameNormalized = username.trim().toLowerCase(Locale.ROOT)`，查询有效用户（`is_deleted = 0`）。
2. 若已存在，返回 HTTP 409 / `40901`，提示“用户名已存在”。
3. 预查询仅为友好提示，**不承担并发唯一性职责**；唯一性最终由数据库唯一索引保证。插入时捕获唯一键冲突（`DuplicateKeyException`），同样转换为 409 / `40901`。
4. 密码使用 BCrypt 哈希（默认成本因子 10，可配置，见 8.1），只保存 `password_hash`。
5. 注册成功后**自动登录**：签发 JWT，返回结构必须与登录成功响应完全一致（见 5.1）。该行为为默认方案，见 Q-02。
6. 其他参数错误返回 HTTP 400 / `40001`，消息为具体字段原因。
7. 事务边界：查询 + 插入在同一 Service 方法内；唯一键冲突不产生半成品数据。

**结果：** 数据库新增一条有效用户记录（`is_deleted = 0`）；前端写入 Token 与用户状态，Header 切换为登录态，按 5.4 的跳转规则返回目标页面。

### FR-02 登录

**入口：** 访客在 `/login` 页面「登录」标签页提交用户名与密码。

**请求字段：**

| 字段 | 必填 | 规则 |
|---|---|---|
| username | 是 | 非空；大小写不敏感，按规范化值查询 |
| password | 是 | 非空；8–32 个可见 ASCII 字符 |

**处理规则：**

1. `usernameNormalized = username.trim().toLowerCase(Locale.ROOT)`，查询 `is_deleted = 0` 的用户。
2. 用户不存在、用户已逻辑删除、密码错误、密码格式不合法（长度 / 字符集）**统一**返回 HTTP 401 / `40101`，消息固定为“用户名或密码错误”。
3. 密码校验使用同一 `PasswordEncoder` 实例的 `matches`；禁止自行比较哈希字符串。
4. 登录成功返回 `token`、`expiresIn`（秒）、`user`，结构见 5.2。
5. 每次登录都签发新 Token；旧 Token 不做失效处理（无状态，见 8.3）。
6. 连续失败次数限制不在 P0（Non-goal）。

**结果：** 前端保存 Token 与用户信息，Header 切换为登录态；刷新页面后仍保持登录。

### FR-03 当前用户信息

**触发：** 前端启动时若本地存在 Token，调用该接口恢复登录态。

**规则：**

- 请求必须携带 `Authorization: Bearer <token>`。
- Token 有效、签名正确、未过期、签发方正确、用户存在且 `is_deleted = 0`：返回 `UserVO`。
- 缺少 Token、格式错误、签名无效、已过期、`iss` 不匹配、用户不存在或已删除：统一返回 HTTP 401 / `40101`，消息“未登录或登录已过期”。
- 接口不得返回密码哈希、规范化用户名、逻辑删除标记、更新时间等内部字段。
- 该接口幂等，可重复调用，无副作用。

### FR-04 JWT 与鉴权

| 项 | 规则 |
|---|---|
| 签名算法 | HS256（对称密钥） |
| 有效期 | 24 小时，默认 `86400` 秒，可配置（Q-01） |
| 身份主体 | `sub` = 用户 id 的十进制字符串；**userId 是唯一身份依据** |
| 必需载荷 | `sub`、`iat`、`exp`、`iss`；可选 `username` 仅用于日志排查，**不得作为身份依据** |
| 签发方 `iss` | 固定 `bilibili-backend`，校验时必须比对 |
| 密钥 | 环境变量 `JWT_SECRET` 注入，禁止硬编码、禁止提交仓库；强度要求见 8.2 |
| 传输 | `Authorization: Bearer <token>`，服务端大小写不敏感匹配 `Bearer` 前缀 |
| 校验内容 | 签名、`exp`、`sub` 可解析为正整数、`iss` |
| 刷新 | P0 不做；过期后重新登录 |
| 登出 | 前端清除 Token；服务端不维护黑名单，旧 Token 在过期前仍可使用（已接受的限制） |
| 时钟偏差 | 默认不允许额外偏差；如需容忍，最多 60 秒 |

**公开接口（`permitAll`）：**

- `POST /api/auth/register`
- `POST /api/auth/login`
- `GET /api/videos/**`（列表、详情）
- `POST /api/videos/*/play`（播放量自增）
- `GET /v3/api-docs/**`、`/swagger-ui/**`、`/swagger-ui.html`、`/error`
- `OPTIONS /**`（CORS 预检）

**受保护接口（`authenticated`）：**

- `GET /api/users/me`
- 后续评论、弹幕、点赞等按需显式加入受保护列表。

**关键行为：**

1. 公开接口即使携带了无效 / 过期 Token，也**必须按匿名放行**，不得返回 401。实现方式：JWT 过滤器解析失败时仅不设置认证信息，继续过滤链。
2. 受保护接口缺少或无效 Token 时，返回 HTTP 401 + 统一 JSON（`code = 40101`），由 Spring Security 的 `AuthenticationEntryPoint` 输出，不能落到默认 HTML 错误页。
3. 登录 / 注册接口无需 Token；携带无效 Token 也不得影响其正常执行。
4. 采用 `SessionCreationPolicy.STATELESS`；关闭 CSRF、表单登录、HTTP Basic。

### FR-05 前端登录态

**页面：** 新增 `/login` 页面，内含「登录 / 注册」切换；不改变现有首页、详情页与 404 页结构。

**三项核心原则：** 匿名浏览、登录识别、刷新后恢复登录态。

**状态定义：**

| 状态 | 含义 | 判定 |
|---|---|---|
| `ANONYMOUS` | 未登录 | 本地无 Token，或恢复失败且无有效用户 |
| `RESTORING` | 正在恢复登录态 | 本地有 Token，`/api/users/me` 请求尚未结束 |
| `AUTHENTICATED` | 已登录 | 本地有 Token 且用户信息已获取 |

**Header 行为：**

| 状态 | 显示 | 操作 |
|---|---|---|
| `RESTORING` | 固定尺寸的占位块（与用户区同高同宽），**不显示“登录 / 注册”按钮** | 不可点击 |
| `ANONYMOUS` | “登录 / 注册”按钮 | 点击跳转 `/login?redirect=<当前路径>` |
| `AUTHENTICATED` | 头像占位（昵称首字符）+ 昵称 | 点击展开“退出登录” |

> 原文“恢复中保持匿名展示，不闪烁登录按钮”自相矛盾（匿名展示本身就会显示登录按钮）。本版改为 `RESTORING` 显示中性占位，避免按钮闪烁。

**Token 处理：**

1. 登录 / 注册成功后保存 Token 到 `localStorage`，Key 为 `bilibili_token`；用户信息只存内存（Context），不持久化。
2. `localStorage` 读写集中在 `src/lib/auth-token.ts`，提供 get / set / clear / subscribe；Axios 拦截器与 Context 均通过它访问，避免循环依赖。
3. Axios **请求拦截器**：存在 Token 时自动附加 `Authorization: Bearer <token>`；`/api/auth/login`、`/api/auth/register` 不附加。
4. Axios **响应拦截器**：保留现有“解包 `data`、非 0 抛 `ApiError`”逻辑；新增登录态清理判定（见 FR-07）。
5. 退出登录：清除 Token 与内存用户状态，状态置为 `ANONYMOUS`；不调用服务端接口；停留在当前页面，不强制跳转。
6. 匿名浏览与播放不依赖登录态；无 Token 时不得阻止视频请求。

**应用启动恢复流程：**

```
读取 localStorage Token
├─ 无 Token → ANONYMOUS
└─ 有 Token → RESTORING → GET /api/users/me
   ├─ 成功 → 保存用户 → AUTHENTICATED
   ├─ 401 → 清除 Token → ANONYMOUS
   └─ 网络错误 / 5xx / 超时 → 保留 Token，置 ANONYMOUS（本次会话不重试，不进入死循环）
```

> 恢复失败但保留 Token 的原因：避免一次网络抖动导致用户被登出；下次刷新会再次尝试恢复。该状态下 Header 显示登录按钮，用户可手动登录。

### FR-06 前端交互与页面行为

**登录 / 注册页 `/login`：**

| 场景 | 行为 |
|---|---|
| 标签切换 | 「登录 / 注册」切换时清空对方表单错误提示，保留已填用户名 |
| 表单校验 | 失焦即校验；提交前整体校验；错误文案显示在对应字段下方 |
| 加载状态 | 提交中按钮禁用并显示“登录中…”/“注册中…”；表单字段只读 |
| 重复提交 | 请求进行中禁止再次提交（依赖 Mutation 的 `isPending`） |
| 错误提示 | 40101 显示“用户名或密码错误”；40901 显示“用户名已存在”；40001 显示后端返回的字段原因；网络异常显示通用错误 |
| 登录成功 | 跳转 `safeRedirect(redirect)`，默认 `/`，使用 `navigate(..., { replace: true })` |
| 注册成功 | 自动登录后同上跳转 |
| 已登录访问 `/login` | 直接跳回 `safeRedirect(redirect)`，不展示表单 |

**跳转参数规则：**

1. 进入登录页时携带 `?redirect=<encodeURIComponent(当前 pathname + search)>`。
2. 登录 / 注册成功后读取 `redirect`，经 `safeRedirect` 校验后跳转。
3. `safeRedirect(raw)` 规则（必须是纯函数，可单测）：
   - 为空、非字符串 → `/`；
   - 不以单个 `/` 开头（如 `https://evil.com`、`//evil.com`、`/\evil.com`）→ `/`；
   - 包含协议、反斜杠、换行、控制字符 → `/`；
   - 解码后仍满足以上条件 → 返回原值；否则 `/`。
4. 禁止使用 `window.location.href = redirect` 直接跳转。

**未登录访问受保护功能：**

- P0 唯一受保护接口是 `/api/users/me`，没有对应的用户操作入口。
- 规则定义为后续复用：受保护操作触发前若为 `ANONYMOUS`，跳转 `/login?redirect=<当前路径>`；`RESTORING` 时等待恢复完成后再判定。

**Header 退出登录：** 见 FR-05 第 5 条。

### FR-07 401 处理规则（重点）

全局 401 清理必须按接口白名单判定，**不能“见 401 就登出”**：

| 来源 | 处理 |
|---|---|
| `POST /api/auth/login` 返回 401 | 仅作为表单错误展示，**不得清理登录态、不得跳转** |
| `POST /api/auth/register` 返回 401（异常情况） | 仅提示错误，不清理登录态 |
| 公开视频接口返回 401（理论上不应发生） | 不清除本地 Token，仅按普通错误展示 |
| `GET /api/users/me` 返回 401 且本地有 Token | 清除 Token 与用户状态，置 `ANONYMOUS`，不强制跳转 |
| 后续新增受保护接口返回 401 | 需显式登记到受保护前缀列表后，才触发清理 |

实现约束：

- `src/lib/axios.ts` 中定义 `PROTECTED_URL_PREFIXES = ['/api/users']`；后续受保护资源追加前缀。
- 判定条件：`status === 401 && 本地存在 Token && url 命中受保护前缀`。
- 清理动作通过 `auth-token` 的订阅机制通知 Context，避免 axios 反向依赖 React。
- 清理后当前页面内容保持可浏览；不弹全屏登录遮罩。

### FR-08 错误与边界

| 场景 | HTTP | 业务码 | 前端行为 |
|---|---|---|---|
| 必填项为空 | 400 | `40001` | 字段级提示 |
| 用户名格式错误 | 400 | `40001` | 字段级提示，展示后端消息 |
| 密码不符合规则 | 400 | `40001` | 字段级提示 |
| 昵称超长 | 400 | `40001` | 字段级提示 |
| 用户名已存在（含大小写变体、并发冲突） | 409 | `40901` | 注册表单提示“用户名已存在” |
| 用户名或密码错误（含用户不存在、已删除） | 401 | `40101` | 登录表单提示“用户名或密码错误” |
| Token 缺失 / 无效 / 过期 / 用户已删除 | 401 | `40101` | 受保护接口触发清理；公开接口不清理 |
| 服务异常 | 500 | `50000` | 通用错误提示，可重试 |

---

## 5. 接口设计

### 5.0 通用约定

- 基础路径：`/api`；请求与响应均为 `application/json; charset=utf-8`。
- 统一响应结构沿用现有 `ApiResponse<T>`：`{ "code": number, "message": string, "data": T | null }`，`code = 0` 表示成功。**不修改该结构。**
- 业务码与 HTTP 状态码同时生效：400 / `40001`、401 / `40101`、409 / `40901`、404 / `40401`、500 / `50000`。
- `id` 为 `BIGINT`，JSON 中返回字符串。
- 时间字段使用 `LocalDateTime`，序列化为 `yyyy-MM-ddTHH:mm:ss`（与现有视频接口一致，例如 `2026-11-28T22:00:00`），时区 `Asia/Shanghai`。
- 所有字段名为 camelCase。
- 新增错误码需在 `ErrorCode` 枚举中增加 `UNAUTHORIZED(40101, ...)` 与 `CONFLICT(40901, ...)`，并带上对应 `HttpStatus`。

### 5.1 POST /api/auth/register

| 项 | 内容 |
|---|---|
| 鉴权 | 无 |
| 幂等性 | 非幂等；相同用户名重复提交第二次返回 409 / `40901` |
| 请求 Content-Type | `application/json` |

请求：

```json
{
  "username": "alice_01",
  "password": "abc12345",
  "nickname": "爱丽丝"
}
```

字段说明：

| 字段 | 类型 | 必填 | 说明 |
|---|---|---|---|
| username | string | 是 | 4–20 位，字母开头，仅字母 / 数字 / 下划线；前后空白会被去除 |
| password | string | 是 | 8–32 个可见 ASCII 字符，含字母和数字 |
| nickname | string | 否 | 1–20 字符；缺失、`null` 或全空白时取 username |

成功响应（HTTP 200，与登录一致）：

```json
{
  "code": 0,
  "message": "ok",
  "data": {
    "token": "eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxIn0.signature",
    "expiresIn": 86400,
    "user": {
      "id": "1",
      "username": "alice_01",
      "nickname": "爱丽丝",
      "avatarUrl": null,
      "createdAt": "2026-11-28T22:00:00"
    }
  }
}
```

失败响应示例：

```json
{
  "code": 40901,
  "message": "用户名已存在",
  "data": null
}
```

```json
{
  "code": 40001,
  "message": "username: 用户名格式不正确",
  "data": null
}
```

### 5.2 POST /api/auth/login

| 项 | 内容 |
|---|---|
| 鉴权 | 无 |
| 幂等性 | 可重复调用；每次成功都会签发新 Token，旧 Token 在过期前仍有效 |
| 请求 Content-Type | `application/json` |

请求：

```json
{
  "username": "alice_01",
  "password": "abc12345"
}
```

成功响应：结构与 5.1 完全一致（`token` / `expiresIn` / `user`）。

失败响应（用户不存在、密码错误、用户已删除均相同）：

```json
{
  "code": 40101,
  "message": "用户名或密码错误",
  "data": null
}
```

参数缺失或格式非法（如 `username` 为空串）：

```json
{
  "code": 40001,
  "message": "username: 用户名不能为空",
  "data": null
}
```

### 5.3 GET /api/users/me

| 项 | 内容 |
|---|---|
| 鉴权 | 必须，`Authorization: Bearer <jwt>` |
| 幂等性 | 幂等，无副作用 |

成功响应：

```json
{
  "code": 0,
  "message": "ok",
  "data": {
    "id": "1",
    "username": "alice_01",
    "nickname": "爱丽丝",
    "avatarUrl": null,
    "createdAt": "2026-11-28T22:00:00"
  }
}
```

未登录 / Token 无效 / 已过期 / 用户已删除：

```json
{
  "code": 40101,
  "message": "未登录或登录已过期",
  "data": null
}
```

### 5.4 接口与页面跳转关系

| 接口 | 成功后前端动作 |
|---|---|
| 注册 | 写入 Token 与用户 → `AUTHENTICATED` → `navigate(safeRedirect(redirect) ?? '/', { replace: true })` |
| 登录 | 同上 |
| 当前用户 | 仅恢复状态，不跳转 |

---

## 6. 数据库设计

### 6.1 迁移文件

- 新增 `backend/src/main/resources/db/migration/V4__create_user_table.sql`。
- 现有迁移为 `V1__create_video_table.sql`、`V2__insert_video_data.sql`、`V3__migrate_media_to_minio.sql`，**`V4` 未被占用**，版本不冲突。
- 已执行的 V1–V3 **禁止修改**。
- 不写入默认账号、测试账号或明文密码。

### 6.2 表名决策

当前 MySQL 8 中 `user` 属于非保留字，理论上可建表；但它与 `mysql.user` 系统表、`USER()` 函数同名，阅读与排错时易混淆。本版采用 `app_user` 作为表名，实体使用 `@TableName("app_user")`。
该决策不涉及产品语义，属于技术实现约束，无需业务确认。

### 6.3 建表 DDL

```sql
CREATE TABLE app_user
(
    id                  BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    username            VARCHAR(20)  NOT NULL COMMENT '登录名，保留用户输入大小写，用于展示',
    username_normalized VARCHAR(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL
        COMMENT '规范化登录名（trim + 小写），唯一性依据',
    password_hash       VARCHAR(100) NOT NULL COMMENT 'BCrypt 密码哈希',
    nickname            VARCHAR(20)  NOT NULL COMMENT '昵称，默认等于 username',
    avatar_url          VARCHAR(500) NULL COMMENT '头像地址，P0 固定为 NULL',
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    is_deleted          TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常，1 删除',
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_username_normalized (username_normalized)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci COMMENT = '用户表';
```

### 6.4 设计说明

| 关注点 | 决策与理由 |
|---|---|
| 唯一性方案 | 采用独立 `username_normalized` 字段 + `utf8mb4_bin` 唯一索引。避免依赖表级 `utf8mb4_unicode_ci` 的隐式大小写折叠，使“Java 规范化结果”与“数据库比较结果”完全一致。 |
| Java 规范化 | `username.trim().toLowerCase(Locale.ROOT)`。必须使用 `Locale.ROOT`，禁止无参 `toLowerCase()`（土耳其语环境会把 `I` 转成 `ı`）。 |
| 展示名 | `username` 保留用户输入的大小写，登录与展示各取所需。 |
| 登录查询 | 统一以 `username_normalized` 查询；注册、登录共用同一套规范化函数，禁止各自实现。 |
| 并发注册 | 预查询不保证唯一；最终以唯一索引为准，捕获 `DuplicateKeyException` → `40901`。 |
| 逻辑删除与唯一索引 | MySQL 不支持部分索引。P0 无删除入口；一旦某用户被逻辑删除，其用户名**仍被占用**，不允许重新注册（Q-05）。后续如需释放，需新增迁移调整策略，不在本阶段实现。 |
| 字符集 | 表级 `utf8mb4` / `utf8mb4_unicode_ci`，与 `video` 表保持一致；仅规范化列使用 `utf8mb4_bin`。 |
| 主键 | `BIGINT AUTO_INCREMENT`，与 `video` 表一致；VO 中以 `String` 输出。 |
| 时间类型 | `DATETIME` 对应 Java `LocalDateTime`，与 `video.created_at` 一致；由数据库默认值与 `ON UPDATE` 维护，不使用 MyBatis-Plus 自动填充，避免两套时间来源。 |
| 索引 | 唯一索引 `uk_user_username_normalized` 已覆盖登录查询，无需额外普通索引。 |
| 空值约束 | `username`、`username_normalized`、`password_hash`、`nickname` 均 `NOT NULL`；仅 `avatar_url` 允许为空。 |

### 6.5 实体映射

- 实体 `User`：`@TableName("app_user")`、`@TableId(type = IdType.AUTO)`、`@TableLogic` 标注 `isDeleted`。
- 全局逻辑删除配置已存在（`is_deleted` / 1 / 0），无需重复配置。
- 所有查询默认附加 `is_deleted = 0`；登录与当前用户接口因此天然排除已删除用户。

---

## 7. 安全与配置

### 7.1 密码安全

| 项 | 规则 |
|---|---|
| 哈希算法 | BCrypt（`BCryptPasswordEncoder`），禁止 MD5 / SHA 系列 / 明文 |
| 成本因子 | 默认 10；配置项 `app.security.bcrypt-strength`，环境变量 `BCRYPT_STRENGTH`；合法范围 4–31，推荐 10–12 |
| 长度约束 | 8–32 个可见 ASCII 字符；注册与登录使用同一校验规则 |
| 超长防护 | 校验在哈希之前执行；BCrypt 仅使用前 72 字节，超长密码必须在校验阶段拒绝 |
| 明文保护 | 密码不得出现在日志、异常消息、响应体、审计记录中；禁止打印请求体 |
| 校验位置 | 后端为准；前端校验仅用于即时体验 |
| 用户不存在 | 也必须执行一次 BCrypt `matches`（对固定假哈希）或等效耗时处理，避免通过响应时间枚举账号（可选增强，见 7.6） |

### 7.2 JWT 密钥

| 项 | 规则 |
|---|---|
| 配置项 | `app.jwt.secret` ← 环境变量 `JWT_SECRET` |
| 强度要求 | **按熵衡量**：至少 256 位（32 字节）随机值；推荐 48 字节随机值经 Base64 编码 |
| 生成方式 | `openssl rand -base64 48` 或等效安全随机源 |
| 启动校验 | 配置为空、纯空白、UTF-8 字节数 < 32，或等于源码中已知占位值时，**应用启动失败**并输出明确错误；不得静默使用默认密钥启动 |
| 注入方式 | 本地通过 IDEA Run Configuration「Backend」的环境变量注入；生产由密钥管理系统注入 |
| 禁止 | 硬编码、写入 `application.yaml` 默认值、提交到仓库、打印到日志 |

> 说明：字符串长度 ≥ 32 不等于安全（例如 32 个 `a`）。实现需同时校验“非占位值、非全相同字符、字节长度达标”；真正的强度由生成方式保证，文档层面明确要求使用安全随机源。

### 7.3 配置项汇总

| 配置 | 环境变量 | 默认值 | 校验 |
|---|---|---|---|
| `app.jwt.secret` | `JWT_SECRET` | 无（必填） | 见 7.2，缺失即启动失败 |
| `app.jwt.expire-seconds` | `JWT_EXPIRE_SECONDS` | `86400` | 60–604800（1 分钟–7 天） |
| `app.jwt.issuer` | `JWT_ISSUER` | `bilibili-backend` | 非空 |
| `app.security.bcrypt-strength` | `BCRYPT_STRENGTH` | `10` | 4–31 |

配置类使用 `@ConfigurationProperties` + `@Validated`，启动期校验失败直接终止启动。

### 7.4 CORS

- 现有 `CorsConfig` 允许 `http://localhost:5173`，`allowedHeaders("*")` 已覆盖 `Authorization`，无需新增自定义头。
- 引入 Spring Security 后必须启用 `http.cors(Customizer.withDefaults())`，使预检请求复用现有 CORS 配置。
- `OPTIONS /**` 必须 `permitAll`，否则预检会被 401 拦截。
- P0 不启用 `allowCredentials`；Token 通过请求头传递，不使用 Cookie。

### 7.5 令牌存储与 XSS

- Token 存放于 `localStorage`，可被同源 JavaScript 读取；一旦发生 XSS，Token 可被窃取。
- 本阶段接受的约束：
  - 不在认证相关页面使用 `dangerouslySetInnerHTML`；
  - 不引入第三方脚本；
  - 后端不对用户输入做 HTML 拼接；
  - Token 有效期 24 小时，降低泄露窗口。
- 不引入 HttpOnly Cookie 方案（需要 CSRF 防护与跨域 Cookie 配置，超出 P0 范围）。

### 7.6 认证边界行为汇总

| 场景 | 行为 |
|---|---|
| 用户名不存在 / 密码错误 / 用户已删除 | 统一 401 / `40101`，文案一致，避免账号枚举 |
| 用户名重复（预查询或并发冲突） | 统一 409 / `40901` |
| JWT 缺失 / 格式错误 / 签名无效 / 过期 / `iss` 不符 | 401 / `40101` |
| Token 有效但用户已逻辑删除 | 401 / `40101`（查询默认过滤已删除用户） |
| JWT_SECRET 缺失或不合规 | 启动失败，进程退出 |
| 数据库异常 / 未预期异常 | 500 / `50000`，仅记录服务端日志，响应不含堆栈 |
| 认证异常（Security 抛出） | 由 `AuthenticationEntryPoint` 输出统一 JSON，不能返回默认 HTML |
| 日志 | 不记录密码、Token 原文；如需记录请求 id，只记录用户 id 与方法路径 |

### 7.7 异常处理改造

- `GlobalExceptionHandler` 保持现有职责，新增 `DuplicateKeyException` → 409 / `40901` 的兜底（Service 层已转换时不会触发，作为防御）。
- Spring Security 链内的 401 不经过 `@RestControllerAdvice`，必须单独配置 `AuthenticationEntryPoint` 输出 `ApiResponse` JSON。
- 500 响应继续使用通用文案，堆栈只进日志。

---

## 8. 前端状态管理

### 8.1 模块划分

| 模块 | 职责 |
|---|---|
| `src/lib/auth-token.ts` | Token 的 get / set / clear 与订阅通知；唯一访问 `localStorage` 的入口 |
| `src/lib/auth-redirect.ts` | `safeRedirect(raw)` 纯函数 |
| `src/contexts/AuthContext.tsx` | `status` / `user` / `login` / `register` / `logout` / 启动恢复 |
| `src/lib/axios.ts` | 请求拦截器注入 Token；响应拦截器按白名单清理登录态 |
| `src/pages/LoginPage.tsx` | 登录 / 注册表单与跳转 |
| `src/layouts/RootLayout.tsx` | Header 用户区（三态渲染） |

不引入 Zustand、Redux 等新状态库；不引入 React Hook Form（与主 PRD 保持一致）。

### 8.2 状态机

```
ANONYMOUS --(登录/注册成功)--> AUTHENTICATED
ANONYMOUS --(启动时有 Token)--> RESTORING
RESTORING --(me 成功)--> AUTHENTICATED
RESTORING --(me 401)--> ANONYMOUS（清 Token）
RESTORING --(网络错误/5xx)--> ANONYMOUS（保留 Token）
AUTHENTICATED --(退出登录)--> ANONYMOUS
AUTHENTICATED --(受保护接口 401)--> ANONYMOUS
```

不可出现：`RESTORING` 期间同时显示登录按钮；401 后仍保留用户信息。

### 8.3 与 TanStack Query 的关系

- 登录态属于客户端全局状态，用 Context 管理；不使用 Query 缓存用户信息。
- 登录 / 退出后，如后续存在与用户相关的 Query（P0 没有），需调用 `queryClient.clear()` 或按 key 失效；本阶段仅需保证 `/api/users/me` 不进入 Query 缓存。
- 公开视频查询保持现有行为，不受登录态变化影响。

### 8.4 Header 与页面

- Header 在 `RootLayout` 右侧新增用户区，沿用直角风格，不新增圆角。
- 用户区宽度固定，三态切换不引起布局跳动。
- `/login` 页面使用现有 shadcn `button`、`card`、`alert` 组件；不新建全局样式体系。
- 路由新增 `/login`，放在 `RootLayout` 的 children 中；未知路径仍走 404。

---

## 9. 测试要求

> 与现有框架匹配：后端 JUnit 5 + MockMvc（standalone）+ Mockito；前端 Vitest（纯逻辑）。不引入新的测试框架。
> 前端未安装 jsdom / @testing-library/react，因此**不做组件渲染测试**，UI 交互通过验收项人工执行；前端自动化测试限定为纯函数与状态机逻辑。

### 9.1 后端测试用例

| 编号 | 用例 | 类型 | 预期 |
|---|---|---|---|
| BE-01 | 注册成功 | Service 单测（mock Mapper + 真实 BCrypt） | 返回 Token 与 UserVO；保存的 `password_hash` 为 BCrypt 格式且不等于明文；`username_normalized` 为小写 |
| BE-02 | 注册重复用户名 | Service 单测 | 抛 `BusinessException`，`code = 40901` |
| BE-03 | 大小写用户名冲突 | Service 单测 | `Alice_01` 与 `alice_01` 归属同一规范化值，返回 40901 |
| BE-04 | 并发重复注册 | Service 单测 + 手工验收 | Mapper 抛 `DuplicateKeyException` 时转换为 40901；真实并发见 A-14 |
| BE-05 | 非法用户名 | Controller / Service 单测（参数化） | `1abc`、`ab`、`abc-def`、21 位、含空格 → 40001 |
| BE-06 | 不符合规则的密码 | 参数化单测 | 7 位、33 位、纯字母、纯数字、含空格、含非 ASCII → 40001 |
| BE-07 | BCrypt 校验 | Service 单测 | 正确密码 `matches` 为 true；错误密码为 false；哈希每次不同（含随机盐） |
| BE-08 | 登录成功 | Service 单测 | 返回 Token；`expiresIn` 等于配置值 |
| BE-09 | 用户不存在与密码错误一致 | Service / Controller 单测 | 两者均 401 / 40101，`message` 完全相同 |
| BE-10 | JWT 正常校验 | JwtService 单测 | 解析出的 `sub` 等于用户 id，`iss` 正确 |
| BE-11 | JWT 过期 | JwtService 单测（负数有效期构造） | 校验失败，受保护接口返回 401 |
| BE-12 | JWT 签名篡改 | JwtService 单测（修改末位字符 / 换密钥） | 校验失败 |
| BE-13 | 缺失 JWT_SECRET | 配置校验单测 | 校验器抛异常 / 启动失败；空串、31 字节、占位值均不通过 |
| BE-14 | 用户逻辑删除后鉴权 | Service 单测 | Mapper 返回 null → 40101 |
| BE-15 | 匿名接口不受鉴权影响 | MockMvc（standalone，不挂 Security 过滤器） | 现有 `VideoControllerTest` 全部保持通过 |
| BE-16 | 受保护接口无 Token | MockMvc + Security 过滤链 | 401，响应体 `code = 40101` 且为 JSON 而非 HTML |
| BE-17 | 公开接口携带无效 Token | MockMvc + Security 过滤链 | 正常返回 200，不被拦截 |
| BE-18 | 注册 / 登录响应结构一致 | Controller 单测 | 两者 `data` 均含 `token`、`expiresIn`、`user`，字段集合相同 |
| BE-19 | UserVO 字段白名单 | 序列化单测 | 响应 JSON 不含 `passwordHash`、`usernameNormalized`、`isDeleted`、`updatedAt` |

补充：

- 若需覆盖 BE-16 / BE-17 的安全过滤链，可引入 `spring-security-test`（test scope），属于现有 JUnit/MockMvc 体系，不构成新测试框架。
- BE-04 的真实并发验证无法用 Mock 表达，作为验收项 A-14 通过 `.http` 文件与数据库核对完成。

### 9.2 前端测试用例（Vitest 纯逻辑）

| 编号 | 用例 | 预期 |
|---|---|---|
| FE-01 | `auth-token` 存取与清除 | set 后 get 返回原值；clear 后 get 为 null；订阅者在 set/clear 时被通知 |
| FE-02 | `safeRedirect` 合法路径 | `/video/12?x=1` 原样返回 |
| FE-03 | `safeRedirect` 开放重定向拦截 | `https://evil.com`、`//evil.com`、`/\evil.com`、`javascript:alert(1)`、含换行 → `/` |
| FE-04 | 登录态机状态转移 | 无 Token → ANONYMOUS；有 Token → RESTORING → 成功 → AUTHENTICATED；401 → ANONYMOUS 且 Token 被清除 |
| FE-05 | 401 清理判定 | `/api/users/me` + 有 Token → 清理；`/api/auth/login` → 不清理；`/api/videos` → 不清理；无 Token → 不清理 |
| FE-06 | 用户名 / 密码表单规则（纯函数） | 与后端规则一致，边界值（4/20 位、8/32 位）判定正确 |

说明：FE-04、FE-05 通过把状态转移与判定逻辑抽成纯函数/纯模块来测试，不依赖 DOM 渲染。

### 9.3 测试数据约束

- 测试不得依赖具体自增 id。
- 测试不得写入真实开发数据库（Service 单测全部 mock Mapper）。
- 不得在测试代码中硬编码生产密钥。

---

## 10. 验收与复验

> 本节由用户执行并给出结论；Agent 不自行宣布验收通过。

| 编号 | 复验项 | 通过条件 |
|---|---|---|
| A-01 | 匿名浏览回归 | 未登录时可正常打开首页、详情、播放，不出现强制登录；控制台无 401 |
| A-02 | 注册成功 | 新用户名注册后自动登录，Header 显示昵称，并回到来源页面或首页 |
| A-03 | 用户名重复 | 重复用户名（含大小写变体）返回 409 / `40901` |
| A-04 | 密码规则 | 弱密码被拒绝并返回 `40001`；合法密码注册成功 |
| A-05 | 密码安全 | 数据库 `password_hash` 为 BCrypt 哈希，无明文；接口响应与日志均不含密码 |
| A-06 | 登录成功 | 正确凭据返回 Token，刷新页面后仍为登录态 |
| A-07 | 登录失败 | 错误密码与不存在用户返回相同 HTTP 状态、业务码与文案 |
| A-08 | 当前用户 | 有效 Token 返回本人信息；无 Token / 篡改 Token 返回 401 且为统一 JSON |
| A-09 | Token 过期 | 过期 Token 请求 `/api/users/me` 返回 401，前端清理登录态且不强制跳转 |
| A-10 | 退出登录 | 清除本地 Token 后 Header 回到未登录，刷新仍为未登录 |
| A-11 | 恢复中 Header | 刷新瞬间不出现“登录 / 注册”按钮闪烁，恢复完成后一次性切换 |
| A-12 | 401 白名单 | 登录失败 401 不清除已有登录态；视频公开接口异常 401 不清除登录态 |
| A-13 | 跳转参数 | 详情页点击登录，登录成功后回到原详情页；`redirect=https://evil.com` 被纠正为首页 |
| A-14 | 并发注册 | 两个并发请求注册同一用户名，仅一个成功，另一个返回 409 / `40901`，数据库仅一条记录 |
| A-15 | 启动密钥校验 | 未设置 `JWT_SECRET` 时后端启动失败并给出明确错误；设置合规密钥后可正常启动 |
| A-16 | 单元测试 | 后端与前端新增测试全部通过；既有视频测试与 `npm run build` 不受影响 |
| A-17 | 数据库迁移 | 空库启动自动创建 `app_user` 与唯一索引；重复启动不报错；V1–V3 校验和未变 |
| A-18 | CORS | 来自 `http://localhost:5173` 的带 `Authorization` 请求与预检均成功 |
| A-19 | JSON 契约 | 注册、登录、当前用户响应字段与本文示例一致；`id` 为字符串；时间为 `yyyy-MM-ddTHH:mm:ss` |

**后端自检方式（Agent 执行、用户判定）：** 数据库用 IDEA 数据库工具核对；接口请求使用项目内 `http/backend-api.http`（需补充注册、登录、当前用户三段请求及 `{{token}}` 变量），通过 IDEA HTTP Client / 运行配置执行。禁止 curl / Invoke-RestMethod 等命令行方式。

---

## 11. 待确认事项（已确认）

> 2026-11-28 用户确认：以下事项全部按默认方案执行，当前无未决项。

| 编号 | 问题 | 默认方案（已确认） | 影响 |
|---|---|---|---|
| Q-01 | JWT 有效期 24 小时是否合适 | 24 小时，无刷新 Token，过期后重新登录 | 登录频率与实现复杂度 |
| Q-02 | 注册成功后是否自动登录 | 是，返回与登录一致的 Token 结构 | 注册流程步骤 |
| Q-03 | P0 是否接受默认头像占位 | 是，`avatarUrl` 固定 `null`，前端显示首字符占位 | 个人资料完整度 |
| Q-04 | 用户名是否允许中文或邮箱格式 | 否，仅 4–20 位字母开头 ASCII | 注册校验与国际化 |
| Q-05 | 逻辑删除后是否允许重新注册同名 | 否，用户名保持占用 | 唯一索引与后续用户注销设计 |
| Q-06 | 开发环境是否允许内置弱密钥回退 | 否，缺失 `JWT_SECRET` 即启动失败 | 本地启动便利性 |
| Q-07 | 是否需要登录失败次数限制 / 验证码 | 不需要，列为 Non-goal | 安全性与架构复杂度 |
| Q-08 | 请求响应时间恒定化（防时序枚举）是否必须 | 不强制，P0 仅要求错误文案与状态一致 | 实现复杂度 |

---

## 12. 开发约束与实现注意事项

### 12.1 允许变更的范围

- 新增：`V4` 迁移、用户实体 / Mapper、认证 Service、三个接口、Security 配置、JWT 工具、前端认证模块与 `/login` 页面。
- 修改：`ErrorCode`（新增 40101 / 40901）、`GlobalExceptionHandler`（唯一键冲突兜底）、`axios.ts`（请求拦截器与 401 判定）、`RootLayout`（Header 用户区）、`router`（新增 `/login`）、`application.yaml`（JWT 与 BCrypt 配置）、`http/backend-api.http`（新增认证请求）。
- 禁止：修改 V1–V3 迁移、修改 `ApiResponse` 结构、修改视频接口语义、引入 Redis / OAuth2 / RBAC / 验证码 / 密码找回。

### 12.2 依赖变更（已添加）

- 后端：`spring-boot-starter-security`、`jjwt-api` / `jjwt-impl` / `jjwt-jackson` 0.12.6；测试新增 `spring-security-test`。
- 前端：未新增运行时依赖；Vitest 已满足测试需求。

### 12.3 代码组织（与现有分包一致）

```text
backend/src/main/java/com/example/backend/
├── config/SecurityConfig.java、JwtProperties.java、SecurityProperties.java
├── controller/AuthController.java、UserController.java
├── service/AuthService.java、service/impl/AuthServiceImpl.java
├── mapper/UserMapper.java
├── entity/User.java
├── dto/RegisterRequest.java、LoginRequest.java
├── vo/AuthTokenVO.java、UserVO.java
└── security/JwtService.java、JwtAuthenticationFilter.java、RestAuthenticationEntryPoint.java

frontend/src/
├── contexts/AuthContext.tsx
├── lib/auth-token.ts、auth-redirect.ts、auth-validation.ts
├── pages/LoginPage.tsx
└── api/generated/auth/        # Orval 生成，禁止手改
```

### 12.4 接口生成与联调

- 后端为认证接口补充 SpringDoc 注解，并声明 `@SecurityScheme(name = "bearerAuth", type = HTTP, scheme = "bearer", bearerFormat = "JWT")`、受保护接口标注 `@SecurityRequirement(name = "bearerAuth")`。
- 已通过 `npm run api:generate` 生成 `src/api/generated/auth`、`src/api/generated/user` 与对应模型；后端接口变化后需重新生成。
- 生成区 `src/api/generated/` 禁止手改；业务组合写在 `contexts/`、`pages/`、`lib/`。
- 接口请求必须通过 `http/backend-api.http` 执行，数据库核对使用 IDEA 数据库工具。
- 服务只能通过 IDEA Run Configuration「Backend」与「Frontend Dev」启动；`JWT_SECRET` 通过「Backend」运行配置的环境变量设置。

### 12.5 与后续模块的衔接

- 后续评论、弹幕、点赞等接口从 SecurityContext 读取 `userId`（字符串转 `long`），不信任请求体中的用户字段。
- 受保护接口统一依赖同一 `JwtAuthenticationFilter`；新增受保护前缀需同步加入前端 `PROTECTED_URL_PREFIXES`。
- 用户展示信息统一使用 `UserVO` 字段子集，禁止图省事直接返回实体。

---

本文档为账号体系阶段的开发与复验依据。已确认方案（详见第 11 章）：匿名浏览保持开放；JWT 无状态、24 小时有效、无刷新 Token；密码 BCrypt 存储；注册后自动登录；用户名大小写不敏感且以 `username_normalized` 唯一索引为最终保障。
