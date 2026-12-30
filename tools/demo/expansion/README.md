# 「群岛 Isles」演示数据 · 第二阶段扩展

在第一阶段 8 个虚构用户、5 个公开频道、42 条帖子的基础上，再新增 **21 个虚构用户、7 个公开频道、70 条帖子**（含评论/回复/点赞/好友；热词不再预置），内容全部基于 2026-12-29 实际抓取到的近期真实热点改写。

## 文件

| 文件 | 说明 |
|---|---|
| `personas.mjs` | 21 个新用户、7 个新频道（成员/板块/owner/入频道时间）、20 对好友 + 3 条待处理申请；热词清单为空（不再预置） |
| `content-minecraft-vrchat.mjs` | minecraft / vrchat 各 10 条帖子（含评论） |
| `content-console-acg.mjs` | console / acg 各 10 条帖子（含评论） |
| `content-photo-fitness.mjs` | photo / fitness 各 10 条帖子（含评论） |
| `content-opensource.mjs` | opensource 10 条帖子（含评论） |
| `index.mjs` | 聚合以上 `POSTS` |
| `seed-expansion.mjs` | 增量种子主脚本：API 创建 → 清单 → ULID 对齐 → SQL 回填 → SQL/API 校验 |
| `verify-expansion.mjs` | 只读自检脚本（SQL + 只读 GET），输出 `.run/demo-expansion-verify-report.json` |
| `research-brief.md` | 调研简报：每个热点的事实、日期、来源 URL、口径/限制、讨论角度（51 个主题） |
| `CONTENT-SPEC.md` / `CONTENT-ASSIGNMENT.md` | 内容格式与分配（事实以 `research-brief.md` 为准） |

## 运行方式

前置条件与第一阶段相同：本机后端已启动（默认 `http://127.0.0.1:8081/api/v1`，限流已关闭）、Node.js 20+、MySQL 8.0 CLI、`.env.local` 中有数据库凭据；并且 **第一阶段种子已完成**（`.run/demo-seed-manifest.json` 存在且 `complete=true`）。

```powershell
# 仓库根目录执行
node tools/demo/expansion/seed-expansion.mjs

# 只读自检（可随时运行）
node tools/demo/expansion/verify-expansion.mjs
```

可选环境变量：`ISLES_API_BASE`、`ISLES_DB_NAME`、`ISLES_DB_USERNAME`、`ISLES_DB_PASSWORD`、`ISLES_MYSQL_EXE`、`ISLES_DEMO_PASSWORD`（默认 `IslesDemo!2026`，仅演示环境使用）。

## 新增规模

| 项目 | 数量 | 说明 |
|---|---|---|
| 新用户 | 21 | 全部虚构人设；头像为 randomuser.me 网络人像；创建时间回填在 2026-06 至 2026-11 |
| 新频道 | 7 | 方块与红石（Minecraft）、VRChat 夜航站、主机与大作、二次元放映厅、取景框（摄影）、跑过冬天（健身）、开源与效率；均为 `PUBLIC` / `PUBLIC_VISIBLE` |
| 新板块 | 28 | 每频道 4 个：自动生成的「综合讨论」+ 3 个自定义板块 |
| 新成员行 | 57 | 7 位 owner + 50 次加入；含第一阶段 8 个用户中的若干位加入新频道 |
| 新帖子 | 70 | 每频道 10 条；时间窗口 2026-12-16 00:00 ~ 2026-12-29 10:00 UTC |
| 新评论 | 274（顶级 198 + 楼中楼 76） | 每帖 2–5 条（实际 3–5 条） |
| 新帖子点赞 | 344 | 每帖 3–6 个非作者的不同成员 |
| 新评论点赞 | 299 | 部分顶级评论 0–3 个同频道成员 |
| 新好友 | 20 对（40 行 ACCEPTED）+ 3 条 PENDING | 新用户之间、新用户与第一阶段用户之间 |
| 新热词 | 0 | 不再预置虚构热词；后台热词来自真实搜索日志（近 7 天全站搜索聚合） |

具体账号、频道 ID、每频道帖子与话题分布见 [docs/demo-expansion-accounts.md](../../../docs/demo-expansion-accounts.md)。

## 脚本做了什么

1. **内容预校验**：每频道 10 条、板块/作者/评论者在频道成员内、置顶帖作者=owner、置顶话题 ≥2 条且作者不同、正文 150–380 字符/中文 ≥110 字/2–4 段、评论 2–5 条、点赞 3–6、浏览 80–930、分享 0–20、时间窗口与话题最早时间；热词清单为空，不再校验热词命中。
2. **API 创建**：
   - 登录第一阶段 8 个演示用户（复用其 token）；注册/登录 21 个新用户并 `PATCH /users/me` 校准资料；
   - 创建 7 个新频道（owner 为 `block_chen`、`zhou_yuan`、`pad_zhou`、`anime_su`、`lens_gu`、`run_ke`、`dev_yan`），补建每个频道的 3 个自定义板块；
   - 按 `NEW_CHANNELS.members` 加入频道（`POST /channels/{id}/join`）；
   - 建立 20 对双向好友，留下 3 条未处理申请；
   - 按目标时间**倒序**创建 70 条帖子（使 API 生成的 ULID 顺序与回填后的 `created_at` 一致）；
   - owner 置顶每个频道的置顶帖（7 条）；
   - 创建评论/回复（顶级按目标时间倒序、回复正序，回复 `parentId` 指向顶级评论、`replyToUserId` 指向被回复者）；
   - 创建帖子点赞与评论点赞。
3. **ULID 对齐**：把本次新增帖子/评论的 ID 换成「时间戳部分 = 回填后 `created_at`」的新 ULID，并同步更新引用列（`comments.post_id/parent_id`、`post_likes`、`comment_likes`、`notifications` 及 `payload`、`channel_audit_logs.target_id/detail`、`platform_audit_logs.target_id/detail`、`reports`、`sensitive_word_hits`、`post_media`、`channel_view_logs`、`ai_task_logs`）。仅限本次新增 ID，无删除。
4. **SQL 回填**：
   - 新用户 `created_at/updated_at`；新频道/板块 `created_at`；新成员行 `joined_at`（owner=频道创建时间，其他=人设表 `joinAt`，均早于其在该频道的首帖）；
   - 新帖子 `created_at/updated_at`（updated_at=最后互动时间）、`view_count`、`share_count`、置顶帖 `pinned_at`；
   - 评论/回复 `created_at`；帖子点赞/评论点赞 `created_at`；新好友关系 `created_at/updated_at`；
   - 热词不再预置（`HOT_KEYWORDS` 为空数组，不写入 `hot_keywords`）；
   - 通知 `created_at` 按对应互动（点赞/评论/回复）时间回填；频道审计日志 `created_at` 按频道/板块/入频道/发帖/置顶/评论时间回填。
5. **校验**：SQL 逐项断言 + 与灌库前基线对比（真实账号、第一阶段 5 个频道行、42 条帖子行均不变）+ API 自检（`/feed?sort=latest`、`/hot?range=week`、搜索 `Minecraft`/`DeepSeek`、`/search/hot`、Minecraft 置顶与详情评论、VRChat 频道详情、新用户 `block_chen` 的 feed 与 `/channels/mine`、`/hot/recommendations`）。全部通过后清单才标记 `complete=true`。

## 时间与排序设计

- 回填时间均为 UTC（与后端 `serverTimezone=UTC` 一致）；帖子窗口 2026-12-16 00:00 ~ 2026-12-29 10:00 UTC。
- 新频道创建时间 2026-12-07 ~ 12-09；成员入频道时间早于其在该频道的首帖；用户创建时间 2026-06 ~ 11。
- 帖子/评论 ULID 的时间戳部分对齐 `created_at`，因此 feed/频道流/搜索-最新/评论-最新按 `id DESC` 与时间倒序一致。
- 互动时间（评论/回复/点赞/评论点赞）由脚本按帖子时间 + 确定性伪随机偏移生成，全部早于脚本启动前 2 分钟，晚于帖子/父评论。
- 后端 `GET /posts/{id}` 会记录一次浏览（`view_count +1`），因此自检/只读复核后部分帖子浏览量 +1（内容清单预留了余量：views ≤930，校验上限 950）。
- `posts.updated_at` 在后续写操作后可能被 MySQL `ON UPDATE CURRENT_TIMESTAMP` 按会话时区刷新（与第一阶段相同，属既有行为），排序以 `created_at` 为准。

## 幂等与重跑

- 成功后再次运行：检测到 `.run/demo-seed-expansion-manifest.json` 且 `complete=true`，打印「已存在，未重复创建」并以 0 退出，不发起任何写请求、不执行 SQL。
- 清单存在但 `complete=false`（中途失败）：断点续传——复用清单中的用户/频道/板块/帖子/评论/点赞，只补建缺失项，再重新对齐/回填/校验。
- 若新用户名已存在但无法用演示密码登录，脚本会报错停止，不会修改该账号。

## 清理边界（重要）

- 脚本**不提供 reset，也不会删除任何数据**；只新增、只更新清单内本次新增的 ID。
- 不触碰第一阶段 5 个频道及其 42 条帖子/评论/点赞/好友/热词；不触碰 `MistalCry`、`wuli123`、`wuli233`/「雾黎」等真实账号及历史测试数据；不修改后端/前端业务代码或数据库 schema。
- 如演示结束后确需清理，只能按清单 `.run/demo-seed-expansion-manifest.json` 中的 ID 精确清理本次新增对象（顺序：通知/浏览日志/审计日志 → 评论点赞 → 回复/评论 → 帖子点赞 → 帖子 → 板块 → 频道成员 → 频道 → 好友关系 → 用户 → 新增热词），且先备份、先核对 ID；**禁止**清库/DROP/TRUNCATE、按用户名或时间范围模糊删除。

## 已知说明

- 新用户头像来自 `randomuser.me` 人像、频道头像/封面来自 `dicebear.com` shapes；脚本只写 URL，不下载；网络不可达时前端回退默认头像/封面。已抽查部分 URL 返回 200。
- 内容事实来自 `research-brief.md`；口径/限制（估算、爆料、前瞻、二手转述、个案价格、英国 NHS 语境等）已在帖子正文中写明；不编造引语/数字。
- 通知/审计日志时间已按对应事件回填（比第一阶段更完整）；`posts.updated_at` 的时区提示同第一阶段。
- 研究资料与抓取原文保留在 `.run/demo2-research/`（运行产物，不入库）；调研简报在 `tools/demo/expansion/research-brief.md`。
