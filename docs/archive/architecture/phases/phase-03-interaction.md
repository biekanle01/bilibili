# 阶段三：评论与点赞收藏互动系统（F-04、F-07、F-08）

> 信息源标注：【原始设计】= Git 历史 PRD 可证；【实际实现】= 当前代码；【事后分析】= 推断。
> F-04 有完整原始 PRD；**F-07、F-08 原始设计资料缺失，根据当前代码反向还原**（二者结构高度同构，可互相印证）。

## 1. 阶段基本信息

| 项目 | 内容 |
|---|---|
| 阶段编号 | 阶段三 |
| 阶段名称 | 评论与点赞收藏互动系统 |
| 涉及功能 | F-04（视频评论）、F-07（视频点赞）、F-08（视频收藏） |
| 开发时间 | F-04：2026-11-29 01:02；F-07：02:08；逻辑删除类型重构：02:15；F-08：02:26 |
| 当前状态 | 均已实现 |
| 关联 Git Commit | `c1cc667`（评论，含评论 PRD）；`6e228e2`（点赞，**新增 AGENTS.md**）；`74ff7dd`（refactor: 逻辑删除字段 Boolean→Integer + CodeGenerator 适配）；`7dd099a`（收藏） |
| 关联数据库迁移 | `V5__create_video_comment_table.sql`、`V7__create_video_like_table.sql`、`V8__create_video_favorite_table.sql` |
| 关联技术文档 | 评论 PRD：`git show f7db646^:docs/prd-video-comment.md`（v1.0）；现行记录：[implemented-features.md](../../../implemented-features.md) §5、§13、§14 |

## 2. 阶段目标与业务背景

- 让"看视频"变成"参与视频"：评论（内容互动）、点赞（轻量表态）、收藏（个人内容库）。
- 依赖阶段二的身份认证：三者写操作全部要求 Bearer JWT；读操作公开。
- 为后续提供：F-08 收藏列表是 F-14 历史页的同类"个人内容页"范式；F-15 关注关系直接复用点赞/收藏的 upsert+软删除幂等模式；F-13 弹幕复用敏感词与频率控制思路。
- 本阶段还完成一次工程重构（`74ff7dd`）：逻辑删除字段统一为 `Integer`（0/1），CodeGenerator 模板适配——影响此后所有生成代码（见[阶段四](./phase-04-engineering.md)）。

## 3. 原始设计方案

### 3.1 F-04【原始设计】（评论 PRD v1.0）

- 范围：**单层平铺评论**，明确不做楼中楼回复、点赞评论、置顶、@、表情。
- 规则：内容 1–500 字符；按时间倒序分页；发表/删除需登录；删除仅作者本人（软删除）；列表公开。
- 安全修复（PRD 明确记录）：此前 `SecurityConfig` 对 `/api/videos/**` **全方法** permitAll，导致评论写接口匿名可访问；本阶段改为 `GET /api/videos/**` 公开 + `POST /api/videos/*/play` 公开，其余受保护。**这是项目第一次安全边界修正**。
- API：`GET/POST /api/videos/{videoId}/comments`、`DELETE /api/comments/{commentId}`。

### 3.2 F-07 / F-08【原始设计资料缺失，根据当前代码反向还原】

无 PRD。从 V7/V8 与代码还原的设计意图（推断）：

- 点赞/收藏是"用户×视频"的二元状态，天然幂等 → 唯一约束 + `INSERT ... ON DUPLICATE KEY UPDATE` 复活软删行，避免先查后写竞态。
- 取消 = 软删除（保留历史行，再次操作复活），不物理删除。
- 计数实时 `COUNT`，不做冗余计数字段（与 F-01 播放量冗余字段形成对比）。【事后分析】推测因 MVP 量级下 COUNT 足够，避免计数一致性维护。
- 收藏额外提供"我的收藏列表"（F-07 无"我的点赞列表"）。

## 4. 实际技术实现【实际实现】

### 4.1 后端组件与职责

| 功能 | Controller | Service（`service/impl/`） | Mapper XML |
|---|---|---|---|
| 评论 | `CommentController`：GET/POST `/api/videos/{videoId}/comments`、DELETE `/api/comments/{commentId}` | `CommentServiceImpl`：`pageComments`、`createComment`（`@Transactional`）、`deleteComment`（`@Transactional`，非本人 `40301`） | MyBatis-Plus 条件查询为主 |
| 点赞 | `LikeController`：GET/POST/DELETE `/api/videos/{videoId}/like` | `VideoLikeServiceImpl`：`getStatus(videoId, Long userId)`、`like`/`unlike`（`@Transactional`） | `VideoLikeMapper.xml`：`upsertLike`、`softDeleteLike`、`countByVideoId`、`countActive` |
| 收藏 | `FavoriteController`：GET/POST/DELETE `/api/videos/{videoId}/favorite`、GET `/api/users/me/favorites` | `VideoFavoriteServiceImpl`：`getStatus`、`favorite`/`unfavorite`（`@Transactional`）、`pageFavorites` | `VideoFavoriteMapper.xml`：`upsertFavorite`、`softDeleteFavorite`、`countByVideoId`、`countActive`、`selectFavoriteVideos`（JOIN video） |

关键逻辑：

- 写操作先校验视频存在（`40401`），再 upsert/软删；重复点赞/收藏幂等（不报错、不重复计数）。
- GET 状态接口公开：未登录返回 `{liked:false, likeCount}`（userId 可空）。
- 评论创建校验视频存在 + 内容 1–500；删除校验作者。
- 事务边界：单表单行写，`@Transactional` 包裹；无跨服务调用。

### 4.2 前端

- `components/video/CommentSection.tsx`：评论分页、发表、删除本人评论；**F-15 追加**评论作者头像/昵称链接到 `/space/{userId}`。
- `VideoDetailPage.tsx`：集成 `components/video/VideoLikeButton.tsx`、`VideoFavoriteButton.tsx`，`useMutation` + 失效相关 query 缓存；未登录点击跳登录回跳。
- `pages/FavoritesPage.tsx`（`/favorites`）：收藏分页列表。
- `lib/favorite-state.ts`：收藏状态纯逻辑（有 `favorite-state.test.ts`）。
- 401 白名单（`auth-state.ts`）覆盖评论/点赞/收藏写方法。

### 4.3 数据库

| 表 | 唯一约束 | 索引 | 说明 |
|---|---|---|---|
| `video_comment`（V5） | 无 | `idx_comment_video_list (video_id, is_deleted, created_at DESC, id DESC)` | content VARCHAR(500)；无唯一约束（允许重复评论） |
| `video_like`（V7） | `uk_like_video_user (video_id, user_id)` | `idx_like_video_count (video_id, is_deleted)` | 视频维度计数 |
| `video_favorite`（V8） | `uk_favorite_user_video (user_id, video_id)` | `idx_favorite_user_list (user_id, is_deleted, created_at DESC, id DESC)`、`idx_favorite_video_count (video_id, is_deleted)` | 用户维度列表 + 视频维度计数 |

注意 V7 与 V8 唯一键列序相反：点赞以视频为先（计数场景），收藏以用户为先（列表场景）——【事后分析】与各自主查询方向一致。

## 5. 核心业务流程

### 5.1 点赞/收藏幂等切换（实际 SQL 模式）

```mermaid
flowchart TD
    A[POST /like 或 /favorite] --> B{视频存在?}
    B -->|否| E[404/40401]
    B -->|是| C["INSERT ... ON DUPLICATE KEY UPDATE is_deleted=0<br/>(upsertLike / upsertFavorite)"]
    C --> D[返回最新状态+计数]
    A2[DELETE /like 或 /favorite] --> C2["UPDATE is_deleted=1<br/>WHERE video_id=? AND user_id=? AND is_deleted=0"]
    C2 --> D
```

### 5.2 评论发表与删除

```mermaid
sequenceDiagram
    participant FE as CommentSection
    participant BE as CommentController/ServiceImpl
    participant DB as video_comment
    FE->>BE: POST /videos/{id}/comments (Bearer, content)
    BE->>DB: 校验视频存在
    BE->>DB: INSERT comment(user_id=当前用户)
    BE-->>FE: CommentVO
    FE->>BE: DELETE /comments/{cid} (Bearer)
    BE->>DB: selectById → 校验 user_id==当前用户
    alt 非本人
        BE-->>FE: 403/40301
    else 本人
        BE->>DB: 逻辑删除
        BE-->>FE: code 0
    end
```

## 6. 关键设计决策与技术选型

| 决策 | 依据 | 性质 |
|---|---|---|
| 平铺评论不做回复 | 评论 PRD 明确非目标 | 【原始设计】 |
| 写接口鉴权收紧（GET-only 公开） | 评论 PRD 记录的安全修复 | 【原始设计】已确认 |
| upsert+软删除幂等模式 | V7/V8 唯一键 + Mapper XML | F-07/F-08 无 PRD，【事后分析】还原；该模式被 F-14 历史、F-15 关注直接复用 |
| 实时 COUNT 不冗余计数 | Mapper `countByVideoId` | 【事后分析】MVP 取舍；与播放量冗余字段策略不一致是历史演进结果 |
| 逻辑删除 Integer 统一 | `74ff7dd` 提交信息 | 【实际实现】工程决策，见阶段四 |

## 7. 原始设计与实际实现的差异

| 对比项目 | 原始设计 | 实际实现 | 差异原因 |
|---|---|---|---|
| 评论安全边界 | PRD 前：`/api/videos/**` 全方法公开 | GET-only 公开 + play POST 公开 | F-04 主动修复（PRD 有记录） |
| 点赞/收藏计数 | 主 PRD P2 曾规划 Redis 计数器 | MySQL 实时 COUNT | 放弃 Redis（无当时变更记录，【事后分析】） |
| F-07/F-08 其余细节 | 无原始资料 | 以代码为准 | 原始设计资料缺失 |
| 评论作者入口 | PRD 无个人主页概念 | F-15 后评论作者可点击进空间 | 后续阶段叠加 |

## 8. 当前架构限制与技术债务

**已确认：**

1. 实时 COUNT：`countByVideoId` 每次状态查询都扫描计数索引；热门视频高频访问下是潜在热点（当前量级无问题）。
2. 评论无回复/点赞/置顶：产品能力缺口（PRD 明确非目标，升级需新表或 parent_id）。
3. 无"我的点赞列表"：点赞只有视频维度计数，用户维度不可查（收藏有）。
4. 评论/点赞/收藏均无内容审核（评论无敏感词校验——弹幕有，评论没有；已确认 `CommentServiceImpl` 未调用 `SensitiveWordChecker`）。

**潜在风险（未验证）：**

- 软删除行无限累积（点赞/取消反复操作复活同一行，不会膨胀；但评论删除行保留）。
- 收藏列表 `selectFavoriteVideos` JOIN video：视频被逻辑删除后收藏列表行为需确认（SQL 含 video.is_deleted 过滤）。

## 9. 后续升级与改造指南

**先读文件：**

1. `resources/mapper/VideoLikeMapper.xml`、`VideoFavoriteMapper.xml` —— upsert/软删/计数 SQL 范式，新增互动关系（如投币）照此模板。
2. `service/impl/CommentServiceImpl.java`、`VideoLikeServiceImpl.java`、`VideoFavoriteServiceImpl.java`。
3. `config/SecurityConfig.java` —— 新互动写端点默认受保护，公开读需显式 matcher。
4. 前端 `CommentSection.tsx`、`VideoDetailPage.tsx`、`lib/favorite-state.ts`。

**影响面：**

- 新增互动类型 → 新表（V15+）+ CodeGenerator + 新 Controller/Service + Orval + 详情页按钮区 + `auth-state.ts` 白名单。
- 改计数为冗余字段 → 需迁移回填 + 事务内同步更新 + 并发测试；影响所有状态 GET 接口。
- 评论加回复 → `video_comment` 加 parent_id（新迁移）+ 分页 SQL 重写 + 前端楼层组件。
- 评论加敏感词 → 复用 `SensitiveWordChecker`，注意与弹幕错误码语义区分（40003）。

**升级前重点验证：** 重复点赞/收藏幂等、取消后再操作复活、非本人删除 403、匿名写 401、收藏列表分页、评论倒序分页。

## 10. 关联关系

- 前置：阶段一（video 锚点）、阶段二（鉴权）。
- 为后续提供：幂等关系写范式（F-14/F-15 复用）；个人内容页范式（F-14 历史页同构）。
- 直接耦合：F-15 评论区用户链接；F-13 复用敏感词库；`auth-state.ts` 白名单。
- 修改必须同步考虑：动互动状态接口需回归详情页按钮、收藏页、401 白名单测试。

## 11. 验证与测试情况

| 测试 | 覆盖 |
|---|---|
| `CommentServiceImplTest`、`CommentControllerTest` | 发表/删除/权限/404/401 |
| `VideoLikeServiceImplTest`、`LikeControllerTest` | 幂等、计数、匿名状态 |
| `VideoFavoriteServiceImplTest`、`FavoriteControllerTest` | 幂等、收藏列表、权限 |
| 前端 `favorite-state.test.ts` | 收藏状态纯逻辑 |

- 历史结果见 implemented-features §5.4/§13.4/§14.4（本次未重新执行）。
- 未覆盖：高并发重复点赞竞态（依赖唯一键，理论安全但无并发测试）；评论敏感词（当前无此功能）。
- 人工验收：登录/未登录按钮态、取消后再点赞、收藏页空态。