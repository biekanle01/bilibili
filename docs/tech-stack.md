# 视频弹幕网站技术栈

本文档记录项目实际使用的技术、版本、用途与使用位置。版本来自当前构建文件与容器配置：

- 后端：`backend/pom.xml`
- 前端：`frontend/package.json`
- 本地基础设施：`docker-compose.yml`
- 运行时配置：`backend/src/main/resources/application.yaml`

## 1. 总览

| 层 | 技术 | 实际版本 | 主要用途 |
|---|---|---|---|
| 后端框架 | Spring Boot | 4.2.0 | Web、Validation、Security、Scheduling |
| 后端语言 | Java | 17 | 服务端开发 |
| 持久层 | MyBatis-Plus | 3.5.18 | CRUD、分页、逻辑删除 |
| 数据库迁移 | Flyway + flyway-mysql | 由 Spring Boot 4.2 管理 | 启动时执行 `V1`–`V17` 迁移 |
| 数据库 | MySQL | 8.4（容器镜像） | 业务数据 |
| 认证 | jjwt（api/impl/jackson） | 0.12.6 | HS256 JWT 签发与解析 |
| 对象存储 | MinIO Java SDK | 8.6.0 | 视频、封面、头像存储与预签名 |
| HTTP 客户端 | OkHttp | 4.12.0 | MinIO SDK 运行时依赖 |
| API 文档 | springdoc-openapi-starter-webmvc-ui | 3.2.1 | `/v3/api-docs`、Swagger UI |
| 对象映射 | MapStruct | 1.6.3 | DTO/VO/Entity 转换 |
| 样板代码 | Lombok | 1.18.48 | Getter/Setter/构造器 |
| 工具库 | Hutool | 5.8.48 | 通用工具 |
| 代码生成 | mybatis-plus-generator + Velocity | 3.5.18 / 2.3 | 生成 Entity、Mapper、Service 样板 |
| 视频处理 | FFmpeg / FFprobe | 宿主机安装，路径可配置 | 转码、探测、封面截帧 |
| 前端框架 | React / React DOM | ^19.3.1 | SPA UI |
| 前端构建 | Vite | ^8.4.0 | 开发服务器与打包 |
| 前端语言 | TypeScript | ~7.0.2 | 类型检查 |
| 路由 | react-router-dom | ^7.18.7 | 页面路由 |
| 服务端状态 | @tanstack/react-query | ^5.108.4 | 请求缓存、失效、轮询 |
| HTTP | axios | ^1.21.1 | 统一请求实例与响应解包 |
| API 生成 | Orval | ^8.48.0 | OpenAPI → 类型、请求函数、Query Hooks |
| UI 组件 | shadcn/ui（radix-nova） | ^4.23.1（CLI） | 组件源码内置项目 |
| 基础组件 | radix-ui | ^1.8.1 | 无样式可访问组件 |
| 样式 | Tailwind CSS | ^4.3.5 | 原子化样式 |
| 图标 | lucide-react | ^1.83.0 | 图标 |
| 弹幕渲染 | danmu.js | ^1.2.1 | 浏览器弹幕引擎 |
| 头像裁剪 | react-easy-crop | ^6.2.5 | 头像裁剪交互 |
| 字体 | @fontsource-variable/geist | ^5.3.0 | Geist 可变字体 |
| 前端测试 | Vitest | ^5.1.2 | 纯逻辑单元测试 |
| 前端 Lint | oxlint | ^1.94.0 | 静态检查 |
| 后端测试 | JUnit 5 + Mockito + MockMvc | Spring Boot Test 管理 | 单元与控制器测试 |

## 2. 后端技术说明

### 2.1 Spring Boot 4.2

后端入口 `backend/src/main/java/com/example/backend/BackendApplication.java`。使用 Spring Boot 4 的 Web MVC、Validation、Security、Scheduling 与 Flyway 自动配置。注意项目使用 `spring-boot-starter-flyway`、`mybatis-plus-spring-boot4-starter` 等 Boot 4 专用 Starter，不能替换为 Boot 3 的 Starter。

### 2.2 MyBatis-Plus 3.5.18

- 配置：`backend/src/main/java/com/example/backend/config/MybatisPlusConfig.java`
- 全局逻辑删除：`is_deleted`，0 正常 / 1 删除（`application.yaml`）
- 分页插件：`mybatis-plus-jsqlparser`，单页上限 50
- Mapper 接口：`backend/src/main/java/com/example/backend/mapper/`
- 自定义 SQL：`backend/src/main/resources/mapper/*.xml`
- 实体：`backend/src/main/java/com/example/backend/entity/`

复杂查询（视频搜索、收藏列表、通知列表、举报列表、关注/粉丝列表）使用手写 XML；简单 CRUD 使用 MyBatis-Plus。

### 2.3 Flyway

- 迁移目录：`backend/src/main/resources/db/migration/`
- 命名：`V{n}__{description}.sql`
- 当前最新：`V17`，下一可用版本 `V18`
- 已应用迁移不可修改；表结构变更只能新增迁移
- 详细表结构与迁移历史见 [database.md](./database.md)

### 2.4 JWT（jjwt 0.12.6）

- 配置：`backend/src/main/java/com/example/backend/security/JwtProperties.java`、`JwtService.java`
- 过滤器：`security/JwtAuthenticationFilter.java`
- 安全链：`config/SecurityConfig.java`
- 算法 HS256；`sub` 为 `userId`；默认有效期 86400 秒；无刷新 Token、无黑名单
- 每次请求按 `app_user.role` 重建 `ROLE_USER` / `ROLE_ADMIN`
- 配置项：`JWT_SECRET`、`JWT_EXPIRE_SECONDS`、`JWT_ISSUER`

### 2.5 MinIO 8.6.0

- 配置：`config/MinioConfig.java`、`config/MinioProperties.java`
- 抽象与实现：`storage/StorageService.java`、`storage/impl/MinioStorageService.java`
- 初始化：`storage/StorageInitializer.java`（建桶与公开读策略）
- 媒体迁移：`storage/migration/MediaMigrationRunner.java`
- 桶：`bilibili-media`，匿名只读；写入需要后端凭据
- 浏览器直连公开 URL，后端不转发媒体流

### 2.6 FFmpeg / FFprobe

- 封装：`processing/FfmpegRunner.java`、`FfmpegTranscoder.java`、`VideoProbe.java`
- 处理服务：`processing/VideoProcessingServiceImpl.java`
- 工作线程：`processing/VideoProcessingWorker.java`
- 配置：`config/ProcessingProperties.java`、`application.yaml` 的 `app.processing.*`
- 宿主机必须可执行 `ffmpeg` / `ffprobe`，或在配置中指定绝对路径

### 2.7 OpenAPI 与代码生成

- OpenAPI 配置：`config/OpenApiConfig.java`
- 文档地址：`http://localhost:8080/v3/api-docs`、`/swagger-ui.html`
- 代码生成配置：`backend/src/main/java/com/example/backend/generator/CodeGenerator.java`
- 生成范围：Entity、Mapper、Mapper XML、Service、ServiceImpl；Controller、DTO/VO、业务方法与测试手写

## 3. 前端技术说明

### 3.1 React 19 + Vite 8 + TypeScript

- 入口：`frontend/src/main.tsx`
- 路由：`frontend/src/router/index.tsx`
- 路径别名：`@` → `frontend/src`（`vite.config.ts`）
- 开发端口默认 5173，`/api` 代理到 `http://localhost:8080`
- 构建：`tsc -b && vite build`

### 3.2 TanStack Query

- 客户端：`frontend/src/lib/query-client.ts`
- 所有生成 Hook 基于 `@tanstack/react-query`
- 默认 `staleTime: 60_000`、失败重试 1 次
- 通知未读数与投稿处理状态使用轮询

### 3.3 Axios 与 Orval

- 统一实例：`frontend/src/lib/axios.ts`
- 请求自动携带 Bearer Token（`/auth/*` 除外）
- 响应拦截器解包 `{code,message,data}`，`code !== 0` 抛出 `ApiError`
- 401 按白名单清理登录态
- Orval 配置：`frontend/orval.config.ts`
- 生成目录：`frontend/src/api/generated/`，**禁止手改**
- 重新生成：后端运行后执行 `npm run api:generate`

### 3.4 UI 与弹幕

- shadcn/ui：组件在 `frontend/src/components/ui/`，CLI 安装，禁止手写已有组件
- Tailwind v4：`frontend/src/index.css`
- 弹幕：`danmu.js@1.2.1`，封装在 `frontend/src/lib/danmaku-renderer.ts`
- 播放器：`frontend/src/components/video/VideoPlayer.tsx`

## 4. 本地基础设施

`docker-compose.yml` 提供：

| 服务 | 镜像 | 端口 | 凭据 |
|---|---|---|---|
| MySQL | `mysql:8.4` | 3306 | `root/root`，数据库 `bilibili` |
| MinIO | `minio/minio:RELEASE.2025-09-07T16-13-09Z` | 9000 API / 9001 控制台 | `bilibili/bilibili123456` |

FFmpeg 不在容器内，需要在宿主机安装。

## 5. 关键选型原因

以下原因可从现有实现与配置中确认：

- **前后端分离**：后端只提供 REST 与预签名，前端使用 React SPA；媒体流不经过后端。
- **MyBatis-Plus**：项目大量使用逻辑删除、分页与关系表 upsert；复杂查询仍用 XML，兼顾样板效率与 SQL 可控性。
- **MySQL 单库**：当前数据规模与单机部署定位明确，不引入 Redis、消息队列或搜索引擎。
- **MinIO 公开读**：本地开发可直接用浏览器 Range 播放；后端只持有写凭据，降低媒体转发成本。
- **无状态 JWT**：避免服务端会话与 Redis；角色每次请求读库，换取权限即时生效。
- **FFmpeg 本地处理**：转码在单体进程内通过子进程执行，用数据库状态机与定时轮询保证可恢复，不引入独立转码服务。
- **Orval + TanStack Query**：后端 OpenAPI 是唯一契约源，生成类型安全客户端；前端缓存、轮询和乐观更新统一由 TanStack Query 承担。
- **danmu.js + REST 分段**：弹幕在浏览器渲染，后端只做时间窗查询与写入校验；不引入 WebSocket，降低实时基础设施复杂度。

## 6. 升级与替换注意事项

| 技术 | 替换/升级影响 |
|---|---|
| Spring Boot 4 | 必须继续使用 Boot 4 专用 Starter（Flyway、MyBatis-Plus）；Boot 3 Starter 不兼容 |
| MyBatis-Plus | 影响所有 Mapper、分页、逻辑删除；分页插件版本需与核心一致 |
| JWT | 影响 `security/`、`SecurityConfig`、前端 `auth-token`/`axios`；更换为 OAuth2/会话需重做鉴权边界 |
| MinIO | 影响 `storage/`、上传预签名、头像、视频处理产物与公开 URL 拼接 |
| FFmpeg | 影响视频处理状态机、上传发布后的可播放性；替换为云转码需改 `processing/` 与状态回写 |
| danmu.js | 影响 `lib/danmaku-renderer.ts`、`DanmakuLayer`、时间同步；改用 WebSocket 还需改后端弹幕写入与前端数据层 |
| Orval | 影响 `api/generated/`；升级前需核对 OpenAPI 输出与 mutator 兼容性 |
| TanStack Query | 影响所有页面缓存、分页、乐观更新与轮询逻辑 |
| shadcn / Tailwind v4 | 影响全局样式与组件；升级前检查 `components.json` 与 `index.css` |
| MySQL 8.4 | 迁移脚本使用 `utf8mb4`、`DATETIME`、无外键；降级需评估排序规则与窗口函数 |
