# 「群岛 Isles」演示数据 · 第二阶段扩展账号与结果

> ⚠️ **安全警告**：本文档含演示账号的统一密码，且随仓库分发。若站点公网可达，等于公开这些账号的登录口令。
> 正式/公网环境请立即轮换演示密码或禁用/删除演示账号，不要把演示密码用于任何真实账号；处置前不要把本站点地址与本文档一起公开传播。

- **灌库时间**：2026-12-29T11:05:29.912Z（UTC）
- **种子脚本**：`tools/demo/expansion/seed-expansion.mjs`
- **内容文件**：`tools/demo/expansion/content-*.mjs`（由 `index.mjs` 聚合）
- **人设/频道定义**：`tools/demo/expansion/personas.mjs`
- **调研简报**：`tools/demo/expansion/research-brief.md`（51 个主题，事实/日期/URL/口径）
- **清单**：`.run/demo-seed-expansion-manifest.json`（运行产物，已被 git 忽略）
- **统一演示密码**：`IslesDemo!2026`（仅用于演示环境；不要用于真实环境）
- **说明**：21 个新账号均为虚构人设，不冒充真实人物、公众人物或现有账号；内容基于 2026-12-29 实际抓取的近期热点改写，口径与限制见简报及帖子正文。

## 1. 新增用户（21 个）

| # | 用户名 | 昵称 | 地区 | 签名 | 头像 URL | 用户 ID |
|---|---|---|---|---|---|---|
| 1 | `block_chen` | 陈方块 | 深圳 | 先搭个火柴盒，再想怎么住进去 | https://randomuser.me/api/portraits/men/22.jpg | `01MB0QBRN584BZ08N2H88DTMYF` |
| 2 | `redstone_li` | 李红石 | 杭州 | 能用红石解决的，绝不多走一步 | https://randomuser.me/api/portraits/men/36.jpg | `01MB0QCK27MJKAYXQWWG27AR71` |
| 3 | `creeper_xiao` | 小苦 | 成都 | 白天种田，晚上防苦力怕 | https://randomuser.me/api/portraits/women/12.jpg | `01MB0QCKTEVTV06QD32J70AMHK` |
| 4 | `world_lin` | 林世界 | 上海 | 在虚拟世界里搭一个能坐下来的地方 | https://randomuser.me/api/portraits/women/33.jpg | `01MB0QCMK189FP0DXJ0HH40SJ3` |
| 5 | `avatar_yu` | 阿羽 | 广州 | 捏脸两小时，拍照五分钟 | https://randomuser.me/api/portraits/women/50.jpg | `01MB0QCNAVKEV3NBKD2X4PPVD5` |
| 6 | `vr_dan` | 蛋总 | 北京 | 跨年不在人群里，就在 VRChat 里 | https://randomuser.me/api/portraits/men/50.jpg | `01MB0QJX80D2WXKK5NQH9X6VNJ` |
| 7 | `pad_zhou` | 手柄周 | 南京 | 手柄一握，周末就开始了 | https://randomuser.me/api/portraits/men/60.jpg | `01MB0QJXRYJPD31D2RK4PM1M7K` |
| 8 | `indie_mao` | 猫独立 | 厦门 | 一个人做游戏，也在学怎么不被 AI 替代 | https://randomuser.me/api/portraits/men/75.jpg | `01MB0QJY9B13B9XCC0BD18CM88` |
| 9 | `award_tang` | 唐奖 | 苏州 | 看颁奖季比看预告片还认真 | https://randomuser.me/api/portraits/women/65.jpg | `01MB0QJYT3X9GPB7X9SZ6JAZMS` |
| 10 | `anime_su` | 苏新番 | 天津 | 每季新番都要写一份私人评语 | https://randomuser.me/api/portraits/women/90.jpg | `01MB0QJZAVDZDSS6CHVB6H079N` |
| 11 | `manga_he` | 何漫画 | 青岛 | 漫画和轻小说，永远读不完 | https://randomuser.me/api/portraits/men/85.jpg | `01MB0QJZVAQ0N6A4V52XBRVQTB` |
| 12 | `cosplay_qiu` | 邱邱 | 福州 | 出 cos 是认真的，社恐也是真的 | https://randomuser.me/api/portraits/women/21.jpg | `01MB0QK0C5ZXV4HY6N2DF56326` |
| 13 | `lens_gu` | 顾镜头 | 杭州 | 拍得多了，才知道自己想看什么 | https://randomuser.me/api/portraits/men/90.jpg | `01MB0QK0WFPB05R7QBRKMYHT0G` |
| 14 | `film_xia` | 夏胶片 | 西安 | 一卷 36 张，慢慢拍 | https://randomuser.me/api/portraits/women/55.jpg | `01MB0QK1D0J8S3E5DS7G8FECAM` |
| 15 | `city_pan` | 潘城市 | 上海 | 下班后的城市，比白天好看 | https://randomuser.me/api/portraits/men/12.jpg | `01MB0QK1X8BV5PZ0EAJ7C7NYZK` |
| 16 | `run_ke` | 柯跑跑 | 昆明 | 跑过冬天，才算跑过一年 | https://randomuser.me/api/portraits/men/42.jpg | `01MB0QK2EJJHK27ANBTVRRVBFM` |
| 17 | `gym_ning` | 宁教练 | 郑州 | 练得对，比练得狠重要 | https://randomuser.me/api/portraits/women/77.jpg | `01MB0QK2YZFCCHA7KHG69GGBA6` |
| 18 | `hike_yan` | 严登高 | 贵阳 | 新年第一天，从山脚开始 | https://randomuser.me/api/portraits/men/28.jpg | `01MB0QK3FA26YGKE9F0J0CTJB5` |
| 19 | `dev_yan` | 严开源 | 北京 | 能自己写的，也想看看别人怎么写 | https://randomuser.me/api/portraits/men/46.jpg | `01MB0QK3ZFACJHJHBR6XRRATGA` |
| 20 | `geek_qi` | 祁极客 | 南京 | 系统更新比换手机更让人期待 | https://randomuser.me/api/portraits/men/55.jpg | `01MB0QK4FX3XKBCQ9F148C64XW` |
| 21 | `ai_observer` | 观察员 | 深圳 | 看 AI 新闻，也看新闻背后的人 | https://randomuser.me/api/portraits/women/80.jpg | `01MB0QK507DVY98QAQ06Q2DVVY` |

## 2. 新增公开频道（7 个）

| 频道 | 频道 ID | 频道主 | 成员（含 owner） | 板块 | 置顶帖 ID / 标题 |
|---|---|---|---|---|---|
| 方块与红石 | `01MB0QK5AM0TMZY4082Q1AJJTK` | 陈方块（`block_chen`） | 陈方块（owner）、李红石、小苦、木子、何宇、小北、手柄周 | 综合讨论、生存与建筑、红石与模组、服务器与联机 | `01M9Z9VJP0XJF950K55D0BQ8YX`《Deep Freeze 上线后，我的冬季开荒计划全改了》 |
| VRChat 夜航站 | `01MB0QK5G69X3JR6704ESJB4RV` | 周远（`zhou_yuan`） | 周远（owner）、林世界、阿羽、蛋总、邱邱、小北、木子、何宇、糖糖 | 综合讨论、活动与演出、地图与创作、新手互助 | `01MAS8PFY005DZWX2RSDZY614B`《VRChat 跨年怎么过？bbno$ 和 Ironmouse 陪你到 2027》 |
| 主机与大作 | `01MB0QK5KEXQV3FAMEQ39M813K` | 手柄周（`pad_zhou`） | 手柄周（owner）、猫独立、唐奖、周远、何宇、木子、小北、蛋总 | 综合讨论、主机游戏、独立游戏、行业观察 | `01MA4V7VA003E24HWDNG23T6MZ`《GTA 6 三周后还占 55% 时长：这次我先把样本口径看完了》 |
| 二次元放映厅 | `01MB0QK5Q1B3XWZ7KSW5WRR1RT` | 苏新番（`anime_su`） | 苏新番（owner）、何漫画、邱邱、阿羽、糖糖、陈默、阿七、周远 | 综合讨论、新番与动画、漫画与轻小说、Cos 与周边 | `01MAJY4J2047JG2XMK4EXSZTAR`《Cosmic Princess Kaguya! 角色进 VRChat 开唱，电影也做售后了》 |
| 取景框 | `01MB0QK5VM34BD0JCDNZ4G92KM` | 顾镜头（`lens_gu`） | 顾镜头（owner）、夏胶片、潘城市、祁极客、糖糖、阿七、陈默、林小满 | 综合讨论、街拍与日常、胶片与后期、器材交流 | `01MB0HJWG0716PGR3E5AWNYES8`《2 万预算的二手徕卡 Q2 Monochrom：胡同扫街值不值》 |
| 跑过冬天 | `01MB0QK5ZN4CR1QZA7W56TRC1Y` | 柯跑跑（`run_ke`） | 柯跑跑（owner）、宁教练、严登高、小北、周远、何宇、林小满、阿七 | 综合讨论、跑步与越野、健身与恢复、徒步与户外 | `01MB099CD099BEXRYGQRKK0ZCY`《11 小时 19 分第一个冲线，却因一根充电线被取消成绩》 |
| 开源与效率 | `01MB0QK647PTG8T0DQCN0F2CNG` | 严开源（`dev_yan`） | 严开源（owner）、祁极客、观察员、猫独立、林世界、木子、何宇、林小满、周远 | 综合讨论、开源项目、开发工具、AI 与工作 | `01MB0ECB8051BKS35BNM5X7ZDM`《deepin 27 前瞻 Agent OS：文件改动先列清单再落盘，这套权限设计能落地吗？》 |

- 全部频道均为 `PUBLIC` / `PUBLIC_VISIBLE`；频道创建时间回填在 2026-12-07 至 2026-12-09 UTC；入频道时间均早于该用户在该频道的首帖。
- 头像/封面使用 DiceBear shapes（seed 为 `isles-<channel>`）；脚本只写 URL，不下载图片。

## 3. 内容与互动统计

| 项目 | 本次新增 | 灌库前基线 | 灌库后总数 |
|---|---|---|---|
| 用户 | 21 | 11 | 32 |
| 频道 | 7 | 7 | 14 |
| 板块 | 28 | 19 | 47 |
| 频道成员行 | 57 | 21 | 78 |
| 帖子 | 70 | 43 | 113 |
| 评论（含回复） | 274 | 107 | 381 |
| 帖子点赞 | 344 | 203 | 547 |
| 评论点赞 | 299 | 128 | 427 |
| 好友关系行 | 43 | 14 | 57 |
| 热词 | 18 | 16 | 34 |
| 通知 | 661 | 322 | 983 |
| 频道审计日志 | 429 | 194 | 623 |

- 新增评论 274 条 = 顶级 198 + 楼中楼 76；每帖 2–5 条（实际 3–5 条）。
- 新增帖子点赞 344 个（每帖 3–6 个不同成员，不含作者）；评论点赞 299 个（部分顶级评论 0–3 个同频道成员）。
- 新增好友 20 对（40 行 ACCEPTED）+ 3 条 PENDING 申请。
- 新增热词 18 个（upsert；第一阶段 16 个热词保留，接口共 34 个）。
- 新增置顶 7 条（每频道 1 条，作者=owner）。
- 灌库后活跃频道 12 个（第一阶段 5 个 + 第二阶段 7 个）；频道总数 14 含 2 个真实账号频道。
- 灌库前基线为当时库内实际状态（第一阶段演示数据 + 3 个既有真实账号）：users=11、channels=7、posts=43、comments=107。

### 3.1 每频道话题分布（10 帖/频道）

- **方块与红石（`minecraft`）**：`mc-deep-freeze`×3、`mc-snowball-showdown`×3、`mc-humblers-awaken`×2、`mc-new-year-sale-2026`×1、`mc-gta6-bleed`×1；作者：陈方块、小苦、李红石、木子、何宇、小北、手柄周。
- **VRChat 夜航站（`vrchat`）**：`vrchat-nye-bbno`×3、`vrchat-89979-concurrent`×2、`vrchat-kaguya-live`×2、`vrchat-miku-yozora`×1、`vrchat-release-2026-4-2`×1、`vrchat-ai-labeling`×1；作者：周远、蛋总、邱邱、木子、何宇、林世界、阿羽、糖糖、小北。
- **主机与大作（`console`）**：`gta6-55-percent`×2、`gta6-november-charts`×2、`ny-game-awards-2027`×1、`steam-machine-love`×1、`xbox-skydance-halo-warcraft`×1、`genai-game-dev-debate`×2、`danganronpa-2x2-leak`×1；作者：手柄周、何宇、唐奖、木子、周远、猫独立、蛋总、小北。
- **二次元放映厅（`acg`）**：`acg-kaguya-vrchat`×2、`acg-miku-yozora`×2、`acg-danganronpa-2x2-leak`×2、`boonie-bears-we-2027`×1、`house-of-the-dragon-piracy-2026`×1、`cctv-spring-festival-2027-venues`×1、`harry-potter-hbo-premiere`×1；作者：苏新番、邱邱、何漫画、陈默、糖糖、阿七。
- **取景框（`photo`）**：`leica-q2-monochrom`×3、`lightlog-film-app`×2、`lexar-muse-ssd`×1、`iphone-18e-camera-button-rumor`×1、`pc-hardware-highlights-2026`×1、`ph-winter`×2；作者：顾镜头、夏胶片、潘城市、祁极客、林小满、糖糖。
- **跑过冬天（`fitness`）**：`chen-lin-100km-dq`×3、`new-year-climb-2027`×2、`china-148-world-titles-2026`×1、`pickleball-finals-guangzhou`×1、`nhs-heart-attack-warning`×1、`fit-winter`×2；作者：柯跑跑、宁教练、小北、严登高、林小满、周远、何宇、阿七。
- **开源与效率（`opensource`）**：`deepin-27-agent-os`×2、`deepseek-v41-ascend`×2、`deepseek-outage-dec29`×1、`droidmony-harmonyos-android`×2、`pocketnt-0-2-9`×1、`ai-jobs-entry-level`×1、`anthropic-claude-desktop-test`×1；作者：严开源、林世界、观察员、木子、何宇、祁极客、猫独立、林小满。

### 3.2 帖子时间范围（UTC）

- 总体：2026-12-16 11:20:00.000 ~ 2026-12-29 09:50:00.000
- 分频道：
  - 方块与红石：2026-12-16 11:30:00.000 ~ 2026-12-27 15:10:00.000（10 帖，置顶 1）
  - VRChat 夜航站：2026-12-17 05:15:00.000 ~ 2026-12-28 09:10:00.000（10 帖，置顶 1）
  - 主机与大作：2026-12-16 11:20:00.000 ~ 2026-12-29 00:05:00.000（10 帖，置顶 1）
  - 二次元放映厅：2026-12-18 13:30:00.000 ~ 2026-12-29 09:35:00.000（10 帖，置顶 1）
  - 取景框：2026-12-20 14:30:00.000 ~ 2026-12-29 09:46:00.000（10 帖，置顶 1）
  - 跑过冬天：2026-12-20 13:20:00.000 ~ 2026-12-29 09:05:00.000（10 帖，置顶 1）
  - 开源与效率：2026-12-29 07:06:00.000 ~ 2026-12-29 09:50:00.000（10 帖，置顶 1）

### 3.3 新增热词（18 个）

| 关键词 | search_count | last_searched_at (UTC) |
|---|---|---|
| Minecraft | 158 | 2026-12-29T04:12:00Z |
| Deep Freeze | 92 | 2026-12-29T03:05:00Z |
| 雪球大作战 | 88 | 2026-12-29T05:30:00Z |
| Minecraft Dungeons II | 71 | 2026-12-28T16:20:00Z |
| VRChat 跨年 | 116 | 2026-12-29T02:40:00Z |
| bbno$ | 84 | 2026-12-29T01:15:00Z |
| 初音未来 | 102 | 2026-12-28T15:10:00Z |
| Cosmic Princess Kaguya | 67 | 2026-12-29T00:35:00Z |
| Steam Machine | 69 | 2026-12-28T14:05:00Z |
| 龙之家族 | 97 | 2026-12-29T06:10:00Z |
| 熊出没 | 81 | 2026-12-29T04:50:00Z |
| 徕卡 Q2 | 58 | 2026-12-29T03:25:00Z |
| 胶片摄影 | 64 | 2026-12-28T13:40:00Z |
| 越野跑 | 76 | 2026-12-29T02:05:00Z |
| 新年登高 | 61 | 2026-12-29T05:15:00Z |
| DeepSeek | 123 | 2026-12-29T06:30:00Z |
| 开源 | 86 | 2026-12-29T04:00:00Z |
| 2027 春晚 | 79 | 2026-12-29T07:10:00Z |

### 3.4 新增好友（20 对）与待处理申请（3 条）

- 双向好友：陈方块↔木子、李红石↔何宇、林世界↔周远、阿羽↔糖糖、手柄周↔周远、猫独立↔木子、苏新番↔糖糖、何漫画↔小北、顾镜头↔陈默、夏胶片↔阿七、柯跑跑↔小北、宁教练↔林小满、严开源↔木子、祁极客↔何宇、观察员↔林小满、邱邱↔阿羽、小苦↔陈方块、蛋总↔林世界、潘城市↔顾镜头、严登高↔柯跑跑。
- 待处理：小苦→何宇、潘城市→糖糖、邱邱→何漫画。

## 4. 事实来源与内容口径

- 调研简报 `tools/demo/expansion/research-brief.md` 共 51 个主题；检索/整理日期 2026-12-29，覆盖窗口以 2026-12-15 至 12-29 为主，个别背景条目（Dungeons II DLC 12-01、VRChat 2026.4.2 11-24、VRChat AI 标注 10 月底）已逐条标注旧闻日期。
- 主要来源：Minecraft 官网 4 篇文章、VRChat 官方 Steam 公告、PC Gamer、GamesIndustry.biz、Xbox Wire、Variety、Billboard、BBC、少数派、IT之家、中国新闻网、36氪 RSS 等；原始抓取件在 `.run/demo2-research/`（运行产物，不入库）。
- 每条帖子在正文中写明来源媒体与日期；估算/样本/爆料/前瞻/二手转述/个案价格/英国 NHS 语境等均写明口径与限制；不编造引语或数字。
- 合规：不写政治、军事冲突、灾难、未成年人、个人隐私；Danganronpa 泄露不描述内容；NHS 稿注明英国语境、不作医疗建议；Chen Lin 稿并列双方说法、不预判申诉结果；Leica 23,800 元注明个案；iPhone 18e 注明爆料未官宣；deepin 27 注明前瞻/计划。

## 5. 校验与执行结果

- **种子内置校验**：全部通过；`complete=true`、`failures=[]`。
- **独立只读复核**：`node tools/demo/expansion/verify-expansion.mjs` → **65 项校验，0 失败**；报告 `.run/demo-expansion-verify-report.json`。
- **第一阶段回归**：`node tools/demo/verify.mjs` → **52 项校验，0 失败**；报告 `.run/demo-verify-report.json`。
- **幂等重跑**：再次执行 `seed-expansion.mjs` → 输出「已存在，未重复创建」，exit code 0，不发起写请求、不执行 SQL。
- **未改动第一阶段与真实账号**：verify-expansion 校验「真实账号行未变」「第一阶段频道行未变」「第一阶段帖子行未变」均通过；脚本无 DELETE/DROP/TRUNCATE。
- **注册限流处理**：8081 后端默认开启注册限流（5 次/小时/IP），灌库时临时以 `RATE_LIMIT_ENABLED=false` 在 8083 启动第二个后端实例（同一数据库）完成创建，完成后已停止 8083；8081 保持运行。

## 6. 说明与限制

- 回填的 `created_at`、`joined_at`、`last_searched_at` 等均为 UTC；帖子/评论 ULID 时间戳已对齐 `created_at`，feed/频道流/搜索-最新/评论-最新按 `id DESC` 与时间倒序一致。
- 通知 `created_at` 已按对应点赞/评论/回复时间回填；频道审计日志 `created_at` 已按频道/板块/入频道/发帖/置顶/评论时间回填（比第一阶段更完整）。
- 后端 `GET /posts/{id}` 会记录一次浏览（`view_count +1`），自检/只读复核后部分帖子浏览量 +1；内容清单 views ≤930，校验上限 950，预留余量。
- 头像/封面为 randomuser.me / dicebear.com 远程 URL；网络不可达时前端回退默认头像/封面。已抽查部分 URL 返回 200。
- 若演示结束后需清理，只能按 `.run/demo-seed-expansion-manifest.json` 的 ID 精确清理本次新增对象；不要清库或按用户名/时间模糊删除。

