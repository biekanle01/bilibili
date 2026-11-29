# 阶段四：工程基建与开发工作流（F-05，贯穿全程）

> 信息源标注：【原始设计】= Git 历史可证；【实际实现】= 当前代码/配置；【事后分析】= 推断。
> F-05 不是一个一次性交付的功能，而是**贯穿所有阶段的工程约束体系**。本文档按时间线记录它的建立与演进，其他阶段文档中反复引用的"工程规范"均指向这里。
> 原始设计部分可证：主 PRD 第 2/8 章（技术栈与工程约定）、CLAUDE.md（早期 Agent 工作流，已删除）、AGENTS.md（现行）。

## 1. 阶段基本信息

| 项目 | 内容 |
|---|---|
| 阶段编号 | 阶段四 |
| 阶段名称 | 工程基建与开发工作流 |
| 涉及功能 | F-05（工程基建、API 规范、代码生成、测试体系、文档治理） |
| 开发时间 | 2026-11-28 22:50 起，持续演进至 11-29 05:07 |
| 当前状态 | 已实现并持续生效 |
| 关联 Git Commit | `afd40cd`（初始骨架）；`3ff79cb`（文档/HTTP 验收入库）；`2cf24f9`（删除 CLAUDE.md/.claude）；`f7db646`（删除 PRD，建立 implemented-features 单一事实源）；`a67123a`（删除 http 脚本）；`6e228e2`（新增 AGENTS.md）；`74ff7dd`（逻辑删除 Integer 化 + 生成器适配）；`8cea42a`（合并后文档修正）；`2e676a5`（统一端口 5173/8080） |
| 关联数据库迁移 | 全部 V1–V14 的命名与约束规范由本阶段定义 |
| 关联技术文档 | [implemented-features.md](../../../implemented-features.md) §8–§11；`AGENTS.md`（仓库根）；`git show 2cf24f9^:CLAUDE.md` |

## 2. 阶段目标与业务背景

- 让多个功能阶段（可能由不同 Agent 会话/分支并行开发）产出**风格一致、可互相集成**的代码。
- 核心手段：统一响应/异常/分页契约、Flyway 版本化迁移、代码生成器消除样板、Orval 消除前后端类型漂移、测试约定、文档单一事实源。
- 与业务阶段的关系：每个业务阶段都在本阶段定义的轨道上运行；本阶段的每次变更（如逻辑删除类型）都会波及后续所有阶段。

## 3. 原始设计方案【原始设计（部分）】

### 3.1 主 PRD 第 2/8 章（已确认）

- 技术栈锁定（见[阶段一](./phase-01-foundation-video-media.md) §3.1）。
- 工程约定：统一 `{code,message,data}`；ID 字符串化；分页 `PageResult`；Conventional Commits（中文）；`docs/` 存放文档。

### 3.2 早期 Agent 工作流：CLAUDE.md（已确认，已废止）

`git show 2cf24f9^:CLAUDE.md` 记录了一套**IDEA MCP 优先**的强约束工作流：

- 文件读写/搜索/构建/Docker/服务启动全部走 IDEA MCP 工具，禁止 CLI 等价操作（有 PreToolUse Hook 强制）。
- 后端接口验证只用 `http/backend-api.http` + IDEA HTTP Client，禁止 curl/Invoke-RestMethod。
- Agent 不自行验收，验收结论只能由用户给出。
- 该文件与 `.claude/`（settings + hook 脚本）在 `2cf24f9`（登录注册提交）中删除；`http/*.http` 在 `a67123a` 删除。

### 3.3 现行工作流：AGENTS.md（`6e228e2` 新增）

取代 CLAUDE.md：允许 `mvn`/`npm` 命令；定义代码生成强制规则、shadcn 强制规则、测试约定、安全配置约定。**工作流从"IDEA MCP 封闭工具链"转向"标准 CLI + 项目规则"**，这是有 Git 证据的重大工程决策转变。

## 4. 实际技术实现【实际实现】

### 4.1 后端基建组件

| 组件 | 路径（`backend/src/main/java/com/example/backend/`） | 职责 |
|---|---|---|
| `ApiResponse` / `ErrorCode` / `BusinessException` | `common/` | 统一响应 `{code,message,data}`；业务码枚举（0 成功；40001 参数、40003 敏感词、40101 未认证、40301 无权限、40401 不存在、40901/40902/40903/40904 冲突、42901 频控、50000 内部） |
| `GlobalExceptionHandler` | `common/GlobalExceptionHandler.java` | `@RestControllerAdvice`：BusinessException→对应 HTTP+码；参数校验→40001；兜底→50000（不泄露堆栈/DB 错误） |
| `PageResult` | `vo/PageResult.java` | `{list,page,size,total,hasMore}` |
| `MybatisPlusConfig` | `config/` | 分页插件 `PaginationInnerInterceptor`，**maxLimit=50** |
| 逻辑删除 | `application.yaml` mybatis-plus 全局配置 | `logic-delete-field: isDeleted`，1 删除/0 正常；`74ff7dd` 把实体字段从 Boolean 统一为 Integer |
| `CorsConfig` | `config/` | `allowed-origin-patterns` 默认 `http://localhost:*,http://127.0.0.1:*`（支持 worktree 多端口并行开发） |
| `OpenApiConfig` | `config/` | springdoc OpenAPI，`/v3/api-docs` 供 Orval 消费 |
| `SchedulingConfig` | `config/` | `@EnableScheduling`（F-11 处理轮询、F-15 上传清理共用） |
| `CodeGenerator` | `generator/CodeGenerator.java` | MyBatis-Plus Generator + **Velocity** 模板；env：`DB_PASSWORD`、`CODE_INCLUDE_TABLES`、`CODE_LOGIC_DELETE_COLUMN`；跳过已存在文件；Controller 生成禁用 |

### 4.2 前端基建

- `lib/axios.ts`：统一实例（baseURL `/api` 代理到 8080），响应解包、业务码抛错、401 白名单清理。
- `lib/query-client.ts`：TanStack Query 全局默认。
- `orval.config.ts`：从 `http://localhost:8080/v3/api-docs` 生成 `src/api/generated/`（**禁止手改**），mutator 指向统一 axios。
- shadcn/ui（radix-nova 风格，Tailwind v4）：当前 11 个组件 `alert/button/card/input/pagination/popover/progress/select/skeleton/slider/switch`（`frontend/src/components/ui/`），CLI 安装。
- 路由 `router/index.tsx`；路径别名 `@/`；`cn()` 类名工具。
- 测试：Vitest **node 环境（无 jsdom）**，只测 `src/lib/` 纯逻辑，22 个 `*.test.ts` 与源码同目录。

### 4.3 基础设施

- `docker-compose.yml`：MySQL 8.4（root/root，bilibili 库）+ MinIO（bilibili/bilibili123456，镜像锁定 `RELEASE.2025-09-07T16-13-09Z`，外部卷 minio-data）。
- Flyway：`V{n}__{description}.sql`，启动自动执行；**已应用迁移不可改**。
- 端口：后端 8080、前端 5173（`2e676a5` 统一；此前 worktree 曾用其他端口隔离）。

### 4.4 文档治理

- `f7db646` 起：`docs/implemented-features.md` 为**唯一功能进度事实源**，PRD 不再保留在工作区（Git 历史可查）。
- 每个功能提交同步更新该文档；合并后由 `8cea42a` 这类提交修正章节编号/端口。

## 5. 核心业务流程

### 5.1 新增一张表的标准链路（强制）

```mermaid
flowchart LR
    A[写 Vn+1 迁移] --> B[启动后端执行 Flyway]
    B --> C[CodeGenerator<br/>CODE_INCLUDE_TABLES=新表]
    C --> D[Entity/Mapper/XML/Service/ServiceImpl<br/>跳过已存在文件]
    D --> E[手写 Controller/DTO/VO/业务方法/测试]
    E --> F[后端运行中 → npm run api:generate]
    F --> G[前端使用生成的 hooks/类型]
    G --> H[更新 implemented-features.md]
```

### 5.2 请求契约链路

```mermaid
flowchart TD
    A[Controller 返回 ApiResponse.success] --> B[axios 拦截器解包 data]
    C[Service 抛 BusinessException] --> D[GlobalExceptionHandler]
    D --> E[HTTP 状态 + code + message]
    E --> F[axios 抛业务错误 → 前端按 code 分支处理]
```

## 6. 关键设计决策与技术选型

| 决策 | 依据 | 性质 |
|---|---|---|
| Flyway 版本化迁移、禁改已应用 | 主 PRD + AGENTS.md | 【原始设计】 |
| 代码生成器只生成样板、业务手写 | AGENTS.md 强制规则 | 【原始设计】（AGENTS.md 现行） |
| Orval 生成前端 API 层 | 主 PRD 技术栈 | 【原始设计】 |
| 逻辑删除 Integer 0/1 | `74ff7dd` 提交 | 【实际实现】演进决策 |
| 工作流从 IDEA MCP 转向 CLI+AGENTS.md | CLAUDE.md 删除 + AGENTS.md 新增的 Git 证据 | 【实际实现】；转变动机无记录，【事后分析】推测为降低工具链依赖、便于多 Agent/多环境协作 |
| 文档单一事实源 | `f7db646` | 【实际实现】 |
| Vitest 只测纯逻辑不测渲染 | 测试文件分布 + F-13 PRD §10.2 明确 | 【原始设计（F-13 PRD 确认）】+ 代码印证 |

## 7. 原始设计与实际实现的差异

| 对比项目 | 原始设计 | 实际实现 | 差异原因 |
|---|---|---|---|
| Agent 工作流 | CLAUDE.md：IDEA MCP 强制、禁 CLI、.http 验收入口 | AGENTS.md：mvn/npm CLI；http 脚本已删 | 有 Git 证据的主动废止 |
| 逻辑删除类型 | 初始实体 Boolean | Integer（`74ff7dd`） | 与生成器/DB TINYINT 对齐 |
| AGENTS.md 迁移版本提示 | "currently V12" | 实际已应用至 V14，下一版本 V15 | **AGENTS.md 滞后**（已确认） |
| AGENTS.md shadcn 清单 | 列 5 个组件 | 实际 11 个 | AGENTS.md 滞后（已确认） |
| implemented-features §10 | "启动执行 V1–V13" | V14 已存在（§6 自己列出） | 文档内部不一致（已确认） |
| CORS 描述 | implemented-features §8 "允许 http://localhost:5173" | 实际通配 `localhost:*`/`127.0.0.1:*` | worktree 端口隔离需要；文档滞后 |

## 8. 当前架构限制与技术债务

**已确认：**

1. 文档漂移：AGENTS.md 与 implemented-features 存在多处滞后（上表）。本套架构文档以代码为准并记录冲突，不修改原文档。
2. 无 CI 配置：仓库未见 CI 流水线文件，测试/构建全靠本地执行（roadmap 列为后续）。
3. 生成器与手写代码边界靠约定：生成器跳过已存在文件，但若误删业务文件后重跑会被模板覆盖（无保护标记）。
4. Orval 依赖后端运行：生成 API 必须先启动后端，离线开发受限。
5. 前端单 chunk >500KB（roadmap 记录），未做路由级代码分割。

**潜在风险（未验证）：**

- 多 worktree 并行时共用同一 MySQL/MinIO，迁移与种子数据可能互相干扰（CORS 通配是为并行开的口子，数据层未隔离）。
- 分页 maxLimit=50 是全局硬上限，未来大列表场景需评估。

## 9. 后续升级与改造指南

**先读文件：**

1. `AGENTS.md`（仓库根）—— 现行强制规则；注意其中滞后项以代码为准。
2. `backend/.../common/`（ApiResponse/ErrorCode/GlobalExceptionHandler）—— 改契约影响全站。
3. `backend/.../generator/CodeGenerator.java` + `application.yaml` —— 生成与配置。
4. `frontend/orval.config.ts`、`lib/axios.ts`、`lib/query-client.ts`。
5. `docker-compose.yml`、`backend/pom.xml`、`frontend/package.json`。

**影响面：**

- 改 `ErrorCode`/响应结构 → 全部 Controller、前端 axios 解包、全部测试。
- 改逻辑删除策略 → 全部表查询（MyBatis-Plus 自动过滤）+ 手写 XML 中的显式 `is_deleted=0`。
- 升级 Spring Boot/React 大版本 → 全量回归；先跑 `mvn test` + `npm run test` + `npm run build`。
- 新增 shadcn 组件 → CLI 安装并更新 AGENTS.md 清单（本次任务不改 AGENTS.md，仅记录）。

**升级前重点验证：** `mvn test`、`npm run test`、`npm run build`、`npm run lint`、Orval 生成无 diff 异常。

## 10. 关联关系

- 前置：无（与阶段一同生）。
- 为后续提供：全部阶段的工程轨道。
- 直接耦合：所有模块。特别是 `ErrorCode` 被每个 Service 引用；`auth-state.ts` 白名单被每个写功能扩展。
- 修改必须同步考虑：任何契约级改动都是全站改动，必须全量回归。

## 11. 验证与测试情况

- 后端 35 个测试类（清单见[系统架构文档](../system-overview.md) §测试），JUnit5+Mockito，Controller 用 standalone MockMvc。
- 前端 22 个纯逻辑测试文件（`src/lib/*.test.ts`）。
- 当前全量基线（roadmap F-15 节点记录，本次未重新执行）：后端 283 / 前端 177 通过。
- 未覆盖：集成测试（真实 DB/MinIO）、E2E、CI 自动化。
- 人工验收：无（工程基建随各功能验收间接覆盖）。