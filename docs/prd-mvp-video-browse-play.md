# PRD：复刻 B 站 MVP —— 视频浏览与播放

| 项目 | 内容 |
|---|---|
| 文档版本 | v1.0 |
| 日期 | 2026-11-28 |
| 状态 | 待评审 |
| 范围 | MVP / P0 |
| 位置 | `docs/prd-mvp-video-browse-play.md` |

---

## 1. 项目初始化现状

### 1.1 结论

前后端脚手架已存在，**不需要从零搭建项目**；但后端只有空骨架（无 Web 层、无持久层、无数据源），前端只有默认示例页（无业务代码）。因此首个功能的实际起点是：**补齐后端可运行的最小 Web 服务 + 数据层，并把前端示例页替换为第一个真实业务页面**。

### 1.2 前端现状（frontend/）

| 项 | 实际状态 | 对 MVP 的影响 |
|---|---|---|
| 框架 | Vite 8 + React 19 + TypeScript | 可直接使用 |
| 样式 | Tailwind CSS v4（`@tailwindcss/vite`） | 可直接使用 |
| 组件库 | shadcn/ui（radix-nova，CSS 变量主题，Lucide 图标） | 按需 `npx shadcn add` 增补组件 |
| 设计约束 | 全局 `--radius: 0rem`，无任何圆角 | 新页面必须延续直角风格 |
| 路由 | 未安装 | 需引入 `react-router-dom` |
| 网络层 | 无请求封装 | 需接入 Axios 统一实例（见 8.6） |
| 业务页面 | 仍为 Vite 默认示例（counter / hero） | 需整体替换 |
| 可运行性 | `npm run build` 通过；`npm run dev` 正常 | 基线可用 |

### 1.3 后端现状（backend/）

| 项 | 实际状态 | 缺口 |
|---|---|---|
| 框架 | Spring Boot 4.2.0，Java 17 | — |
| 依赖 | 仅 `spring-boot-starter` 与测试依赖 | 缺 Web、校验、MyBatis-Plus、MySQL 驱动、Flyway、SpringDoc |
| 启动类 | `BackendApplication.java` 存在 | 可启动，但没有可访问接口 |
| 配置 | `application.yaml` 仅设置应用名 | 缺端口、数据源、CORS 等配置 |
| 数据库 | 未接入 | 需选定数据库与初始化方式 |
| 接口 | 无 | 需实现首个业务接口 |

### 1.4 其他

- `docs/` 目录已有 PRD 文档（即本文件）。
- 项目已有 Git 仓库、IDEA 工程配置、`.claude/` 规则与 Hook。

---

## 2. 技术栈与架构

技术选型已确定，本章不再保留待选项；实现时不得自行替换。

### 2.1 后端技术栈

| 层次 | 技术选型 | 版本 / 说明 |
|---|---|---|
| 开发语言 | Java | 17 |
| 后端框架 | Spring Boot | 4.2.0 |
| Web 框架 | Spring MVC | 随 Boot 提供 |
| 持久层 | MyBatis-Plus | `mybatis-plus-spring-boot4-starter`，3.5.18（Spring Boot 4 专用 Starter，不得使用 boot3 starter） |
| 数据库 | MySQL | 8 |
| 数据库迁移 | Flyway | 版本由 Spring Boot 4.2.0 BOM 管理，另加 `flyway-mysql` |
| 参数校验 | Spring Validation | `spring-boot-starter-validation` |
| API 文档 | SpringDoc OpenAPI | `springdoc-openapi-starter-webmvc-ui` 3.2.1（3.x 线对应 Spring Boot 4） |
| 对象转换 | MapStruct | 按需使用，仅用于复杂 DTO/VO 映射 |
| 代码生成 | MyBatis-Plus Generator | 与 MyBatis-Plus 同版本线（3.5.18） |
| IDEA 插件 | MyBatisX | 辅助 Mapper / XML / Entity 跳转与编辑 |
| 工具库 | Hutool | 按需使用，禁止用于替代已有标准库能力 |
| 开发环境 | IntelliJ IDEA + Maven | 已有工程 |

### 2.2 前端技术栈

保留当前已初始化完成的工程，不推倒重来。

| 层次 | 技术选型 | 说明 |
|---|---|---|
| 前端框架 | React | 19（已就绪） |
| 构建工具 | Vite | 8（已就绪） |
| 类型系统 | TypeScript | 已就绪 |
| UI 组件 | shadcn/ui | 已就绪（radix-nova，直角主题） |
| CSS | Tailwind CSS | v4（已就绪） |
| 路由 | React Router | v7 |
| HTTP 客户端 | Axios | 统一实例 |
| 服务端状态管理 | TanStack Query | 列表与详情数据来源 |
| API 自动生成 | Orval | 基于 OpenAPI 生成类型、请求函数与 Query Hooks |
| 表单管理 | React Hook Form | 后续需要时引入，P0 不使用 |
| 数据校验 | Zod | 按需使用 |
| 客户端全局状态 | React Context | 初期使用，确有需要再引入 Zustand |
| 图标 | Lucide | 已就绪 |

### 2.3 基础设施

- MySQL 8 作为统一的开发与测试数据库，不使用 H2 作为主要开发数据库。
- Docker Compose 用于本地启动 MySQL。
- Flyway 负责表结构与初始化数据的版本管理。
- MVP 不引入 Redis、消息队列、微服务、API 网关、注册中心等基础设施。

### 2.4 代码自动生成体系

以减少重复手写代码为原则，建立两条生成链路。

**后端：MyBatis-Plus Generator**

- 自动生成：Entity、Mapper、Mapper XML、Service、ServiceImpl、Controller 基础模板，以及通过自定义模板生成的 DTO / VO。
- 提供统一 Generator 配置，支持按数据库表批量生成。
- 自动配置 Lombok、逻辑删除字段、字段注释（来自数据库注释）。
- 生成代码与人工业务代码分离；重复生成不得覆盖人工编写的业务逻辑。
- 复杂 SQL 与特殊业务规则由人工实现。

**前端：SpringDoc OpenAPI → Orval**

```
后端 Controller / DTO
  → SpringDoc 自动生成 OpenAPI
  → Orval 读取 OpenAPI
  → 生成 TypeScript 类型
  → 生成 Axios 请求函数
  → 生成 TanStack Query Hooks
  → React 页面直接调用
```

约束：

- Axios 使用统一实例，集中处理 Base URL、超时、请求拦截与错误处理。
- Orval 通过 mutator 复用该 Axios 实例，并使用 TanStack Query 生成器。
- 生成代码放入独立目录，禁止手动修改。
- `package.json` 提供 `api:generate` 命令；后端接口变更后重新生成同步。
- 禁止手写与后端重复的 TypeScript 类型、API 请求函数和 Query Hooks。

### 2.5 数据库规范

- 数据库初始化与结构变更统一放在 `backend/src/main/resources/db/migration/`。
- 版本化命名示例：`V1__create_video_table.sql`、`V2__insert_video_data.sql`、`V3__add_video_category.sql`。
- 不再使用 `schema.sql` + `data.sql` 管理结构，避免双重来源。
- 视频表按查询场景建立合理索引（如列表排序与逻辑删除组合索引）。
- `BIGINT` 主键在 JSON 中以**字符串**传输，前端类型使用 `string`，避免 JavaScript 精度丢失。
- 逻辑删除使用 MyBatis-Plus 逻辑删除能力；分页使用 MyBatis-Plus 分页插件。
- 播放量自增使用原子 SQL 更新，避免并发覆盖。

### 2.6 架构原则

MVP 阶段保持单体前后端分离：`browser → React SPA → Spring Boot REST → MySQL`。不引入网关、消息队列、缓存、转码服务，不引入完整若依框架。

---

## 3. MVP 功能选择

### 3.1 候选链路对比

| 候选模块 | 是否 B 站核心 | 独立可验证 | MVP 成本 | 结论 |
|---|---|---|---|---|
| 视频浏览与播放 | 是（内容消费主链路） | 是 | 低 | **首个功能** |
| 账号注册与登录 | 是（后续个性化行为的前置） | 是 | 中 | P1 |
| 弹幕 | 是（B 站标志性能力） | 依赖播放器 | 中高 | P1（播放之后） |
| 评论 | 是 | 依赖视频详情 | 中 | P1 |
| 视频上传与转码 | 是（内容生产端） | 是 | 高 | 暂不做 |
| 搜索 / 推荐 | 是 | 依赖内容规模 | 中高 | 暂不做 |

### 3.2 首个功能定义

- **功能名称：** 视频浏览与播放（P0）
- **一句话定义：** 访客在首页浏览视频卡片列表，点击任意视频进入详情页并成功播放视频。

**选择理由：**

1. 它是 B 站内容消费链路的入口，也是后续弹幕、评论、收藏、投币等能力的载体。
2. 不依赖账号体系，可在无登录状态下完整走通，闭环最短。
3. 前后端各一层即可验证：一次分页查询、一次详情查询、一个 HTML5 播放器。
4. 完成后即可沉淀统一的响应结构、分页规范、错误处理与页面骨架，后续模块直接复用。

---

## 4. 功能边界定义

### 4.1 P0 必须包含

- 首页视频卡片列表：封面、标题、UP 主昵称、播放量、时长，支持分页加载。
- 视频详情页：播放器、标题、UP 主、播放量、简介、发布时间。
- 播放能力：基于浏览器原生 `<video>` 的 MP4 播放（播放/暂停/进度/音量/全屏）。
- 播放量计数：进入详情并开始播放后 +1。
- 基础状态：加载中（骨架屏）、空列表、接口错误与重试、视频不存在（404）。
- 桌面端布局，直角风格；不出现任何圆角。

### 4.2 明确不做（Non-goals）

- 注册、登录、个人中心、头像与昵称编辑。
- 视频上传、转码、多清晰度切换、HLS 切片。
- 弹幕发送与渲染、评论、点赞、投币、收藏、关注、分享。
- 搜索、分类筛选、推荐排序、排行榜。
- 移动端适配与播放器手势。
- 后台管理界面（数据通过初始化脚本写入）。

> **边界判定：** 任何需求若不能服务于"访客从列表进入并成功播放一个视频"，一律不进入 P0。

---

## 5. 角色与业务对象

### 5.1 角色

| 角色 | 描述 | MVP 权限 |
|---|---|---|
| 访客 | 未登录用户 | 浏览列表、查看详情、播放视频 |
| UP 主 | 视频作者（MVP 无账号，仅作为展示字段） | 无操作入口 |

### 5.2 业务对象：视频（Video）

| 字段 | 类型 | 必填 | 规则 |
|---|---|---|---|
| id | bigint | 是 | 主键，自增或雪花 |
| title | varchar(120) | 是 | 1–120 字符，不允许纯空白 |
| cover_url | varchar(500) | 是 | 可访问的封面图地址 |
| video_url | varchar(500) | 是 | 可访问的 MP4 地址 |
| duration_sec | int | 是 | 视频时长，单位秒，> 0 |
| play_count | bigint | 是 | 默认 0，只增不减（MVP） |
| up_name | varchar(60) | 是 | UP 主展示昵称 |
| description | text | 否 | 可为空串 |
| created_at | datetime | 是 | 创建时间 |
| is_deleted | tinyint | 是 | 逻辑删除，0 正常 / 1 删除；删除后列表与详情均不可见 |

### 5.3 关键计算与规则

- **播放量展示：** 大于等于 10000 时显示为 `1.2万`（保留一位小数，去尾不四舍五入 `[Assumption, TBD]`）；小于 10000 显示原值。
- **时长展示：** `mm:ss`；超过 1 小时显示 `HH:mm:ss`。
- **播放量自增：** 详情页播放器触发 `play` 事件后调用一次自增接口；同一页面会话内重复播放不重复计数 `[Assumption, TBD]`。
- **列表排序：** 默认按 `created_at` 倒序（最新在前）。
- **可见性：** `is_deleted = 0` 才可被列表与详情返回。

---

## 6. 页面与交互逻辑

### 6.1 页面结构

**首页 `/`**

- 顶部导航：站名（直角矩形标识）
- 内容区：视频卡片网格（桌面 4 列，窄屏 2 列）
- 卡片：封面（16:9）、时长角标、标题（最多 2 行截断）、UP 主、播放量
- 底部：分页控件（上一页 / 页码 / 下一页）

**视频详情 `/video/:id`**

- 返回首页入口
- 播放器区域（16:9，`<video controls>`）
- 标题、UP 主、播放量、发布时间
- 简介区域（可折叠，内容为空时显示"暂无简介"）

### 6.2 主流程

```
打开首页 → 请求视频列表 → 渲染卡片 → 点击卡片
→ 请求视频详情 → 渲染播放器 → 用户点击播放 → 播放量 +1
```

### 6.3 交互规则

| 场景 | 触发条件 | 系统行为 |
|---|---|---|
| 列表加载中 | 请求未返回 | 展示 8 个卡片骨架占位（直角灰块），不展示空态 |
| 列表为空 | total = 0 | 展示空态文案"暂无视频"与刷新按钮 |
| 列表请求失败 | 网络错误或非 0 业务码 | 展示错误提示与"重试"按钮，点击重新请求当前页 |
| 翻页 | 点击页码或上一/下一页 | 回到列表顶部，重新请求目标页；页码越界时禁用对应按钮 |
| 进入详情 | 点击卡片 | 路由跳转 `/video/:id`，列表页滚动位置不要求保留 |
| 详情不存在 | 接口返回 404 | 展示"视频不存在或已删除"与返回首页按钮 |
| 视频加载失败 | 播放器 error 事件 | 播放器区域展示"视频加载失败，请稍后重试" |
| 首次播放 | 播放器触发 play | 调用播放量自增接口一次；失败不阻断播放 |

---

## 7. 接口设计

### 7.1 通用约定

- 基础路径：`/api`；数据格式 `application/json; charset=utf-8`。
- 统一响应：`{ "code": 0, "message": "ok", "data": ... }`；`code = 0` 表示成功。
- 主键 `id` 为 `BIGINT`，在 JSON 中以字符串返回（如 `"1234567890123456789"`），前端类型使用 `string`。
- 错误码：`0` 成功；`40001` 参数错误；`40401` 资源不存在；`50000` 服务器异常。
- HTTP 状态码与业务码同时使用：参数错误返回 400，资源不存在返回 404，其余异常返回 500。
- 跨域：后端允许开发环境来源 `http://localhost:5173`。

### 7.2 GET /api/videos —— 分页查询视频列表

| 参数 | 位置 | 类型 | 必填 | 规则 |
|---|---|---|---|---|
| page | query | int | 否 | 默认 1，最小 1 |
| size | query | int | 否 | 默认 12，范围 1–50 |

响应示例：

```json
{
  "code": 0,
  "message": "ok",
  "data": {
    "list": [
      {
        "id": "1",
        "title": "【4K】城市夜景延时摄影",
        "coverUrl": "https://example.com/cover/1.jpg",
        "durationSec": 183,
        "playCount": 12345,
        "upName": "夜行者",
        "createdAt": "2026-11-20T21:30:00"
      }
    ],
    "page": 1,
    "size": 12,
    "total": 37,
    "hasMore": true
  }
}
```

### 7.3 GET /api/videos/{id} —— 视频详情

路径参数 `id` 为正整数。成功返回详情；`is_deleted = 1` 或不存在时返回 404 + `code = 40401`。

```json
{
  "code": 0,
  "message": "ok",
  "data": {
    "id": "1",
    "title": "【4K】城市夜景延时摄影",
    "coverUrl": "https://example.com/cover/1.jpg",
    "videoUrl": "https://example.com/video/1.mp4",
    "durationSec": 183,
    "playCount": 12345,
    "upName": "夜行者",
    "description": "拍摄于城市中心，使用三脚架延时。",
    "createdAt": "2026-11-20T21:30:00"
  }
}
```

### 7.4 POST /api/videos/{id}/play —— 播放量自增

- 无请求体；成功返回 `{ "code": 0, "message": "ok", "data": { "playCount": 12346 } }`。
- 视频不存在或已删除返回 404 + `40401`。
- 允许幂等性弱化：MVP 不做过期去重，仅由前端保证同页面只调用一次 `[Assumption, TBD]`。

### 7.5 错误响应示例

```json
{
  "code": 40401,
  "message": "视频不存在或已删除",
  "data": null
}
```

---

## 8. 前后端实现要点

### 8.1 后端依赖与分层

**依赖清单（`pom.xml`）：**

| 依赖 | 用途 |
|---|---|
| `spring-boot-starter-web` | Spring MVC、内嵌容器 |
| `spring-boot-starter-validation` | 参数校验 |
| `mybatis-plus-spring-boot4-starter` | 持久层（Spring Boot 4 适配版） |
| `mysql-connector-j` | MySQL 驱动 |
| `flyway-core` + `flyway-mysql` | 数据库版本迁移 |
| `springdoc-openapi-starter-webmvc-ui` | OpenAPI 文档与 Swagger UI |
| `lombok` | 生成代码与实体简化 |
| `mapstruct` | 复杂 DTO/VO 映射（按需） |
| `hutool-all` | 工具方法（按需） |
| `mybatis-plus-generator` | 代码生成（仅开发期使用，可设为 optional） |

**分层职责：**

| 包 | 职责 | 约束 |
|---|---|---|
| `controller` | 路由、参数校验、组装响应 | 不写业务逻辑，不直接调用 Mapper |
| `service` / `service.impl` | 业务规则与事务 | 对外暴露接口，实现类保持可测试 |
| `mapper` | MyBatis-Plus 数据访问 | 复杂 SQL 写入 XML，简单查询用 Wrapper |
| `entity` | 数据库映射对象 | 不直接作为接口返回值 |
| `dto` | 请求模型 | 带校验注解 |
| `vo` | 响应模型 | 只暴露必要字段，不含逻辑删除标记 |
| `common` | 统一响应、错误码、异常处理 | 全局唯一实现 |
| `config` | MyBatis-Plus、CORS、OpenAPI 配置 | 集中管理 |
| `generator` | 代码生成入口与配置 | 与运行时业务代码隔离 |

### 8.2 MyBatis-Plus 配置

- 注册 `MybatisPlusInterceptor`，按序加入 `PaginationInnerInterceptor(DbType.MYSQL)`。
- 全局逻辑删除：字段 `isDeleted`，删除值 `1`，未删除值 `0`；实体对应字段加 `@TableLogic`。
- 开启下划线转驼峰映射。
- 分页参数边界：`page ≥ 1`，`size ∈ [1, 50]`；超出范围返回参数错误，不使用默认值静默兜底。
- 播放量自增使用 `UPDATE video SET play_count = play_count + 1 WHERE id = ? AND is_deleted = 0`，影响行数为 0 时返回 404。
- 分页查询按 `created_at desc, id desc` 排序，保证翻页稳定。

### 8.3 后端代码生成流程（MyBatis-Plus Generator）

1. 在 `generator/` 下维护统一配置：数据库连接、作者、输出目录、包名、表清单、模板。
2. 生成范围：
   - 可重复安全生成：`entity`、`mapper`、`mapper XML`。
   - 首次生成、之后人工维护：`service`、`serviceImpl`、`controller` 基础模板。
   - 自定义模板生成：`dto`、`vo`，已存在同名文件时跳过，不覆盖。
3. 生成策略：
   - 开启 Lombok、逻辑删除、字段注释（取自数据库 `COMMENT`）。
   - 主键策略与 MySQL `BIGINT` 保持一致。
   - 重复生成默认不覆盖已存在文件；确需覆盖时先备份并逐文件确认。
4. 人工边界：业务方法、复杂 SQL、事务边界、特殊校验一律手写；生成器只负责骨架。
5. 使用 MyBatisX 插件在 IDE 内完成 Mapper ↔ XML ↔ Entity 跳转与 XML 校验。

### 8.4 Flyway 数据库初始化

- 目录：`backend/src/main/resources/db/migration/`。
- 版本脚本：
  - `V1__create_video_table.sql`：建表、注释、索引（逻辑删除 + 创建时间组合索引）。
  - `V2__insert_video_data.sql`：至少 12 条种子视频数据。
- 已执行脚本不可修改；结构变化追加 `V3__...` 等新版本。
- 启动时自动迁移；生产环境禁止 `clean`。
- 本地 MySQL 由 Docker Compose 提供，连接信息写入 `application.yaml` 的环境变量占位。

### 8.5 统一响应与异常处理

- 定义 `ApiResponse<T>`（`code` / `message` / `data`）与错误码枚举，业务码与 HTTP 状态码同时生效。
- `@RestControllerAdvice` 统一处理：参数校验失败（40001/400）、资源不存在（40401/404）、未知异常（50000/500）。
- Controller 只返回 `ApiResponse<Vo>`，实体与内部字段不出现在响应中。

### 8.6 前端 Axios 封装

- `src/lib/axios.ts` 创建唯一实例：
  - `baseURL` 取 `import.meta.env.VITE_API_BASE_URL`，开发默认 `/api`。
  - 统一超时（10s）、请求/响应拦截。
  - 响应拦截统一解析 `code`：`0` 取 `data`，非 `0` 抛出带 `code/message` 的业务异常。
  - 网络错误与业务错误统一转换为可展示的错误对象。
- Orval 通过 mutator（`src/lib/axios.ts`）复用该实例，不另建请求实现。

### 8.7 TanStack Query 数据管理

- 创建 `QueryClient`：列表 `staleTime` 60s、详情 30s，默认重试 1 次。
- Query Key 约定：`['videos', page, size]`、`['video', id]`。
- 首页使用生成的分页 Hook；详情使用生成的详情 Hook；播放量自增成功后使 `['video', id]` 失效。
- 不使用 `useEffect` + 手写 loading/error 状态重复实现 Query 已有能力。

### 8.8 Orval API 自动生成

- 配置文件 `orval.config.ts`：
  - input：后端 OpenAPI（`http://localhost:8080/v3/api-docs`，或导出的 `openapi.json`）。
  - output：`src/api/generated/`，按 tag 拆分文件。
  - client：`axios` + 自定义 mutator；同时启用 `query` 生成 TanStack Query Hooks。
- 工作流：
  1. 后端启动，SpringDoc 暴露 `/v3/api-docs`。
  2. 执行 `npm run api:generate`。
  3. 页面直接引用生成类型与 Hooks，不再手写请求层。
- 后端变更接口后必须重新生成；CI 建议校验"生成后再无 diff"。

### 8.9 生成代码与业务代码分离

- `backend/.../generator` 与 `frontend/src/api/generated/` 均为生成区，禁止手改。
- 业务扩展写在生成区之外：
  - 后端：在 `service` 实现类中补充业务方法，复杂 SQL 写入独立 Mapper XML。
  - 前端：在 `hooks/`、`components/video/`、`pages/` 中组合生成的 Hooks 与类型。
- 生成结果与数据库、后端 DTO 保持单一来源，避免类型漂移。

### 8.10 前端页面与样式

- 路由：`/` → 首页；`/video/:id` → 详情；未知路径显示 404 页。
- 组件：使用 shadcn 的 `card`、`skeleton`、`alert`、`button`、`pagination`，经 `npx shadcn@latest add ...` 添加。
- 样式：仅使用语义色 token 与 Tailwind 工具类；全站半径 0，禁止新增任何 `rounded-*` 或 `border-radius`。
- 详情页：`<video controls preload="metadata">`；监听 `play` 调用自增 Mutation 一次（用 ref 标记）；监听 `error` 展示失败提示。
- 格式化：播放量（万）与时长（mm:ss）为纯函数，覆盖边界用例。
- 清理 Vite 默认示例内容与不使用的样式。

### 8.11 工程目录

```text
backend/src/main/java/com/example/backend/
├── common/          # ApiResponse、错误码、全局异常
├── config/          # MyBatisPlus、CORS、OpenAPI
├── controller/
├── service/
│   └── impl/
├── mapper/
├── entity/
├── dto/
├── vo/
└── generator/       # 代码生成入口与模板

backend/src/main/resources/
├── application.yaml
└── db/migration/    # Flyway 脚本

frontend/src/
├── api/
│   ├── generated/   # Orval 生成区（禁止手改）
│   └── ...          # 生成配置或手写扩展
├── components/
│   ├── ui/          # shadcn 组件
│   └── video/       # VideoCard、VideoGridSkeleton
├── pages/           # HomePage、VideoDetailPage、NotFoundPage
├── layouts/
├── hooks/
├── lib/
│   ├── axios.ts
│   └── utils.ts
├── router/
└── types/
```

### 8.12 本地运行与联调

```bash
# 1. 启动数据库（Docker Compose）
docker compose up -d mysql

# 2. 启动后端（Flyway 自动迁移 + 种子数据；Swagger: /swagger-ui.html）
cd backend
mvn spring-boot:run          # http://localhost:8080

# 3. 生成前端 API（后端启动后执行）
cd ../frontend
npm install
npm run api:generate

# 4. 启动前端
npm run dev                  # http://localhost:5173
```

---

## 9. 验收标准

### 9.1 后端

| 编号 | 验收项 | 通过条件 |
|---|---|---|
| B-01 | 服务可启动 | `mvn spring-boot:run` 后 8080 端口可访问且无启动异常 |
| B-02 | 列表接口 | `GET /api/videos?page=1&size=12` 返回 `code=0`，`list` 长度 ≤ 12，字段完整，按创建时间倒序 |
| B-03 | 分页正确 | `total`、`hasMore` 与实际数据一致；`page` 越界返回空列表且不报错 |
| B-04 | 详情接口 | 存在的 id 返回完整字段；不存在的 id 返回 404 且 `code=40401` |
| B-05 | 逻辑删除 | 被标记删除的视频不出现在列表与详情 |
| B-06 | 播放量自增 | 调用后 `playCount` 精确 +1；对不存在 id 返回 404 |
| B-07 | 参数校验 | `size=0` 或 `size=100` 时返回参数错误码，不产生 500 |
| B-08 | CORS | 来自 `localhost:5173` 的跨域请求成功，预检请求通过 |
| B-09 | Flyway 迁移 | 空库启动时自动执行 V1/V2，表结构、索引与种子数据正确；重复启动不报错 |
| B-10 | 主键序列化 | 列表与详情接口的 `id` 均为 JSON 字符串，前端类型为 `string` |
| B-11 | 代码生成 | Generator 可批量生成 entity/mapper/xml，重复执行不覆盖人工业务代码 |
| B-12 | 接口文档 | `/v3/api-docs` 可访问，Swagger UI 正常展示三个视频接口 |

### 9.2 前端

| 编号 | 验收项 | 通过条件 |
|---|---|---|
| F-01 | 项目可运行 | `npm run build` 通过；`npm run dev` 无报错打开首页 |
| F-02 | 列表渲染 | 首页展示与接口一致的卡片，含封面、时长角标、标题、UP 主、播放量 |
| F-03 | 加载状态 | 请求期间显示骨架屏；请求完成后骨架消失 |
| F-04 | 异常状态 | 断网或后端停止时显示错误与重试按钮，重试可恢复 |
| F-05 | 分页 | 翻页请求对应页码数据，页码边界按钮禁用 |
| F-06 | 跳转详情 | 点击卡片进入 `/video/:id` 并展示对应视频信息 |
| F-07 | 播放 | 点击播放后视频正常播放，进度、音量、全屏可用 |
| F-08 | 播放量 | 首次播放后页面播放量 +1，刷新后仍保留；同一页面重复播放不重复计数 |
| F-09 | 404 页 | 访问不存在视频或未知路由时展示错误页与返回入口 |
| F-10 | 直角风格 | 全站无圆角；源码中不存在 `rounded-*` 与 `border-radius` |
| F-11 | 无控制台错误 | 完整走查主流程时浏览器控制台无报错 |
| F-12 | API 自动生成 | `npm run api:generate` 成功产出类型、Axios 函数与 Query Hooks，页面直接使用 |
| F-13 | 生成区禁改 | `src/api/generated/` 无手写修改，业务组合代码位于 `hooks/`、`pages/`、`components/` |
| F-14 | 接口同步 | 后端字段变更后重新生成，前端类型同步且 `npm run build` 通过 |

### 9.3 端到端闭环

打开 `http://localhost:5173` → 看到至少 12 个视频卡片 → 点击任意卡片 → 详情页展示并可播放 → 播放量 +1 → 返回首页数据仍正常。全流程无 4xx/5xx（除刻意测试的异常场景）。

---

## 10. 后续迭代与待确认项

### 10.1 迭代路线（含后续阶段配套技术）

| 阶段 | 业务内容 | 配套技术 | 前置 |
|---|---|---|---|
| P1 | 账号注册/登录、个人中心基础信息 | Spring Security + JWT；Redis 用于会话与播放量去重 | P0 完成 |
| P1 | 视频详情页评论 | REST + 参数校验 + 分页；敏感词过滤待定 | P0 完成 |
| P1 | 弹幕：发送、按时间轴渲染 | WebSocket（STOMP 或原生） | P0 播放器稳定 |
| P2 | 点赞/投币/收藏/关注 | Redis 计数器与榜单能力 | 账号体系 |
| P2 | 搜索、分类、首页推荐 | 搜索服务与标签体系（选型在 P2 启动前确定） | 内容规模 |
| P3 | 视频上传、转码、多清晰度 | 对象存储 + 转码服务 | 存储与转码方案 |

> 以上技术仅在对应阶段引入；P0 不提前引入 Spring Security、Redis、WebSocket，也不因后续规划改变当前功能边界。

### 10.2 待确认项（仅业务决策）

| 编号 | 问题 | 影响 |
|---|---|---|
| Q-01 | 播放量展示取整规则（去尾/四舍五入） | 影响展示文案 |
| Q-02 | 简介是否需要折叠交互，还是固定高度滚动 | 影响详情页交互复杂度 |
| Q-03 | 视频文件来源与存放方式（本地静态目录/对象存储/公网样例） | 影响部署与播放稳定性 |
| Q-04 | 同一页面重复播放的计数口径（会话级只计一次/时间窗内去重） | 影响播放量准确性 |
| Q-05 | 列表默认每页条数与桌面列数（当前建议 12 条 / 4 列） | 影响首页视觉与分页体验 |

---

本文档为复刻 B 站项目首个 P0 功能的开发依据。技术选型已锁定（见第 2 章），实现按第 8 节执行、验收按第 9 节执行。
