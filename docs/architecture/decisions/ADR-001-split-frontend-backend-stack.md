# ADR-001：前后端分离与 Spring Boot + React 技术栈

- 状态：已采纳（生效中）
- 日期：2026-11-28（主 PRD v1.0 锁定）
- 性质：【原始设计】——`git show f7db646^:docs/prd-mvp-video-browse-play.md` 第 2 章明确记录。

## 背景

从零构建 B 站类 MVP，需要确定整体架构与语言/框架，使后续多个功能阶段（可能由不同 Agent 会话开发）产出一致代码。

## 采用的方案

- 前后端分离：Spring Boot 4.2（Java 17）REST 后端 + React 19 + Vite + TypeScript SPA。
- 后端：MyBatis-Plus + MySQL 8 + Flyway + Spring Security/JWT + MinIO SDK。
- 前端：TanStack Query + Orval + shadcn/ui + Tailwind。
- 统一 `{code,message,data}` 契约，ID 字符串化。

## 考虑过的替代方案

PRD 未记录对其他栈的正式评估；选型理由为"团队熟悉、生态成熟、开发体验好"。【事后分析】未考虑单体模板渲染（如 Thymeleaf）或 Next.js SSR，因 MVP 以交互型 SPA 为主且团队栈偏 Java+React。

## 采用原因

- 团队既有技能匹配，降低 MVP 风险。
- 分离架构使前后端可并行开发、独立部署。
- OpenAPI→Orval 消除前后端类型漂移，适配多 Agent 协作。

## 影响和代价

- 需要维护两套构建/测试体系与 CORS/代理配置。
- 前端依赖后端运行才能生成 API（Orval）。
- SPA 首屏与 SEO 弱于 SSR（MVP 可接受）。
- 技术栈版本较新（Spring Boot 4.2 / React 19 / Vite 8 / TS 7），升级与兼容需持续关注。

## 当前状态

生效中，全部阶段遵循。详见[阶段一](../phases/phase-01-foundation-video-media.md)、[阶段四](../phases/phase-04-engineering.md)。