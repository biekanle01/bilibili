# 视频弹幕网站技术文档

本项目是一个前后端分离的视频弹幕网站：后端为 Spring Boot 单体服务，前端为 React SPA，媒体文件存放在 MinIO，业务数据存放在 MySQL。本目录是项目的技术参考文档入口，目标不是记录开发过程，而是帮助后续开发者快速回答「用了什么技术、怎么实现、代码在哪里、改哪里、会影响谁」。

## 1. 文档组成

### 1.1 全局文档

| 文档 | 职责 |
|---|---|
| [README.md](./README.md) | 文档导航与查阅路线 |
| [tech-stack.md](./tech-stack.md) | 前端、后端、数据库、存储、构建与测试技术的实际版本和用途 |
| [architecture.md](./architecture.md) | 系统整体架构、模块划分、模块依赖、全局技术约束、模块文档索引 |
| [database.md](./database.md) | Flyway 迁移机制、表清单、核心字段、索引、ER 关系与变更规则 |
| [api.md](./api.md) | API 契约、鉴权边界、接口分类、全局异常、OpenAPI 与 Orval 生成机制 |

### 1.2 模块文档

| 模块 | 覆盖范围 | 文档 |
|---|---|---|
| 账号 | 注册、登录、JWT 认证、当前用户、个人资料、头像、角色、个人主页 | [modules/account.md](./modules/account.md) |
| 视频 | 视频列表、搜索、分类、详情、播放量、自定义播放器 | [modules/video.md](./modules/video.md) |
| 投稿与媒体 | 预签名上传、MinIO 存储、FFmpeg 转码、投稿管理（编辑/删除）、上传任务清理 | [modules/upload.md](./modules/upload.md) |
| 互动 | 评论与回复、点赞、收藏、关注、我的收藏、关注/粉丝列表 | [modules/interaction.md](./modules/interaction.md) |
| 弹幕 | 时间窗加载、danmu.js 渲染、发送、设置、本人删除、举报入口与接口 | [modules/danmaku.md](./modules/danmaku.md) |
| 观看历史 | 服务端历史、匿名本地进度、续播决策、删除与清空 | [modules/history.md](./modules/history.md) |
| 通知 | 四类站内通知、事务提交后创建、未读数轮询、已读 | [modules/notification.md](./modules/notification.md) |
| 内容治理与管理后台 | `USER/ADMIN/SUPER_ADMIN` 角色、管理首页统计、管理员只读列表、管理员弹幕举报审核、管理员用户管理与封禁、管理员评论管理与操作记录、管理员视频下架与恢复 | [modules/moderation.md](./modules/moderation.md) |

## 2. 按任务查阅

| 开发任务 | 优先查阅 |
|---|---|
| 了解整个项目 | 本文档 → [architecture.md](./architecture.md) |
| 新增业务模块 | [architecture.md](./architecture.md) → [tech-stack.md](./tech-stack.md) → 相关模块文档 |
| 修改现有业务模块 | [architecture.md](./architecture.md) → 对应模块文档 |
| 修改 API | [api.md](./api.md) → 对应模块文档 |
| 修改数据库结构 | [database.md](./database.md) → 对应模块文档 |
| 升级依赖或更换技术 | [tech-stack.md](./tech-stack.md) → 受影响模块文档 |
| 排查前端交互/播放器/弹幕问题 | 对应模块文档 → 前端代码入口 |
| 排查权限/401/403 | [api.md](./api.md) 鉴权章节 → [modules/moderation.md](./modules/moderation.md) |

不需要每次开发都阅读全部文档，根据任务范围选择相关文档即可。

## 3. 从文档定位代码

项目采用固定分层，文档中的代码入口均使用仓库相对路径：

| 区域 | 路径 |
|---|---|
| 后端 REST 入口 | `backend/src/main/java/com/example/backend/controller/` |
| 后端业务逻辑 | `backend/src/main/java/com/example/backend/service/` 与 `service/impl/` |
| 数据访问 | `backend/src/main/java/com/example/backend/mapper/` 与 `backend/src/main/resources/mapper/*.xml` |
| 实体 / DTO / VO | `backend/src/main/java/com/example/backend/{entity,dto,vo}/` |
| 安全与认证 | `backend/src/main/java/com/example/backend/security/`、`config/SecurityConfig.java` |
| 对象存储 | `backend/src/main/java/com/example/backend/storage/` |
| 视频处理 | `backend/src/main/java/com/example/backend/processing/` |
| 数据库迁移 | `backend/src/main/resources/db/migration/` |
| 前端页面 | `frontend/src/pages/` |
| 前端组件 | `frontend/src/components/` |
| 前端路由 | `frontend/src/router/index.tsx` |
| 前端纯逻辑 | `frontend/src/lib/` |
| 前端请求封装 | `frontend/src/lib/axios.ts` |
| 生成 API（禁止手改） | `frontend/src/api/generated/` |

## 4. 文档与代码不一致时

1. **以当前代码、配置和 Flyway 迁移为准**，文档作为导航和参考。
2. 发现不一致时，在完成当前开发任务的同时修正对应文档。
3. 不要仅凭历史 PRD 或旧阶段文档推断当前实现；历史资料只用于理解决策背景。
4. 无法从代码核实的信息，明确标注「待核实」，不要猜测。
5. 不把计划中的能力写成已实现。

## 5. 文档维护约定

- 新增业务模块：先判断是否需要独立模块文档；需要时在 `docs/modules/` 新建，并更新 [architecture.md](./architecture.md) 的模块索引与本文档的模块表。
- 修改模块技术方案或长期有效的实现方式：更新对应模块文档。
- 修改数据库：更新 [database.md](./database.md)。
- 修改 API 或鉴权边界：更新 [api.md](./api.md)。
- 新增/升级技术依赖：更新 [tech-stack.md](./tech-stack.md)。
- 不要把所有模块的详细实现继续堆进 [architecture.md](./architecture.md)。
- 功能完成状态与测试记录仍以 [implemented-features.md](./implemented-features.md) 为准，本文档体系不重复维护进度信息。

## 6. 历史资料

旧版架构归档、阶段设计、ADR、PRD 与路线图已移入 [archive/](./archive/README.md)，仅作为历史决策参考，不再作为当前技术实现的事实来源。
