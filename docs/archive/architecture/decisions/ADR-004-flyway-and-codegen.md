# ADR-004：Flyway 版本化迁移 + MyBatis-Plus 代码生成

- 状态：已采纳（生效中）
- 日期：2026-11-28 起（主 PRD 工程约定 + AGENTS.md 强制规则）
- 性质：【原始设计】（主 PRD/AGENTS.md）+【实际实现】演进（`74ff7dd` 逻辑删除 Integer 化）。

## 背景

多功能阶段持续加表加列，需要可追溯、不可篡改的 schema 演进，并消除 Entity/Mapper/Service 样板手写成本与漂移。

## 采用的方案

- Flyway `V{n}__{description}.sql`，启动自动执行；**已应用迁移不可改**，变更走下一版本（当前 V14，下一 V15）。
- 新表/新列：先迁移 → `generator/CodeGenerator.java`（Velocity 引擎）生成 Entity/Mapper/XML/Service/ServiceImpl；env `DB_PASSWORD`/`CODE_INCLUDE_TABLES`/`CODE_LOGIC_DELETE_COLUMN`。
- 生成器跳过已存在文件，Controller 生成禁用；Controller/DTO/VO/业务/事务/测试手写。
- 逻辑删除统一 `is_deleted TINYINT`（0/1），MyBatis-Plus 全局过滤；`74ff7dd` 将实体字段 Boolean→Integer 并适配生成器。

## 考虑过的替代方案

无正式评估记录。【事后分析】替代为 Liquibase（XML 抽象更重）或手写 DDL（无版本约束）；选手写 SQL + Flyway 因直观、与 MySQL 方言一致。

## 采用原因

schema 演进可审计、可重放；样板自动生成保证风格一致；业务与样板分离降低误覆盖风险。

## 影响和代价

- 迁移含数据回填（V6/V9/V11/V14），重放依赖当时数据状态。
- 生成器依赖运行中的 DB；误删业务文件后重跑可能被模板覆盖（无保护标记）。
- 全库无外键（约定），一致性靠业务层。
- 文档版本提示易滞后（AGENTS.md "currently V12" 已过期）。

## 当前状态

生效中，V1–V14 全部应用。详见[阶段四](../phases/phase-04-engineering.md)、[数据库设计](../database-design.md)。