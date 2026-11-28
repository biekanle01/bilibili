# CLAUDE.md

本文件是本项目的**工具调用决策准则**。任何后续接入的 Agent（Trae、Claude Code、子 Agent、自动化脚本中的 AI 环节）都必须遵守。

## 0. 适用范围与优先级

- 生效范围：本项目（`c:\Users\33493\IdeaProjects\bilibili`）及所有子目录、所有会话、所有子 Agent。
- 优先级（高 → 低）：
  1. 用户在当次对话中的明确指令
  2. 本文件（CLAUDE.md）
  3. 通用工具使用习惯与默认偏好
- 当规则冲突时，以**更具体、更严格**的一条为准。

## 1. 核心规则：MCP 服务器工具优先（最高准则）

**在任何任务开始执行前，必须先检查当前会话已配置的 MCP 服务器工具；只要 MCP 工具能够覆盖当前需求，就必须使用 MCP 工具。**

1. **MCP 能做 → 只用 MCP。** 不得使用命令行、通用读取/搜索工具或任何等价能力重复实现。
2. **先匹配，后执行。** 禁止"先用命令行看看情况，再决定是否用 MCP"。
3. **一次获取，不复用命令行。** 已通过 MCP 获得的信息，禁止再用其他方式重复获取。
4. **组合调用。** 一个任务需要多种能力时，组合调用多个 MCP 工具，而不是退回通用工具做整体处理。
5. **仅当 MCP 无法覆盖时才回退。** 回退必须以第 4 节的明确场景为前提，并在回复中用一句话说明回退原因。
6. **不得绕过。** 若某次调用被 Hook 或权限拦截，必须改用对应 MCP 工具，禁止改写命令（例如加环境变量前缀、`bash -c`、`cmd /c`、换用等价命令）来规避。

## 2. 工具命名（必须先检测，禁止假设）

| 客户端 | 工具名前缀 | 示例 |
|---|---|---|
| Trae | `mcp_intellij-idea_` | `mcp_intellij-idea_read_file` |
| Trae | `mcp_docker_` / `mcp_maven_` | `mcp_docker_list_containers` / `mcp_maven_check_maven_version_exists` |
| Claude Code | `mcp__intellij-idea__` | `mcp__intellij-idea__read_file` |
| Claude Code | `mcp__docker__` / `mcp__maven__` | `mcp__docker__list_containers` / `mcp__maven__check_maven_version_exists` |

- 实际名称以**当前会话暴露的工具列表**为准。
- 若找不到预期工具：先确认 MCP 服务器连接状态，再决定是否回退；不得直接假定"不可用"。

## 3. 能力映射表：什么任务必须用 MCP

| 任务 | 必须使用的 MCP 工具 | 禁止的替代方式 |
|---|---|---|
| 读取文件内容 | `read_file` | `cat`、`head`、`tail`、`less`、`type`、`Get-Content` |
| 按文件名查找 | `search_file` | `find`、`ls`、`dir`、通配符遍历 |
| 文本搜索 | `search_text` | `grep`、`rg`、`findstr`、`Select-String` |
| 正则搜索 | `search_regex` | `grep -E`、`rg`、`awk` |
| 符号（类/方法/字段）搜索 | `search_symbol` | 用文本搜索猜测符号位置 |
| 符号定义与文档 | `get_symbol_info` | 阅读整文件人工推断 |
| 调用链 / 引用关系 | `analyze_calls` | `grep` 调用点、手动翻文件 |
| 查看第三方依赖实现 | `read_file` 读取 JAR 内类源码（优先 `sources.jar`；无源码时读 class 由 IDE 反编译），`search_symbol` 定位类 | `javap`、`jar tf`、`unzip`、`7z`、凭方法签名猜测实现 |
| 项目结构、目录树 | `list_directory_tree` | `tree`、`ls -R`、`dir /s` |
| 模块与依赖信息 | `get_project_modules`、`get_project_dependencies` | `npm ls`、`mvn dependency:tree` |
| 代码检查、错误、警告 | `get_file_problems`、`lint_files` | 手工运行 linter 后读文本 |
| 编译 / 构建工程 | `build_project` | `mvn compile`、`mvn package`、手工执行编译器命令 |
| Docker 容器 / 镜像 / 网络 / 卷 | `mcp_docker_list_containers`、`run_container`、`create_container`、`start_container`、`stop_container`、`fetch_container_logs`、`list_images`、`pull_image`、`build_image`、`list_networks`、`list_volumes` 等 | `docker`、`docker compose`、`podman` CLI |
| Maven 依赖版本与元数据 | `mcp_maven_check_maven_version_exists`、`get_latest_release`、`list_maven_versions` | `mvn dependency:tree`、手工查询仓库 |
| 启动后端服务 | `get_run_configurations` + `execute_run_configuration`（`Backend`） | `mvn spring-boot:run`、`java -jar`、在命令行启动 |
| 启动前端服务 | `get_run_configurations` + `execute_run_configuration`（`Frontend Dev`） | `npm run dev`、`npm start`、`vite`、`npx vite` |
| 运行程序 / 测试入口 | `get_run_configurations`、`execute_run_configuration` | 手动拼装启动命令 |
| 新建文件 | `create_new_file` | `echo >`、`New-Item`、`touch` |
| 重命名符号 | `rename_refactoring` | 文本替换、`sed` |
| 格式化、整理导入 | `reformat_file`、`optimize_imports` | 手工调整缩进/导入顺序 |
| Git 状态、仓库 | `git_status`、`get_repositories` | `git status`、`git remote -v` |
| 数据库结构、查询 | `list_database_connections`、`list_database_schemas`、`list_schema_objects`、`get_database_object_description`、`preview_table_data`、`execute_sql_query` | 外部 SQL 客户端、手写连接脚本 |
| 后端接口请求与验证 | 项目内 `.http` 文件（`http/backend-api.http`）+ IDEA HTTP Client；用 `get_run_configurations(filePath)` 获取请求运行点，再用 `execute_run_configuration(filePath, line)` 执行 | `curl`、`wget`、`Invoke-RestMethod`、`Invoke-WebRequest`、`irm`、`iwr`、`httpie`、`xh`、node/python 内联请求脚本 |
| 当前打开文件、定位文件 | `get_all_open_file_paths`、`open_file_in_editor` | 凭记忆猜测路径 |

## 4. 允许回退到通用工具的明确场景

只有以下情况可以使用终端、命令行或其他通用能力，且必须简要说明原因：

1. **MCP 无对应能力**：依赖安装（`npm/yarn/pnpm install`）、前端打包（`npm run build`）、执行测试、`git commit/push`、包管理、文件系统批量操作等。
2. **MCP 连接不可用**：服务器未连接、工具未暴露、调用报连接类错误。
3. **超出项目范围**：目标路径不在项目或依赖源码范围内，MCP 明确无法读取。
4. **MCP 构建不覆盖的场景**：仅限前端打包等 `build_project` 不适用的任务。

> Docker、Maven、前后端服务启动均已由 MCP 覆盖，**不属于**允许回退的场景。

> 注意：`execute_terminal_command` 属于 MCP 工具，但在有专用 MCP 工具（如 `read_file`、`search_text`）可覆盖时，**不得**用它代替专用工具。

## 5. 禁止行为清单

- 禁止为"探查"而先用 `cat`/`grep`/`ls`/`find` 等命令。
- 禁止通过包装或改写命令绕过 Hook 拦截。
- 禁止同一信息既用 MCP 又用命令行获取。
- 禁止假设 MCP 工具名或参数结构；不确定时先查看工具定义。
- 禁止在 MCP 可用但未尝试的情况下直接回退。
- 禁止用 `docker` / `docker-compose` CLI 替代 Docker MCP。
- 禁止用 `mvn` / `mvnw` / `gradle` CLI 替代 Maven MCP、`build_project` 或 IDEA Run Configuration。
- 禁止用命令行启动前后端服务（`mvn spring-boot:run`、`npm run dev`、`npm start`、`vite`、`java -jar`）。
- 禁止用 `curl`、`wget`、`Invoke-RestMethod`、`Invoke-WebRequest`、`irm`、`iwr`、`httpie`、`xh` 以及 node/python 内联脚本向后端发请求，统一使用 IDEA HTTP 文件。
- 禁止用 `javap`、`jar tf`、`unzip`、`7z` 等命令解包或反编译第三方 JAR；必须用 `read_file` 读取 `sources.jar` 或让 IDE 反编译 class。
- 禁止仅凭方法签名、方法名或记忆猜测第三方依赖的行为，必须以源码或反编译内容为依据。
- 禁止 Agent 自行宣布功能验收通过；验收结论只能由用户给出。

## 6. 执行决策流程

1. **盘点**：确认当前会话可用的 MCP 服务器与工具名称。
2. **匹配**：按第 3 节映射表判断任务是否被覆盖。
3. **调用**：优先用 MCP 工具完成任务；多能力任务组合调用。
4. **失败处理**：参数错误则修正参数重试；连接/不可用错误则确认状态后再考虑回退。
5. **回退**：仅在满足第 4 节条件时回退，并说明原因。
6. **汇报**：结果中不重复堆砌已获取的信息。

## 7. Hook 加固说明

本项目已配置 `PreToolUse` Hook（`.claude/settings.json` + `.claude/hooks/idea-mcp-prefer.mjs`），覆盖三类 MCP：

- **IDEA MCP**：拦截文件读取、代码搜索、目录遍历类命令。
- **Docker MCP**：拦截所有 `docker` / `docker-compose` / `podman` CLI。
- **Maven MCP**：拦截所有 `mvn` / `mvnw` / `gradle` CLI。
- **服务启动**：拦截 `mvn spring-boot:run`、`npm run dev`、`npm start`、`vite`、`java -jar`，强制使用 IDEA Run Configuration。
- **HTTP 请求**：拦截 `curl` / `wget` / `Invoke-RestMethod` / `Invoke-WebRequest` / `irm` / `iwr` / `httpie` / `xh` 及 node/python 内联请求脚本，强制使用 IDEA HTTP 文件。
- **依赖源码查看**：拦截 `javap`、`jar`、`unzip`、`7z`、`Expand-Archive` 等 JAR 解包/反编译命令，强制用 `read_file` 读取 `sources.jar` 或由 IDE 反编译 class。
- **验收边界**：SessionStart 注入“Agent 不自行验收、最终验收由用户完成”的规则，并要求后端按数据库 → 接口 → 返回数据链路自检。

固定运行配置：`Backend`（Spring Boot）、`Frontend Dev`（npm dev），文件位于 `.idea/runConfigurations/`。
标准启动链路：`get_run_configurations` → `execute_run_configuration`。
被拦截时：**改走 MCP，不要改写命令绕过**。

## 8. 维护

- 当前实测环境：IntelliJ IDEA MCP Server 2026.3，传输方式 stdio，共 40 个工具。
- MCP 服务器：`intellij-idea`（stdio，40 工具）、`docker`（容器/镜像/网络/卷）、`maven`（版本与元数据查询）。
- 固定运行配置：`Backend`（Spring Boot）、`Frontend Dev`（npm dev）。
- MCP 服务器或工具集发生变化时，同步更新本文件第 2、3 节。
- 本文件与 Hook 规则冲突时，以本文件为准并同步修正 Hook。

## 9. 交付物格式

- 文档类交付物（PRD、方案、说明等）一律使用 **Markdown**，放在 `docs/` 目录。
- **禁止生成 HTML 文件**，除非用户在当次对话中明确要求。

## 10. 验收边界与后端验证链路

### 10.1 验收边界

- Agent **不自行验收功能**，不得宣布功能通过或验收完成。
- Agent 职责：启动前后端服务（IDEA Run Configuration）→ 完成后端完整链路自检 → 输出给用户的待验收功能清单（以后端为主）。
- 待验收清单需包含：入口地址、可观察结果、对应接口、数据库预期数据。

### 10.2 后端完整链路验证

必须覆盖：**数据库数据 → 后端接口 → 返回数据**。

1. 数据库：使用 IDEA 数据库 MCP 工具（`execute_sql_query`、`preview_table_data`、`list_schema_objects` 等）核对表结构与数据。
2. 接口：维护 `http/backend-api.http`，通过 IDEA HTTP Client 执行请求；执行入口用 `get_run_configurations(filePath)` 获取请求运行点，再用 `execute_run_configuration(filePath, line)` 触发。
3. 禁止使用 `curl`、`wget`、`Invoke-RestMethod`、`Invoke-WebRequest`、`irm`、`iwr`、`httpie`、`xh` 及 node/python 内联脚本发请求（由 PreToolUse Hook 强制）。
4. 请求覆盖：列表分页、详情、播放量自增、参数校验失败、404 等。
5. 自检结果只作为交接信息，最终验收由用户完成。

