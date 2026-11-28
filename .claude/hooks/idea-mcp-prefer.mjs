#!/usr/bin/env node
/**
 * MCP 优先调用 Hook（Trae / Claude Code 双端兼容）
 *
 * 覆盖三类 MCP 服务器：
 *  1. intellij-idea：文件读取、代码搜索、构建、运行配置
 *  2. docker：容器、镜像、网络、卷
 *  3. maven：依赖版本与元数据查询
 *
 * 触发事件：
 *  - SessionStart：注入三类 MCP 的优先级规则、依赖源码查看、验收边界与固定运行配置名称
 *  - PreToolUse：拦截应改用 MCP 的命令行操作（含服务启动、HTTP 请求、JAR 解包/反编译）
 *
 * 设计约束：
 *  - 仅使用两端都支持的通用字段（command / timeout / matcher / stdin / stdout / 退出码）
 *  - 仅依赖 Node 内置模块，跨平台（Windows / macOS / Linux 均可运行）
 *  - 始终以退出码 0 结束，通过 stdout JSON 控制行为
 */

const RUN_CONFIG_BACKEND = 'Backend';
const RUN_CONFIG_FRONTEND = 'Frontend Dev';

const POLICY = `# MCP 优先调用规则（由 Hook 注入）

本项目强制启用三类 MCP 服务器，所有能力必须优先通过 MCP 工具完成。

## 1. IntelliJ IDEA MCP（服务名 \`intellij-idea\`）
- 项目结构 / 模块 / 依赖：get_project_modules、get_project_dependencies、list_directory_tree
- 按文件名查找：search_file
- 文本 / 正则 / 符号搜索：search_text、search_regex、search_symbol
- 读取文件内容：read_file
- 符号定义、文档、引用与调用链：get_symbol_info、analyze_calls
- 代码检查、错误与警告：get_file_problems、lint_files
- 构建 / 编译：build_project
- 运行配置：get_run_configurations、execute_run_configuration
- 新建文件、重命名、格式化、整理导入：create_new_file、rename_refactoring、reformat_file、optimize_imports
- Git 状态与仓库：git_status、get_repositories
- 数据库连接、对象与查询：list_database_connections、list_schema_objects、preview_table_data、execute_sql_query

## 2. Docker MCP（服务名 \`docker\`）
- 所有 Docker 操作必须使用 mcp_docker_* 工具：
  list_containers、run_container、create_container、recreate_container、start_container、stop_container、remove_container、
  fetch_container_logs、list_images、pull_image、push_image、build_image、remove_image、
  list_networks、create_network、remove_network、list_volumes、create_volume、remove_volume
- 禁止 docker / docker-compose / podman 命令行。
- 当前开发数据库容器：bilibili-mysql（MySQL 8.4，宿主端口 3306）。

## 3. Maven MCP（服务名 \`maven\`）
- 依赖版本 / 最新版本 / 是否存在：mcp_maven_get_latest_release、mcp_maven_check_maven_version_exists、mcp_maven_list_maven_versions
- Maven 编译 / 构建：mcp_intellij-idea_build_project
- 依赖树 / 工程依赖：mcp_intellij-idea_get_project_dependencies
- 禁止 mvn / mvnw / gradle / gradlew 命令行。

## 服务启动（强制）
- 后端：只能通过 IDEA Run Configuration「${RUN_CONFIG_BACKEND}」启动。
- 前端：只能通过 IDEA Run Configuration「${RUN_CONFIG_FRONTEND}」启动。
- 启动前先用 mcp_intellij-idea_get_run_configurations 确认配置存在，
  再调用 mcp_intellij-idea_execute_run_configuration（configurationName 为上述名称）。
- 禁止 mvn spring-boot:run、npm run dev、npm start、vite、java -jar 等命令行启动方式。

## 第三方依赖源码查看（强制）
- 需要查看第三方依赖的实现时，必须用 IDEA MCP read_file 读取对应 JAR 内的类源码。
- 优先读取 sources.jar 中的原始源码；没有 sources.jar 时，读取 class 内容并由 IDE 反编译。
- 示例：read_file("jar://C:/Users/<user>/.m2/repository/io/minio/minio/8.6.0/minio-8.6.0-sources.jar!/io/minio/MinioClient.java")
- 定位类与方法先用 search_symbol；查看定义与文档用 get_symbol_info；查看调用关系用 analyze_calls。
- 禁止使用 javap、jar tf、unzip、7z 等命令解包或反编译 JAR。
- 禁止仅凭方法签名、方法名或记忆猜测依赖行为；必须以源码或反编译内容为依据。

## 验收边界与后端验证（强制）
- Agent 不自行验收功能，不得宣布功能通过；最终验收由用户完成。
- 启动服务后只输出待用户验收的功能清单（以后端为主），包含入口地址、可观察结果、对应接口与数据库预期数据。
- 后端自检必须覆盖完整链路：数据库 → 后端接口 → 返回数据。
- 数据库用 IDEA 数据库工具核对；接口请求必须使用项目内 .http 文件（http/backend-api.http），通过 IDEA HTTP Client / 运行配置执行。
- 禁止 curl / wget / Invoke-RestMethod / Invoke-WebRequest / irm / iwr / httpie / xh，以及 node / python 内联脚本直接发 HTTP 请求。

## 工具命名（必须先检测，不要假设）
- Trae：mcp_intellij-idea_<tool>、mcp_docker_<tool>、mcp_maven_<tool>
- Claude Code：mcp__intellij-idea__<tool>、mcp__docker__<tool>、mcp__maven__<tool>
- 以当前会话实际暴露的工具名为准；找不到时先确认 MCP 连接状态，再考虑回退。

## 硬性规则
1. MCP 能做 → 必须优先用 MCP。
2. 禁止用 cat / head / tail / grep / rg / find / ls / sed / awk / Get-Content / Select-String 等命令查看文件、搜索代码、分析项目结构。
3. 禁止用 docker / docker-compose 命令行替代 Docker MCP。
4. 禁止用 mvn / mvnw / gradle 命令行替代 Maven MCP、build_project 或 IDEA 运行配置。
5. 禁止用命令行启动前后端服务，必须使用 IDEA Run Configuration。
6. 禁止用 curl / wget / Invoke-RestMethod / Invoke-WebRequest 等命令行发后端请求，必须使用 IDEA HTTP 文件。
7. Agent 不得自行宣布功能验收通过，验收结论只能由用户给出。
8. 已经通过 MCP 拿到的信息，不要再用命令行重复获取。
9. 若命令被 PreToolUse Hook 拦截，请改用对应 MCP 工具，不要改写命令绕过。
10. 查看第三方依赖实现必须用 read_file 读取 JAR 源码或反编译内容，禁止仅凭方法签名猜测。`;

const SHELL_TOOLS = /^(Bash|RunCommand)$/i;

/** 仅用于“读取/搜索/列目录”的命令名（大小写不敏感） */
const READ_ONLY_COMMANDS = new Set([
  'cat',
  'head',
  'tail',
  'less',
  'more',
  'grep',
  'rg',
  'ag',
  'ack',
  'find',
  'fd',
  'ls',
  'dir',
  'tree',
  'sed',
  'awk',
  'wc',
  'type',
  'findstr',
  'get-content',
  'get-childitem',
  'select-string',
  'get-item',
  'resolve-path',
  'pwd',
]);

const DOCKER_COMMANDS = new Set(['docker', 'docker-compose', 'podman']);
const MAVEN_COMMANDS = new Set(['mvn', 'mvnw', 'gradle', 'gradlew']);
const HTTP_CLIENT_COMMANDS = new Set([
  'curl',
  'wget',
  'invoke-restmethod',
  'invoke-webrequest',
  'irm',
  'iwr',
  'httpie',
  'xh',
  'http',
  'https',
]);
const SCRIPT_COMMANDS = new Set(['node', 'python', 'python3', 'py']);
const HTTP_SCRIPT_PATTERN =
  /(\bfetch\s*\(|\baxios\b|\brequests\.|\burllib\b|http\.client|https\.request|invoke-restmethod|invoke-webrequest)/i;
const DEPENDENCY_INSPECT_COMMANDS = new Set([
  'javap',
  'jar',
  'unzip',
  '7z',
  '7za',
  'tar',
  'expand-archive',
]);
const JAR_TARGET_PATTERN = /\.jar\b|\.m2[\\/]|sources\.jar/i;

const REASONS = {
  'read-only':
    '该命令属于文件查看/代码搜索/目录遍历，IDEA MCP 已提供等价能力。' +
    '请改用 IDEA MCP：read_file、search_file、search_text、search_regex、search_symbol、list_directory_tree。' +
    '命名以当前会话实际工具名为准（Trae: mcp_intellij-idea_*，Claude Code: mcp__intellij-idea__*）。',
  docker:
    'Docker 操作必须使用 Docker MCP 工具（mcp_docker_*）：list_containers、run_container、start_container、' +
    'stop_container、fetch_container_logs、list_images、build_image 等。禁止 docker / docker-compose 命令行。' +
    '当前开发数据库容器为 bilibili-mysql。',
  maven:
    'Maven 命令行已被禁用。依赖版本查询请用 mcp_maven_*；编译构建请用 mcp_intellij-idea_build_project；' +
    '依赖分析请用 mcp_intellij-idea_get_project_dependencies；服务启动请用 IDEA Run Configuration。',
  'backend-start':
    `后端服务启动必须使用 IDEA Run Configuration「${RUN_CONFIG_BACKEND}」。` +
    '请调用 mcp_intellij-idea_get_run_configurations 确认配置，再调用 mcp_intellij-idea_execute_run_configuration' +
    `（configurationName="${RUN_CONFIG_BACKEND}"）。禁止 mvn spring-boot:run / java -jar 等命令行启动。`,
  'frontend-start':
    `前端服务启动必须使用 IDEA Run Configuration「${RUN_CONFIG_FRONTEND}」。` +
    '请调用 mcp_intellij-idea_get_run_configurations 确认配置，再调用 mcp_intellij-idea_execute_run_configuration' +
    `（configurationName="${RUN_CONFIG_FRONTEND}"）。禁止 npm run dev / npm start / vite 等命令行启动。`,
  'http-request':
    '后端接口请求必须使用项目内 .http 文件（http/backend-api.http），通过 IDEA HTTP Client / 运行配置执行：' +
    '先用 get_run_configurations(filePath) 获取请求运行点，再用 execute_run_configuration(filePath, line) 触发。' +
    '禁止 curl / wget / Invoke-RestMethod / Invoke-WebRequest / irm / iwr / httpie / xh 及 node / python 内联脚本发请求。',
  'dependency-inspect':
    '查看第三方依赖实现必须使用 IDEA MCP read_file 读取 JAR 内的类源码：优先 sources.jar 原始源码，' +
    '没有 sources.jar 时读取 class 内容由 IDE 反编译。' +
    '示例：read_file("jar://C:/Users/<user>/.m2/repository/io/minio/minio/8.6.0/minio-8.6.0-sources.jar!/io/minio/MinioClient.java")。' +
    '定位类先用 search_symbol，查看定义用 get_symbol_info，查看调用关系用 analyze_calls。' +
    '禁止 javap / jar tf / unzip / 7z 解包或反编译 JAR，也禁止仅凭方法签名猜测实现。',
};

async function readStdin() {
  // 异步读取 stdin，避免 Windows 下同步读管道出现 EAGAIN
  const chunks = [];
  for await (const chunk of process.stdin) chunks.push(chunk);
  const raw = Buffer.concat(chunks).toString('utf8');
  if (!raw.trim()) return {};
  try {
    return JSON.parse(raw);
  } catch {
    return {};
  }
}

function baseCommandName(token) {
  const cleaned = String(token || '').replace(/^["']|["']$/g, '');
  const base = cleaned.split(/[\\/]/).pop() || cleaned;
  return base.replace(/\.(exe|cmd|bat|ps1)$/i, '').toLowerCase();
}

/** 去掉环境变量赋值与 PowerShell 调用运算符，并拆开 cmd / powershell / bash -c 包装 */
function normalizeSegment(segment) {
  let text = segment.trim();
  // POSIX 风格环境变量前缀：FOO=bar cmd ...
  text = text.replace(/^(?:[A-Za-z_][A-Za-z0-9_]*=(?:"[^"]*"|'[^']*'|\S+)\s+)+/, '');
  // PowerShell 调用运算符：& 'path\mvn.cmd' ...
  text = text.replace(/^&\s+/, '');

  for (let round = 0; round < 3; round += 1) {
    const tokens = text.split(/\s+/);
    const first = baseCommandName(tokens[0]);
    if (!['cmd', 'powershell', 'pwsh', 'bash', 'sh', 'zsh'].includes(first)) break;
    const rest = tokens.slice(1);
    const flagIndex = rest.findIndex((token) => /^(\/c|-c|-command)$/i.test(token));
    if (flagIndex < 0) break;
    text = rest
      .slice(flagIndex + 1)
      .join(' ')
      .replace(/^["']|["']$/g, '')
      .trim();
  }

  return text;
}

function commandSegments(command) {
  return command
    .split(/\|\||&&|[;|\n]/)
    .map((segment) => normalizeSegment(segment))
    .filter(Boolean);
}

function classify(segment) {
  const lower = segment.toLowerCase();
  const tokens = segment.split(/\s+/);
  const first = baseCommandName(tokens[0]);

  // 前端服务启动
  if (['npm', 'pnpm', 'yarn', 'bun'].includes(first)) {
    const sub = (tokens[1] || '').toLowerCase();
    if (sub === 'run' && /^(dev|start|preview)$/.test((tokens[2] || '').toLowerCase())) {
      return 'frontend-start';
    }
    if (['dev', 'start', 'preview'].includes(sub)) return 'frontend-start';
  }
  if (first === 'vite' || (first === 'npx' && /\bvite\b/.test(lower))) {
    // vite build / optimize 属于构建，不拦截
    if (/\bvite\b\s+(build|optimize)\b/.test(lower)) return null;
    return 'frontend-start';
  }

  // 后端服务启动
  if (/spring-boot:run\b/.test(lower)) return 'backend-start';
  if (first === 'java' && /(^|\s)-jar(\s|$)/.test(lower)) return 'backend-start';

  if (DOCKER_COMMANDS.has(first)) return 'docker';
  if (MAVEN_COMMANDS.has(first)) return 'maven';
  if (first === 'javap' || first === 'jar') return 'dependency-inspect';
  if (DEPENDENCY_INSPECT_COMMANDS.has(first) && JAR_TARGET_PATTERN.test(segment)) {
    return 'dependency-inspect';
  }
  if (HTTP_CLIENT_COMMANDS.has(first)) return 'http-request';
  if (SCRIPT_COMMANDS.has(first) && HTTP_SCRIPT_PATTERN.test(segment)) return 'http-request';
  if (READ_ONLY_COMMANDS.has(first)) return 'read-only';
  return null;
}

async function main() {
  const input = await readStdin();
  const event = input.hook_event_name || '';

  if (event === 'SessionStart') {
    process.stdout.write(POLICY + '\n');
    return;
  }

  if (event !== 'PreToolUse') return;

  const toolName = String(input.tool_name || input.llm_tool_name || '');
  if (!SHELL_TOOLS.test(toolName)) return;

  const toolInput = input.tool_input || {};
  const command = String(toolInput.command || '').trim();
  if (!command) return;

  const segments = commandSegments(command);
  let category = null;
  for (const segment of segments) {
    const matched = classify(segment);
    if (matched) {
      category = matched;
      break;
    }
  }

  // 引号内的 ; | 会被拆段，脚本命令需再对整条命令做一次 HTTP 检测
  if (!category && segments.length > 0) {
    const first = baseCommandName(segments[0].split(/\s+/)[0]);
    if (SCRIPT_COMMANDS.has(first) && HTTP_SCRIPT_PATTERN.test(command)) {
      category = 'http-request';
    }
  }
  if (!category) return;

  const reason = REASONS[category];

  process.stdout.write(
    JSON.stringify({
      hookSpecificOutput: {
        hookEventName: 'PreToolUse',
        permissionDecision: 'deny',
        permissionDecisionReason: reason,
        additionalContext: reason,
      },
    }),
  );
}

main().then(() => {
  process.exitCode = 0;
});
