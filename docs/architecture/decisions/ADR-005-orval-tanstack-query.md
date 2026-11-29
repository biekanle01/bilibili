# ADR-005：Orval 生成 API 客户端 + TanStack Query 管理服务端状态

- 状态：已采纳（生效中）
- 日期：2026-11-28（主 PRD 技术栈锁定）
- 性质：【原始设计】——主 PRD 第 2 章。

## 背景

前后端分离下，手写 fetch 与类型易漂移；多功能阶段需要一致的缓存/失效/乐观更新策略。

## 采用的方案

- springdoc 暴露 `/v3/api-docs`；Orval（`frontend/orval.config.ts`）生成 `src/api/generated/` hooks/类型，mutator 指向统一 axios 实例。**生成目录禁手改**，`npm run api:generate` 重生成（需后端运行）。
- TanStack Query 管理服务端状态：查询键含业务参数（videoId/窗口/分页/搜索条件）， mutation 后失效相关缓存；弹幕窗口 5min 缓存、历史 staleTime 0 等按场景配置。
- axios 统一解包 `{code,message,data}`、业务码抛错、401 白名单清理。

## 考虑过的替代方案

无正式评估记录。【事后分析】替代为手写 fetch+SWR/RTK Query；选 Orval+TanStack 因类型从 OpenAPI 单一来源生成、缓存策略灵活、与 React 19 生态契合。

## 采用原因

消除前后端类型漂移（多 Agent 协作关键）；声明式缓存减少手写状态管理。

## 影响和代价

- API 变更必须重生成 Orval，否则前端类型滞后。
- 生成依赖后端运行，离线开发受限。
- 缓存失效策略分散在各页面，需约定（见各阶段文档）。
- 乐观更新（关注/点赞）需手工回滚逻辑（lib/*-state.ts）。

## 当前状态

生效中。详见[阶段四](../phases/phase-04-engineering.md)、[系统架构 §9](../system-overview.md)。