# 哔哩哔哩（Bilibili）

一个以 B 站为原型的视频社区全栈项目：从**投稿上传、FFmpeg 转码、封面临界处理**，到**播放、弹幕、评论互动、站内通知、举报审核**，跑通一条完整的视频站点链路。

前后端完全分离，后端提供 REST API，前端为 React 单页应用。所有功能模块（F-01 ～ F-23）均已实现并通过验证，功能状态以 [`docs/implemented-features.md`](docs/implemented-features.md) 为唯一准。

---

## 功能一览

**内容生产**

- 视频投稿：MP4 校验、MinIO 预签名直传、真实上传进度、确认发布、过期任务清理（F-10）
- 视频处理：FFprobe 元信息、H.264/AAC 标准 MP4 转码、自动截帧封面、失败原因与自动重试、中断恢复（F-11）
- 封面管理：投稿时自定义封面、已发布视频替换封面、从视频指定时间点截帧、旧封面安全清理（F-23）
- 投稿管理：我的投稿分页、状态筛选、标题搜索、标题/简介/分类编辑、删除并清理媒体（F-16）

**内容消费**

- 浏览与播放：首页分页网格、详情页、播放量原子自增、骨架屏与空态（F-01）
- 搜索与筛选：标题/简介/UP 主关键词、分类筛选、三种排序、URL 状态同步（F-09）
- 播放器：自定义控制栏、进度记忆、音量/倍速/全屏、键盘快捷键、处理中状态（F-12）
- 弹幕：danmu.js 渲染、滚动/顶部/底部三种模式、时间分段加载、颜色字号、透明度与显示区域、本人删除（F-13）
- 观看历史：服务端跨设备进度、继续观看、单条删除与清空（F-14）

**社交互动**

- 评论：分页列表、登录后发表、作者删除、未登录登录回跳（F-04）；评论 @ 多用户与提及通知（F-22）
- 点赞与收藏：幂等点赞/取消、收藏状态查询、我的收藏、多收藏夹分组与迁移（F-07、F-08、F-21）
- 关注体系：UP 主公开主页、投稿列表、关注/取消关注、我的关注与粉丝（F-15）

**账号、通知与治理**

- 账号：注册登录、BCrypt、JWT 无状态鉴权、前端登录态恢复（F-03）
- 个人资料：头像裁剪上传、昵称唯一校验与防抖保存、简介编辑与乐观锁冲突处理（F-06、F-20）
- 站内通知：点赞/评论/回复/关注四类通知、未读徽标轮询、单条与全部已读（F-17）
- 举报审核：`app_user.role` 最小角色体系、后台举报列表/详情、成立后逻辑删除弹幕、条件更新防并发（F-18、F-19）

**工程基建**

- 统一响应 `{code, message, data}`、全局异常与错误码、CORS、OpenAPI、Orval 代码生成、Flyway 迁移、单元测试（F-05）
- MinIO 媒体存储：公开只读桶、预签名直传、存储客户端封装与瞬时错误重试（F-02）

---

## 技术栈

| 层 | 技术 |
|---|---|
| 后端框架 | Spring Boot 4.2.0、Java 17 |
| 持久层 | MyBatis-Plus 3.5.18（分页、逻辑删除）、MySQL 8.4 |
| 数据库迁移 | Flyway（`V1`–`V19`，启动时自动执行） |
| 认证 | jjwt 0.12.6，HS256，24 小时有效期 |
| 对象存储 | MinIO Java SDK 8.6.0（预签名直传、公开只读桶） |
| API 文档 / 生成 | springdoc-openapi 3.2.1、Orval 8.48 |
| 视频处理 | FFmpeg / FFprobe（宿主机安装，路径可配置） |
| 前端框架 | React 19.3、Vite 8.4、TypeScript 7 |
| 路由与状态 | react-router-dom 7.18、TanStack Query 5.108、axios |
| UI | shadcn/ui（radix-nova）、Radix UI、Tailwind CSS 4.3、lucide-react |
| 媒体交互 | danmu.js（弹幕）、react-easy-crop（头像裁剪） |
| 测试与检查 | JUnit 5 + Mockito + MockMvc、Vitest、oxlint |

---

## 目录结构

```
bilibili/
├── backend/                     Spring Boot 4.2 服务（端口 8080）
│   └── src/main/
│       ├── java/com/example/backend/
│       │   ├── controller/  service/  mapper/  entity/
│       │   ├── dto/  vo/  common/  config/  security/
│       │   ├── storage/  processing/  scheduler/  event/  generator/
│       └── resources/
│           ├── application.yaml
│           ├── mapper/*.xml              自定义 SQL
│           └── db/migration/V1__…V19__    Flyway 迁移
├── frontend/                    React 19 + Vite 8（端口 5173）
│   └── src/
│       ├── pages/               13 个页面（首页、详情、上传、后台…）
│       ├── components/  contexts/  lib/
│       └── api/generated/       Orval 生成，禁止手改
├── docs/                        技术文档（见下方“文档”）
├── assets/                      本地媒体种子数据
├── docker-compose.yml           MySQL 8.4 + MinIO
└── AGENTS.md                    面向 AI 协作的仓库约定
```

数据流：前端 SPA → `/api/**`（JWT）→ Spring Boot → MySQL / MinIO；上传走预签名直传，转码由后端异步任务调用 FFmpeg 完成，产物写回 MinIO。

---

## 本地端口

| 服务 | 端口 | 说明 |
|---|---|---|
| 前端 Vite | 5173 | `npm run dev` |
| 后端 API | 8080 | `mvn spring-boot:run` |
| MySQL | 3306 | 容器 `bilibili-mysql` |
| MinIO API | 9000 | 桶 `bilibili-media`，匿名只读 |
| MinIO Console | 9001 | 管理界面 |

---

## 快速开始

**前置条件**：JDK 17、Node.js 20+、Docker Desktop、FFmpeg（加入 PATH 或用 `VIDEO_FFMPEG_PATH` 指定）。

```bash
# 1. 启动基础设施（MySQL + MinIO）
docker compose up -d

# 2. 启动后端（首次启动自动执行 Flyway 迁移）
cd backend
mvn spring-boot:run

# 3. 启动前端
cd frontend
npm install
npm run dev
```

打开 `http://localhost:5173` 即可访问；接口文档见 `http://localhost:8080/v3/api-docs`。

需要更新前端接口类型时（后端须已运行）：

```bash
cd frontend
npm run api:generate
```

---

## 主要配置项

均为环境变量，未设置时使用本地开发默认值（见 `backend/src/main/resources/application.yaml`）。

| 变量 | 默认 | 说明 |
|---|---|---|
| `MYSQL_HOST` / `MYSQL_PORT` / `MYSQL_DATABASE` | `localhost` / `3306` / `bilibili` | 数据库连接 |
| `MYSQL_USERNAME` / `MYSQL_PASSWORD` | `root` / `root` | 本地容器默认口令 |
| `JWT_SECRET` | 本地测试用默认值 | **生产必须替换** |
| `MINIO_ENDPOINT` | `http://localhost:9000` | MinIO 地址 |
| `MINIO_ACCESS_KEY` / `MINIO_SECRET_KEY` | `bilibili` / `bilibili123456` | 本地容器默认口令 |
| `MINIO_BUCKET` / `MINIO_PUBLIC_BASE_URL` | `bilibili-media` / `http://localhost:9000` | 桶名与公开直链前缀 |
| `VIDEO_FFMPEG_PATH` / `VIDEO_FFPROBE_PATH` | `ffmpeg` / `ffprobe` | 宿主机可执行文件路径 |
| `VIDEO_PROCESSING_MAX_CONCURRENT` | `2` | 转码并发数 |
| `VIDEO_PROCESSING_MAX_ATTEMPTS` | `3` | 转码失败重试次数 |

---

## 页面路由

`/` 首页 · `/video/:id` 视频详情 · `/space/:userId` UP 主主页 · `/search` 搜索 · `/login` 登录注册
`/upload` 投稿 · `/submissions` 我的投稿 · `/favorites` 我的收藏 · `/history` 观看历史
`/following` `/followers` 关注与粉丝 · `/notifications` 通知 · `/profile` 个人资料
`/admin/danmaku-reports` 举报审核后台 · `*` 404

---

## 测试与检查

```bash
cd backend  && mvn test        # JUnit 5 + Mockito + standalone MockMvc
cd frontend && npm run test    # Vitest
cd frontend && npm run lint    # oxlint
cd frontend && npm run build   # tsc -b && vite build
```

---

## 文档

| 文档 | 内容 |
|---|---|
| [`docs/README.md`](docs/README.md) | 文档导航与阅读路线 |
| [`docs/implemented-features.md`](docs/implemented-features.md) | 已实现功能清单（唯一功能准） |
| [`docs/tech-stack.md`](docs/tech-stack.md) | 技术栈与实际版本 |
| [`docs/architecture.md`](docs/architecture.md) | 系统架构、模块依赖与全局约束 |
| [`docs/database.md`](docs/database.md) | 表结构、索引与 ER 关系 |
| [`docs/api.md`](docs/api.md) | 接口约定、鉴权边界与端点目录 |
| [`docs/modules/`](docs/modules) | 各业务模块实现细节 |

---

## 说明

- 本项目用于学习与技术交流，默认口令（`root/root`、`bilibili123456`）仅供本地开发，部署到公网前请全部替换。
- 仓库暂未添加开源许可证，默认保留所有权利；如需二次分发请先联系作者。
- 媒体素材位于 `assets/`，仅供本地演示，不代表任何第三方授权内容。
