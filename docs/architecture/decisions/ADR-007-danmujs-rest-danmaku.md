# ADR-007：弹幕采用 REST 分段加载 + danmu.js 渲染（否决 WebSocket 与自研引擎）

- 状态：已采纳（生效中）
- 日期：2026-11-29（F-13 PRD `e1d8abe`；实现 `9df8f0d`）
- 性质：【原始设计】（REST 方案，F-13 PRD §1.3/§4.4）+ **已确认的设计变更**（渲染引擎由自研改 danmu.js，PRD 顶部实现说明追认）。

## 背景

B 站核心互动弹幕。主 PRD 早期曾设想 WebSocket 实时弹幕；F-13 规划（next-iteration.md F-13-06 / PRD §7.3）曾设计自研 rAF 渲染引擎 `danmaku-engine.ts`。

## 采用的方案

- **传输**：REST + 30s 时间窗分段加载（`GET /videos/{id}/danmaku?fromMs&toMs&limit≤500`），当前窗口+预取下一窗口，TanStack Query 5min 缓存；不做 WebSocket/SSE/Redis。
- **渲染**：`danmu.js@1.2.1`（MIT），`lib/danmaku-renderer.ts` 适配器封装；`DanmakuLayer` 渲染在 VideoPlayer `children`，`video.currentTime` 为唯一时钟，seek 清空重加载。
- **写入**：服务端校验（1–100 码点/敏感词/8 色/字号枚举/时间≤时长+1s）+ 频控（间隔 1s、5min 20 条、30s 重复）→ 42901/40003。
- **设置**：localStorage `bilibili:danmaku-settings:v1`，含类型开关与精简模式（PRD 原列 P1，MVP 已实现）。

## 考虑过的替代方案

- WebSocket 实时推送：F-13 PRD §1.3 明确否决（MVP 不引入）。
- 自研 rAF 引擎：计划/PRD §7.3 原方案，**落地改为 danmu.js**；变更动机无记录，【事后分析】推测为降低渲染引擎开发与维护成本、复用成熟轨道/碰撞逻辑。

## 采用原因

REST 分段满足"按时间看弹幕"且无新中间件；danmu.js 提供现成渲染能力。

## 影响和代价

- 非实时：他人新弹幕需刷新/窗口重载才可见（MVP 取舍）。
- 单窗口 500 条截断（hasMore 不翻页），高密度丢失展示。
- danmu.js 渲染黑盒，轨道策略不可深度定制。
- 频控查 DB（每次发送 3 查询），无 Redis。
- PRD 正文（§7.3 自研引擎、§6.4 reason 1–200/幂等举报）与实现不一致，以代码为准（见[阶段七 §7](../phases/phase-07-danmaku.md)）。

## 当前状态

生效中。实时化需新 ADR。详见[阶段七](../phases/phase-07-danmaku.md)。