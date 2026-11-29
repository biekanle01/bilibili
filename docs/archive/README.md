# 历史资料归档

本目录保存项目早期与开发过程中的历史资料，**仅用于理解设计背景和历史决策，不作为当前技术实现的事实来源**。

## 归档内容

| 路径 | 内容 |
|---|---|
| [architecture/](./architecture/README.md) | 旧版系统架构总览、数据库设计、API 目录、阶段设计（phase-01～phase-10）、ADR-001～ADR-009 |
| [prd/](./prd/) | F-13 弹幕、F-17 通知的历史 PRD |
| [features/](./features/) | F-18 开发期实现说明 |
| [development-plan/](./development-plan/) | 历史迭代任务拆分 |
| [roadmap.md](./roadmap.md) | 历史路线图与候选功能评估 |
| [implemented-features-f17-snippet.md](./implemented-features-f17-snippet.md) | F-17 并行开发期的文档合并建议（已整合） |

## 使用原则

- 当前技术参考文档位于上级目录：[docs/README.md](../README.md)、[tech-stack.md](../tech-stack.md)、[architecture.md](../architecture.md)、[database.md](../database.md)、[api.md](../api.md)、[modules/](../modules/)。
- 功能完成状态与测试记录以 [implemented-features.md](../implemented-features.md) 为准。
- 历史 ADR 中的长期有效决策已吸收到当前全局文档或模块文档；历史文档中的“MVP”仅表示当时的开发阶段，不是项目正式名称。
- 归档文档中的相对链接指向归档内部资料；如与当前代码不一致，以当前代码、配置和 Flyway 迁移为准。
- 不要基于归档文档描述的实现细节直接改造代码；先核对当前文档与代码。
