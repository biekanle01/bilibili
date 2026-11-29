# ADR-003：无状态 JWT 认证（否决 Session+Redis）

- 状态：已采纳（生效中；**存在一处实现偏离，见下**）
- 日期：2026-11-28（账号 PRD v2.1，含已确认决策 Q-06）
- 性质：【原始设计】——`git show f7db646^:docs/prd-user-account.md`。

## 背景

评论/点赞/收藏/上传等写操作需要可信身份。MVP 需选择会话机制。

## 采用的方案

- 无状态 JWT（HS256，jjwt），24h 过期，**无 refresh token**。
- BCrypt 密码（强度 10 可配置）；登录失败统一 40101 防枚举。
- Spring Security STATELESS + 自定义 `JwtAuthenticationFilter` + `RestAuthenticationEntryPoint`（401 JSON）。
- 前端 token 存 localStorage；`PROTECTED_URL_PREFIXES` 白名单 401 才清登录态。
- 决策 Q-06：`JWT_SECRET` 必须环境变量注入，缺失/弱密钥启动失败，**禁止 yaml 默认回退值**。

## 考虑过的替代方案（PRD 明确否决）

- Session + Redis：PRD 记录"MVP 不引入 Redis，水平扩展简单"，否决。
- HttpOnly Cookie：PRD 记录接受 localStorage 的 XSS 风险换取实现简单（生产化应改 Cookie）。

## 采用原因

无状态便于扩展、不引入 Redis；统一错误码防用户枚举。

## 影响和代价

- 无法服务端主动吊销 token（过期前一直有效）。
- localStorage XSS 风险（已接受）。
- 无角色字段，管理员能力缺失（F-13 审核 P1 前置）。
- **实现偏离（已确认）**：`application.yaml` 存在 `${JWT_SECRET:f07-local-test-secret-0123456789abcdef}`，且 `JwtProperties` 仅校验长度≥32/非全同字符，该默认值可通过校验——**违反 Q-06 与 implemented-features §4.2/§8**。漏配 env 会使用源码公开密钥。修复需改代码（本次任务不改），详见[阶段二 §8](../phases/phase-02-account-profile.md)。

## 当前状态

生效中；密钥回退偏离待修复。401 白名单已随互动功能扩展（弹幕/历史写尚未纳入）。