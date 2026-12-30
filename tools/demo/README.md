# 「群岛 Isles」演示数据种子

把 `docs/demo-personas.md` 的 8 个虚构用户、5 个公开频道，以及基于 `docs/demo-data-sources.md` 12 条真实热点改写的 42 条帖子、评论/回复、点赞、好友灌入本机开发库（热词不再预置，来自真实搜索日志）。

> **第二阶段扩展（2026-12-29）**：在同一库内再新增 21 个虚构用户、7 个公开频道（方块与红石 / VRChat 夜航站 / 主机与大作 / 二次元放映厅 / 取景框 / 跑过冬天 / 开源与效率）、70 条帖子及评论/点赞/好友（热词不再预置）。脚本与说明见 [`expansion/README.md`](expansion/README.md)，账号与结果见 [`docs/demo-expansion-accounts.md`](../../docs/demo-expansion-accounts.md)。
>
> ```powershell
> node tools/demo/expansion/seed-expansion.mjs    # 增量种子（需先完成第一阶段种子）
> node tools/demo/expansion/verify-expansion.mjs  # 只读自检
> ```

## 文件

| 文件 | 说明 |
|---|---|
| `tools/demo/seed.mjs` | 种子主脚本：API 创建 → 清单 → SQL 回填 → 校验 → API 自检 |
| `tools/demo/content.mjs` | 内容清单：8 用户、5 频道、42 帖（含评论/回复）、6 对好友、2 条待处理申请；热词清单为空（不再预置） |
| `tools/demo/verify.mjs` | 只读自检脚本（SQL 校验 + 只读 GET 接口），输出 `.run/demo-verify-report.json` |
| `.run/demo-seed-manifest.json` | 本次种子创建的 ID 与计数（幂等依据；不含密码/Token） |
| `.run/demo-seed-backfill.sql` | 回填时间、浏览量、分享数的 SQL（仅含清单内 ID；热词清单为空时无热词 upsert） |
| `.run/demo-seed-align-ids.sql` | ULID 对齐 SQL（仅含本次种子帖子/评论 ID 及其引用） |
| `.run/demo-seed.log` | 最近一次执行的日志 |
| `.run/demo-verify-report.json` | 最近一次自检报告 |

演示账号与频道 ID 见 [`docs/demo-accounts.md`](../../docs/demo-accounts.md)。

## 运行方式

前置条件：

- 本机后端已启动：默认 `http://127.0.0.1:8081/api/v1`（限流已关闭）；
- Node.js 20+（使用全局 `fetch`）；
- MySQL 8.0 CLI：默认 `C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe`；
- 仓库根目录 `.env.local` 中存在 `DB_USERNAME`、`DB_PASSWORD`、`DB_URL`（脚本只读取，不输出密码；`MYSQL_PWD` 通过子进程环境变量传递）。

```powershell
# 在仓库根目录执行
node tools/demo/seed.mjs

# 只读自检（可随时运行）
node tools/demo/verify.mjs
```

可选环境变量：

| 变量 | 默认值 | 说明 |
|---|---|---|
| `ISLES_API_BASE` | `http://127.0.0.1:8081/api/v1` | 目标 API 根地址（仅本机） |
| `ISLES_DB_NAME` | `my_social_channel` | 数据库名 |
| `ISLES_DB_USERNAME` / `ISLES_DB_PASSWORD` | 从 `.env.local` 读取 | 覆盖数据库凭据 |
| `ISLES_MYSQL_EXE` | `C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe` | MySQL CLI 路径 |
| `ISLES_DEMO_PASSWORD` | `content.mjs` 中统一演示密码 | 仅演示环境使用 |

## 脚本做了什么

1. **内容预校验**：42 帖、频道分布（tech 12 / games 10 / musicfilm 8 / life 8 / sports 4）、每条热点 ≥3 帖且同热点作者不重复、正文 120–350 字/2–4 段、诉讼条目包含「诉讼指控、公司否认、法院未裁决」、时间窗口、评论 2–5 条等。
2. **API 创建**：
   - 8 个用户：`POST /auth/register` → `POST /auth/login` → `PATCH /users/me` 设置昵称/签名/地区/性别/头像；
   - 5 个频道：`POST /channels`（`PUBLIC` / `PUBLIC_VISIBLE`，owner 由人设文档指定）；
   - 板块：建频道时自动生成「综合讨论」，脚本再 `POST /channels/{id}/boards` 补建另外 2 个（每频道 3 个，共 15 个）；
   - 入频道：`POST /channels/{id}/join`（owner 为创建者，其余按人设文档加入，共 13 次）；
   - 好友：`POST /friends/requests` → 对方 `POST /friends/requests/{id}/accept`（6 对双向好友 = 12 行 ACCEPTED；另留 2 条 PENDING 未处理）；
   - 帖子：`POST /channels/{id}/posts`（42 条）；
   - 置顶：owner token 调 `POST /channels/{id}/posts/{postId}/pin`（5 条；失败会记录并跳过，不强行改库）；
   - 评论/回复：`POST /posts/{id}/comments`（89 条顶级 + 18 条楼中楼 = 107 条；回复 `parentId` 只指向顶级评论，`replyToUserId` 指向被回复者）；
   - 点赞：`POST /posts/{id}/like`（203 个，每帖 3–7 个不同用户且不含作者）、`POST /comments/{id}/like`（128 个，部分评论）。
3. **ULID 对齐**：后端 feed/频道流/搜索-最新/评论-最新均按 `id DESC` 排序，而 ULID 字典序即发布时间序。API 创建时 ULID 取的是执行创建的时刻；回填 `created_at` 后，脚本会把本次种子帖子/评论的 `id` 换成「时间戳部分 = 目标 `created_at`」的新 ULID，并同步更新所有引用列（`comments.post_id/parent_id`、`post_likes`、`comment_likes`、`notifications` 及其 `payload`、`channel_view_logs`、审计/举报/敏感词命中等）。**仅限清单内的种子 ID，无删除操作。**
4. **SQL 回填**（MySQL CLI stdin 执行，`--default-character-set=utf8mb4`）：
   - 用户 `created_at`：2026-08 至 2026-11；频道/板块 `created_at`：2026-12-01 至 2026-12-12；`channel_members.joined_at` 早于该用户在该频道的首帖；
   - 帖子 `created_at/updated_at`、`view_count`（130–900）、`share_count`（12 条非零，合计 131）；评论/回复 `created_at`；帖子点赞、评论点赞 `created_at`；`friend_relations.created_at/updated_at`；
   - 所有互动时间晚于帖子/父评论，且早于脚本启动时刻；12-29 当天的帖子与互动集中在 00:10–05:20 UTC 发布，互动按比例压缩到当前时刻之前；
   - 热词不再预置：`HOT_KEYWORDS` 为空数组，不再向 `hot_keywords` 灌入虚构热词；后台热词来自真实搜索日志（近 7 天全站搜索聚合）。
5. **校验**：SQL 逐项断言 + API 自检（`/feed?sort=latest&limit=10`、`/hot?limit=10&range=week`、`/search?q=AI`、`/hot/recommendations?limit=6`、帖子详情与评论、置顶列表）；全部通过后清单才标记 `complete=true`。

## 时间与排序设计

- 回填的 `created_at`、`joined_at`、`last_searched_at` 等均为 UTC（与后端 `serverTimezone=UTC` 一致）。
- 注意：种子完成后，后端的写操作（例如 `GET /posts/{id}` 记录浏览）若触发 MySQL 的 `ON UPDATE CURRENT_TIMESTAMP`，`posts.updated_at` 会按 MySQL 会话时区（本机 `SYSTEM` = Asia/Shanghai）刷新，可能比 UTC 快 8 小时；`created_at` 不受影响，排序与时间线均以 `created_at` 为准。这是既有后端/数据库时区行为，本脚本未修改业务代码。
- 帖子窗口：`2026-12-18 14:30` 至 `2026-12-29 05:20` UTC（在要求的 12-15 00:00 至 12-29 06:00 之内）。
- AI 法 / 木马 / Claude / AI 研究员诉讼：12-28 至 12-29；VRChat：12-25 至 12-29；GTA 6、光环/魔兽：12-18 至 12-22；MStand、机器人奶茶、哈利·波特、圣诞音乐、国际象棋：12-28 至 12-29。
- 帖子正文按 `created_at` 倒序通过 API 创建，之后再对齐 ULID，因此 `id DESC` 与 `created_at DESC` 一致；顶级评论同理。

## 幂等与重跑

- 成功完成后再次运行：检测到 `.run/demo-seed-manifest.json` 且 `complete=true`，打印 **「已存在，未重复创建」** 并以 0 退出，**不发起任何 API 写请求、不执行 SQL**。
- 没有清单但 8 个演示用户均可登录、5 个演示频道均已存在：同样打印「已存在，未重复创建」并退出。
- 清单存在但 `complete=false`（例如中途失败）：断点续传——复用清单中的用户/频道/板块/帖子/评论/点赞，只补建缺失项，再重新对齐/回填/校验；不会重复注册或重复发帖。
- 若演示用户名已存在但无法用演示密码登录，脚本会报错停止，不会修改该账号。

## 清理边界（重要）

脚本**不提供 reset，也不会删除任何数据**。如演示结束后确需清理，只能触碰清单 `.run/demo-seed-manifest.json` 中记录的本次种子对象：

- 可清理范围：清单中的 8 个用户、5 个频道、15 个板块、42 条帖子、107 条评论、203 个帖子点赞、128 个评论点赞、14 行好友关系（12 ACCEPTED + 2 PENDING），以及由它们产生的通知/浏览日志/审计日志；历史清单中若记录了热词，一并按清单清理。
- 清理顺序（如手工执行）：先处理子表（通知、评论点赞、回复、评论、帖子点赞、帖子媒体、浏览日志），再删帖子、板块、频道成员、频道、好友关系、用户、热词；务必以清单 ID 为 `WHERE` 条件。
- **禁止**：清库/`DROP`/`TRUNCATE`、按用户名模糊删除、按时间范围批量删除、修改 `MistalCry`、`wuli123`、`wuli233`/「雾黎」等真实账号及其帖子/频道/成员数据、修改后端/前端业务代码或数据库 schema。
- 推荐做法：演示环境先备份；清理前再次核对清单 ID 与目标库一致。日常重跑无需清理，直接再次执行 `seed.mjs` 即可（会跳过）。

## 已知说明

- 图片 URL 来自 `docs/demo-personas.md`（randomuser.me / dicebear.com），仅作为 URL 写入；脚本不下载图片，访客网络不可达时前端会回退默认头像/封面。
- 后端 `GET /posts/{id}` 会记录一次浏览（`view_count +1`），因此 `seed.mjs` 的 API 自检和 `verify.mjs` 会让被检查帖子的浏览量 +1；种子初始范围是 40–900，上线后真实浏览会继续增长，`verify.mjs` 只校验不低于 40。
- 种子不再预置热词，公开接口 `GET /api/v1/search/hot` 返回的热词来自真实搜索日志（近 7 天全站搜索聚合），无真实搜索时可能为空；前端 `getHotKeywords` 的路径已从 `/search/hot-keywords` 修正为 `/search/hot`，并补了 `frontend/src/api/__tests__/searchHot.spec.ts` 回归测试。
- 诉讼条目（AI 研究员作证）在正文中明确写有「诉讼指控、公司否认、法院未裁决」；MStand 收购、GTA 6 数据、VRChat 同时在线、机器人奶茶「全球首家」等均按调研文档标注了信源口径与限制。
