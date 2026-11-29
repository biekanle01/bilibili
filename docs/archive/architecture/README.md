# Bilibili MVP 历史设计与架构文档总索引

> 本套文档是对 F-01～F-18 已完成功能的**历史设计还原与当前架构归档**，供未来系统升级、重构、扩展时快速定位"当初为什么这样设计、实际怎么实现、改造从哪入手、会影响什么"。
> 准确性原则：区分【原始设计】（Git 历史 PRD 可证）、【实际实现】（当前代码）、【事后分析】（推断，明确标注）。文档与代码冲突时**以代码为当前实现依据**并记录冲突；不修改业务代码、迁移与 `implemented-features.md`。
> 功能进度的唯一事实源仍是 [docs/implemented-features.md](../../implemented-features.md)；本套文档不替代它。

## 1. 系统级文档入口

| 文档 | 内容 |
|---|---|
| [系统架构总览](./system-overview.md) | 整体架构、技术栈、模块关系、媒体/认证/弹幕/历史/关注/通知架构、目录职责、依赖、关键约束、技术债务汇总（18 节 + Mermaid） |
| [数据库设计](./database-design.md) | 12 张业务表逐字段、索引/唯一约束/CHECK、ER 图、V1–V17 迁移历史、一致性约束、扩展兼容性 |
| [API 设计索引](./api-catalog.md) | 全部已实现 API（路径/方法/鉴权/请求/返回/Controller→Service/前端调用），按业务模块分组 |

## 2. 阶段设计文档入口

| 阶段 | 文档 | 覆盖功能 | 原始设计资料 |
|---|---|---|---|
| 阶段一 | [项目基础与视频浏览播放、媒体存储](./phases/phase-01-foundation-video-media.md) | F-01、F-02 | ✅ 完整（主 PRD + MinIO PRD + 验收文档） |
| 阶段二 | [账号体系与个人资料](./phases/phase-02-account-profile.md) | F-03、F-06 | F-03 ✅（账号 PRD v2.1）；F-06 ❌ 反向还原 |
| 阶段三 | [评论与点赞收藏互动系统](./phases/phase-03-interaction.md) | F-04、F-07、F-08 | F-04 ✅（评论 PRD）；F-07/F-08 ❌ 反向还原 |
| 阶段四 | [工程基建与开发工作流（贯穿）](./phases/phase-04-engineering.md) | F-05 | 部分 ✅（主 PRD 第 2/8 章、CLAUDE.md、AGENTS.md） |
| 阶段五 | [内容发现与视频上传](./phases/phase-05-discovery-upload.md) | F-09、F-10 | ❌ 反向还原 |
| 阶段六 | [视频转码处理与自定义播放器](./phases/phase-06-processing-player.md) | F-11、F-12 | ❌ 反向还原 |
| 阶段七 | [弹幕系统](./phases/phase-07-danmaku.md) | F-13、F-18 | ✅ 完整（F-13 PRD + next-iteration 计划）；F-18 为事后补充 |
| 阶段八 | [观看历史与继续观看](./phases/phase-08-watch-history.md) | F-14 | ❌ 反向还原 |
| 阶段九 | [UP 主个人主页与关注系统](./phases/phase-09-space-follow.md) | F-15 | ❌ 反向还原 |
| 阶段十 | [站内通知](./phases/phase-10-notification.md) | F-17 | ✅ 完整（F-17 PRD） |

> F-16 个人投稿管理在 `master` 已有实现与测试，但本套文档未单独建阶段文档；其能力记录在 [implemented-features.md](../../implemented-features.md) §22 与 [数据库设计](./database-design.md) V15、[API 目录](./api-catalog.md) §13。
> F-18 归入阶段七（弹幕治理），未机械新增阶段十一；独立补充文档 [F-18-admin-danmaku-moderation.md](./F-18-admin-danmaku-moderation.md) 保留为开发期记录。

### 阶段划分说明（与任务建议划分的差异）

任务初步建议 8 阶段；本套按**实际 Git 历史**调整为 10 阶段，依据：

- **F-05 独立为贯穿阶段**：工程基建非一次性交付，从初始提交持续到端口统一，影响所有阶段。
- **F-09 与 F-10 合并（阶段五）**：搜索页、V9 分类、V10 上传、上传页同在提交 `cf96825` 交付。
- **F-11 与 F-12 合并（阶段六）**：二者在独立分支/worktree 并行开发（F-12 提交 `6274d26` 早于 F-11 `3c8f076`），F-12 分支先合并 F-11（`cba998f`），是连续的生产—播放链路。
- **F-13 独立（阶段七）**：有独立 PRD/计划/分支/合并，自成一轮迭代。
- **F-18 不新增阶段**：它是对 F-13 举报能力的治理闭环（同一张 `video_danmaku_report` 表 + 管理员角色），归入阶段七；仅建独立补充文档，避免割裂弹幕架构。
- **F-17 独立为阶段十**：有独立 PRD、`V16` 迁移、独立前后端页面与轮询策略，且不属于既有阶段任一业务域。
- **F-16 不新增阶段**：它是创作者管理的延伸，代码落在既有 `video`/`video_upload_task` 体系，本文档仅在 [implemented-features.md](../../implemented-features.md) §22、数据库 V15 与 API §13 记录。
- F-04 提交时序在 F-03 与 F-06 之间，但按业务域归入互动阶段（阶段三），阶段二文档已注明时序。

## 3. 功能编号覆盖与状态（F-01～F-18 全覆盖）

| 功能 | 名称 | 状态 | 阶段 |
|---|---|---|---|
| F-01 | MVP 视频浏览与播放 | 已实现 | 一 |
| F-02 | MinIO 媒体存储接入 | 已实现 | 一 |
| F-03 | 登录注册与身份认证 | 已实现 | 二 |
| F-04 | 视频评论 | 已实现 | 三 |
| F-05 | 工程基建/API 规范 | 已实现（贯穿） | 四 |
| F-06 | 个人资料管理 | 已实现 | 二 |
| F-07 | 视频点赞 | 已实现 | 三 |
| F-08 | 视频收藏 | 已实现 | 三 |
| F-09 | 视频搜索与分类筛选 | 已实现 | 五 |
| F-10 | 视频上传与分类管理 | 已实现 | 五 |
| F-11 | 视频转码与处理 | 已实现 | 六 |
| F-12 | 自定义播放器体验增强 | 已实现 | 六 |
| F-13 | 弹幕系统 MVP | 已实现（举报审核由 F-18 补齐） | 七 |
| F-14 | 观看历史与继续观看 | 已实现 | 八 |
| F-15 | UP 主个人主页与关注系统 | **已实现**（bio 编辑为遗留项；投稿管理由 F-16 补齐） | 九 |
| F-16 | 个人投稿管理 | **已实现**（未单独建阶段文档） | — |
| F-17 | 站内通知与评论回复 | **已实现**（轮询，无实时推送） | 十 |
| F-18 | 管理员弹幕举报审核 | **已实现 MVP** | 七 |

## 4. 历史设计决策记录（ADR）

| ADR | 决策 | 性质 |
|---|---|---|
| [ADR-001](./decisions/ADR-001-split-frontend-backend-stack.md) | 前后端分离 + Spring Boot/React 栈 | 原始设计 |
| [ADR-002](./decisions/ADR-002-minio-public-read-storage.md) | MinIO 公开读存储 | 原始设计 |
| [ADR-003](./decisions/ADR-003-stateless-jwt-auth.md) | 无状态 JWT（含密钥回退偏离） | 原始设计 + 实现偏离 |
| [ADR-004](./decisions/ADR-004-flyway-and-codegen.md) | Flyway + 代码生成 | 原始设计 + 演进 |
| [ADR-005](./decisions/ADR-005-orval-tanstack-query.md) | Orval + TanStack Query | 原始设计 |
| [ADR-006](./decisions/ADR-006-ffmpeg-local-processing.md) | 进程内 FFmpeg + DB 状态机 | 事后整理 |
| [ADR-007](./decisions/ADR-007-danmujs-rest-danmaku.md) | REST 分段 + danmu.js（否决 WS/自研） | 原始设计 + 确认变更 |
| [ADR-008](./decisions/ADR-008-video-ownership-and-follow.md) | 视频归属 + 单向关注 | 事后整理 |
| [ADR-009](./decisions/ADR-009-watch-history-dual-track.md) | 观看历史双轨制 | 事后整理 |

## 5. 技术债务入口

- 汇总入口：[系统架构总览 §17](./system-overview.md)（按优先级分级）。
- 逐项论证：各阶段文档 **§8 当前架构限制与技术债务**（区分已确认/潜在/未验证）。
- 最高优先级：JWT yaml 默认密钥回退（[阶段二 §8](./phases/phase-02-account-profile.md)、[ADR-003](./decisions/ADR-003-stateless-jwt-auth.md)）。
- 已解决（本轮同步更新）：F-13 遗留的“无管理员角色、举报无处理闭环”已由 F-18 的 `USER/ADMIN` 最小角色 + 审核接口与后台页解决；F-17 已补评论回复。
- 新增债务：管理员授权依赖手工 SQL（无审计）、通知为轮询（未读最多延迟 60s）、`video_danmaku_report.status` 历史 `ACCEPTED` 值未被 V17 转换（待核实）。

## 6. 原始设计资料获取方式

早期 PRD 在 `f7db646`（2026-11-29 01:05）从工作区删除，但保留在 Git 历史：

```powershell
git show f7db646^:docs/prd-mvp-video-browse-play.md      # F-01 主 PRD v1.0
git show f7db646^:docs/prd-minio-media-storage.md        # F-02 MinIO PRD v1.0
git show f7db646^:docs/prd-user-account.md               # F-03 账号 PRD v2.1
git show f7db646^:docs/prd-video-comment.md              # F-04 评论 PRD v1.0
git show f7db646^:docs/acceptance-mvp-video-browse-play.md  # F-01/F-02 验收
git show 2cf24f9^:CLAUDE.md                              # 早期 Agent 工作流（已废止）
```

现行保留：[F-13 PRD](../prd/F-13-danmaku.md)、[F-17 PRD](../prd/F-17-notification.md)、[F-18 实现说明](../features/F-18-danmaku-moderation.md)、[roadmap](../roadmap.md)、[next-iteration 计划](../development-plan/next-iteration.md)。
**F-06/F-07/F-08/F-09/F-10/F-11/F-12/F-14/F-15/F-16 无原始 PRD**，对应阶段文档标注"原始设计资料缺失，根据当前代码反向还原"。
F-18 无独立 PRD，开发期沉淀了 `docs/features/F-18-danmaku-moderation.md` 与 `docs/architecture/F-18-admin-danmaku-moderation.md`，内容已整合进本文库，原文件保留作历史记录。

## 7. 文档阅读建议

- **快速接手项目**：本 README → [系统架构总览](./system-overview.md) → [数据库设计](./database-design.md) → [API 目录](./api-catalog.md)。
- **升级/重构某功能**：先读对应阶段文档 **§9 后续升级与改造指南**（先读文件/影响面/是否需迁移与生成/回归清单），再读 §8 债务与 §10 关联。
- **理解历史决策**：[decisions/](./decisions/) ADR；注意"事后整理"非历史决策过程。
- **改数据库**：[数据库设计 §3 迁移历史 + §5 兼容性](./database-design.md)；牢记 V1–V17 不可改，下一个可用版本 **V18**。
- **改 API**：[API 目录 §12 鉴权边界](./api-catalog.md)；新公开端点必须显式 matcher。
- **F-15 相关扩展**（主页装修/粉丝等级/大规模列表）：[阶段九 §9.1](./phases/phase-09-space-follow.md) 五问分析。
- **F-16/F-17/F-18 相关扩展**：投稿管理见 [implemented-features.md](../../implemented-features.md) §22 + [API 目录 §13](./api-catalog.md)；通知见 [阶段十](./phases/phase-10-notification.md)；举报审核见 [阶段七 §5.3](./phases/phase-07-danmaku.md) 与 [F-18 补充](./F-18-admin-danmaku-moderation.md)。
- **核对功能进度**：以 [implemented-features.md](../../implemented-features.md) 为准；本套文档记录的文档漂移见[阶段四 §7](./phases/phase-04-engineering.md)。

## 8. 长期维护规范

每完成一个重要功能阶段，必须同步：

1. 更新 [docs/implemented-features.md](../../implemented-features.md)（功能进度事实源）。
2. 更新/新增对应阶段设计文档，记录**本次实际实现与原始设计的差异**（保留历史，不覆盖旧设计）。
3. 数据库结构变化 → 更新 [数据库设计](./database-design.md)（表/索引/迁移历史）。
4. API 变化 → 更新 [API 目录](./api-catalog.md)。
5. 系统架构变化 → 更新 [系统架构总览](./system-overview.md)。
6. 新技术债务/设计约束 → 记入对应阶段 §8 与总览 §17。
7. 重要架构决策 → 新增/更新 ADR；**重要设计变化保留历史记录，必要时新增 ADR，不直接删除旧决策**。
8. 新增阶段文档后更新本 README 的入口表、功能覆盖表与阶段划分说明。

原则：文档记录系统**真实演进过程**，而非每次开发后用新设计覆盖旧设计。原始资料缺失须明确标注；推断须标【事后分析】；不得编造 Commit/日期/字段/接口/测试结果。

## 9. 本套文档清单

```text
docs/architecture/
├── README.md                  # 本索引
├── system-overview.md         # 系统架构总览
├── database-design.md         # 数据库设计
├── api-catalog.md             # API 目录
├── F-18-admin-danmaku-moderation.md  # F-18 开发期补充（已整合，保留历史）
├── phases/
│   ├── phase-01-foundation-video-media.md   # F-01 F-02
│   ├── phase-02-account-profile.md          # F-03 F-06
│   ├── phase-03-interaction.md              # F-04 F-07 F-08
│   ├── phase-04-engineering.md              # F-05
│   ├── phase-05-discovery-upload.md         # F-09 F-10
│   ├── phase-06-processing-player.md        # F-11 F-12
│   ├── phase-07-danmaku.md                  # F-13（含 F-18 补充）
│   ├── phase-08-watch-history.md            # F-14
│   ├── phase-09-space-follow.md             # F-15
│   └── phase-10-notification.md             # F-17
└── decisions/
    ├── ADR-001-split-frontend-backend-stack.md
    ├── ADR-002-minio-public-read-storage.md
    ├── ADR-003-stateless-jwt-auth.md
    ├── ADR-004-flyway-and-codegen.md
    ├── ADR-005-orval-tanstack-query.md
    ├── ADR-006-ffmpeg-local-processing.md
    ├── ADR-007-danmujs-rest-danmaku.md
    ├── ADR-008-video-ownership-and-follow.md
    └── ADR-009-watch-history-dual-track.md
```

F-16、F-17、F-18 均未新增 ADR：F-17 的“事务提交后创建通知”与 F-18 的“条件更新防并发 + 最小角色”属于既有 ADR-004 状态机、ADR-003 无状态 JWT 的局部延伸，未形成新的全局架构决策。若后续引入实时推送或完整 RBAC，应另立 ADR。