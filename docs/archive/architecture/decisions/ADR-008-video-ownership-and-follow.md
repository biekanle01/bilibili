# ADR-008：视频归属（可空 user_id）与单向关注关系模型

- 状态：已采纳（生效中）
- 日期：2026-11-29（F-15 实现，`2f858e8`，V14）
- 性质：**【事后整理】**——无原始设计文档；模型从 V14 与 `UserFollowServiceImpl`/`UserSpaceServiceImpl` 确认，动机为推断。

## 背景

F-10 上传只写 `up_name` 展示名，无真实归属；需要 UP 主主页、投稿列表与关注关系。种子视频无真实作者。

## 采用的方案

- **归属**：`video.user_id BIGINT NULL`；`completeUpload` 发布即写当前用户；V14 按 `video_upload_task.video_id`（COMPLETED）回填历史上传视频；种子保持 NULL。索引 `idx_video_user_published(user_id,is_deleted,processing_status,created_at DESC,id DESC)`。
- **关注**：`user_follow` 单向边（follower_id→following_id），`uk_user_follow_pair` 唯一 + `upsertFollow`/`softDeleteFollow` 幂等（复用点赞/收藏范式）；`CHECK chk_user_follow_not_self` + 服务层双重禁自关注；双向索引服务关注/粉丝列表。
- **计数**：实时 COUNT（JOIN app_user 排除注销），无冗余字段。
- **主页**：公开 `GET /users/{id}/space` 聚合 `SpaceProfileVO`（可选 JWT 算 followed/self）；投稿列表仅 COMPLETED。

## 考虑过的替代方案

无记录。【事后分析】替代：互关好友模型（不符 B 站形态）、冗余关注/粉丝计数（一致性维护成本）、独立 ownership 表（过度设计）。选可空列 + 单向边因最简且兼容种子。

## 采用原因（推断）

最小侵入补齐归属；复用已验证的幂等关系范式；实时计数避免一致性债。

## 影响和代价

- 关系无属性列：粉丝等级/关注分组需加列或附属表。
- 实时 COUNT + OFFSET 深分页：大 V 性能瓶颈（索引方向已正确，可改键集分页/冗余计数）。
- 无互关标记/分组/拉黑/隐私；无关注事件机制（通知系统需另建）。
- 种子 NULL 无主页入口；bio 仅展示无编辑。
- 投稿管理（编辑/删除）API 缺失，归属已具备。

## 当前状态

生效中。扩展分析见[阶段九 §9.1](../phases/phase-09-space-follow.md)（主页装修/粉丝等级/投稿管理/通知/大规模列表五问）。