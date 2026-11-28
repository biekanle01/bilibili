# PRD：视频评论（P1-2）

| 项目 | 内容 |
|---|---|
| 文档版本 | v1.0 |
| 日期 | 2026-11-29 |
| 状态 | 已实现，待用户验收 |
| 范围 | P1-2（评论列表、发表评论、删除本人评论） |
| 关联文档 | [主 PRD](./prd-mvp-video-browse-play.md)、[账号体系 PRD](./prd-user-account.md) |
| 位置 | `docs/prd-video-comment.md` |

---

## 1. 背景与目标

账号体系已完成，后端可稳定提供 `userId` 身份。评论是第一个同时消费“视频内容 + 用户身份”的互动能力，用于验证身份体系可复用，并为后续点赞、弹幕、收藏建立交互模型。

目标：

1. 访客可在视频详情页查看评论列表。
2. 登录用户可对存在的视频发表纯文本评论。
3. 评论作者可删除自己的评论。
4. 未登录用户尝试发表评论时，登录后可回到原视频详情页。

## 2. 范围与 Non-goals

### 2.1 P0 必须包含

- `video_comment` 表与 Flyway `V5` 迁移。
- 评论列表（分页）、发表、删除三个接口。
- 评论内容纯文本，1–500 字符，禁止纯空白。
- 仅评论作者可删除；逻辑删除。
- 前端详情页评论区：列表、分页、发表框、删除入口、加载/空/错误态。
- 未登录发表时跳转登录并恢复原页面。

### 2.2 明确不做（Non-goals）

- 楼中楼回复、@ 提及、评论点赞。
- 图片、表情、富文本、Markdown 渲染。
- 敏感词服务、人工审核后台、举报。
- 编辑评论、评论置顶、排序切换。
- 频率限制与验证码。
- 修改播放器、视频详情主体布局。

## 3. 数据设计

新增 `V5__create_video_comment_table.sql`：

```sql
CREATE TABLE video_comment
(
    id         BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    video_id   BIGINT       NOT NULL COMMENT '视频 ID',
    user_id    BIGINT       NOT NULL COMMENT '评论作者 ID',
    content    VARCHAR(500) NOT NULL COMMENT '评论内容（纯文本）',
    created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    is_deleted TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常，1 删除',
    PRIMARY KEY (id),
    KEY idx_comment_video_list (video_id, is_deleted, created_at DESC, id DESC)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci COMMENT = '视频评论表';
```

说明：

- 不物理删除；删除后列表不可见。
- 评论不冗余用户昵称，列表按 `user_id` 批量查询作者，避免昵称变更后数据不一致。
- 索引覆盖“按视频过滤 + 逻辑删除 + 时间倒序”的列表查询。

## 4. 接口设计

通用约定沿用现有 `ApiResponse`：`{ code, message, data }`，`id` 为 JSON 字符串。

### 4.1 GET /api/videos/{videoId}/comments

| 项 | 内容 |
|---|---|
| 鉴权 | 无 |
| 参数 | `page` 默认 1，最小 1；`size` 默认 10，范围 1–50 |
| 视频不存在或已删除 | 404 / `40401` |

成功响应：

```json
{
  "code": 0,
  "message": "ok",
  "data": {
    "list": [
      {
        "id": "1",
        "videoId": "1",
        "userId": "1",
        "nickname": "爱丽丝",
        "content": "这个视频拍得不错",
        "createdAt": "2026-11-29T10:00:00"
      }
    ],
    "page": 1,
    "size": 10,
    "total": 1,
    "hasMore": false
  }
}
```

作者已注销时 `nickname` 返回“已注销用户”。

### 4.2 POST /api/videos/{videoId}/comments

| 项 | 内容 |
|---|---|
| 鉴权 | 必须 |
| 请求体 | `{ "content": "..." }` |
| 规则 | trim 后 1–500 字符；禁止纯空白 |
| 视频不存在 | 404 / `40401` |
| 内容非法 | 400 / `40001` |

成功响应（HTTP 200）：

```json
{
  "code": 0,
  "message": "ok",
  "data": {
    "id": "2",
    "videoId": "1",
    "userId": "1",
    "nickname": "爱丽丝",
    "content": "这个视频拍得不错",
    "createdAt": "2026-11-29T10:05:00"
  }
}
```

### 4.3 DELETE /api/comments/{commentId}

| 项 | 内容 |
|---|---|
| 鉴权 | 必须 |
| 成功 | HTTP 200，`{ "code": 0, "message": "ok", "data": null }` |
| 评论不存在或已删除 | 404 / `40401` |
| 非作者 | 403 / `40301` |
| 未登录 | 401 / `40101` |

### 4.4 错误码新增

`ErrorCode` 增加 `FORBIDDEN(40301, "无权操作", HttpStatus.FORBIDDEN)`。

## 5. 后端实现约束

- 新增 `VideoComment` 实体、`VideoCommentMapper`、`CommentService` / `CommentServiceImpl`、`CommentController`。
- `CommentVO` 仅返回 `id`、`videoId`、`userId`、`nickname`、`content`、`createdAt`，不返回 `isDeleted`。
- 发表 / 删除使用 `@Transactional`。
- 列表作者信息通过 `UserMapper.selectBatchIds` 批量获取。
- **修正现有安全规则**：当前 `SecurityConfig` 对 `/api/videos/**` 全方法放行，会导致未登录 POST 评论绕过认证。改为：
  - `GET /api/videos/**` → `permitAll`
  - `POST /api/videos/*/play` → `permitAll`
  - 其余（含 POST 评论、DELETE 评论）→ `authenticated`
- 内容以纯文本存储；前端使用 React 默认转义，不渲染 HTML。

## 6. 前端实现约束

- 新增 `src/components/video/CommentSection.tsx`，挂在 `VideoDetailPage` 播放器与简介之后，不改动现有布局结构。
- 列表使用 Orval 生成的评论 Query Hook；发表 / 删除使用生成 Mutation Hook。
- 发表成功后清空输入并回到第 1 页；删除成功后使当前列表失效。
- 未登录点击“发表”时跳转 `/login?redirect=<当前详情页>`。
- 评论接口 401 需纳入前端 `PROTECTED_URL_PREFIXES`，避免登录态误清理/漏清理。
- 内容输入实时显示 `n/500` 字数，超过 500 禁止输入。

## 7. 测试要求

后端：

1. 列表返回分页数据、作者昵称映射与 `hasMore`。
2. 视频不存在时 404。
3. 发表成功：内容去首尾空白、作者为当前用户。
4. 内容为空、纯空白、超过 500 字符返回 400。
5. 删除本人评论成功；他人评论返回 403；不存在返回 404。
6. 未登录发表 / 删除返回 401（安全规则回归）。

前端：

1. 未登录点击发表跳转登录页并携带 `redirect`。
2. 登录后发表成功，输入清空、列表刷新。
3. 本人评论显示删除入口，他人评论不显示。
4. 列表加载中、空列表、请求失败重试。

## 8. 验收标准

| 编号 | 验收项 | 通过条件 |
|---|---|---|
| C-01 | 匿名查看 | 未登录可见评论列表，不出现强制登录 |
| C-02 | 发表评论 | 登录用户发表后立即出现在列表顶部 |
| C-03 | 内容校验 | 空白与超长内容被拒绝，提示明确 |
| C-04 | 删除权限 | 仅作者可见并可使用删除；删除后列表消失 |
| C-05 | 登录回跳 | 未登录发表 → 登录 → 回到原视频详情页 |
| C-06 | 视频边界 | 不存在视频的评论列表返回 404 |
| C-07 | 安全回归 | 未登录直接 POST/DELETE 评论返回 401；视频浏览接口仍匿名可用 |
| C-08 | 构建测试 | 后端新增测试通过；前端测试与 `npm run build` 通过 |

## 9. 待确认事项

| 编号 | 问题 | 默认方案 |
|---|---|---|
| Q-01 | 评论排序 | 最新在前 |
| Q-02 | 是否显示评论总数 | 显示分页 `total` |
| Q-03 | 删除是否需要二次确认 | 前端使用原生确认框 |
| Q-04 | 超过 500 字的前端行为 | 直接截断输入 |
