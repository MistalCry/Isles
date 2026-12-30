# 「群岛 Isles」新频道调研简报（截至 2026-12-29）

> **用途**：为 7 个新频道的内容创作提供**只含已核实事实**的选题底稿。「已核实事实」只写本次实际抓取到的官方文章、媒体正文、RSS 标题/摘要或导语中出现的内容；「口径 / 限制」与「讨论角度」分开标注，讨论角度是社区运营建议，不代表事实或媒体立场。
>
> **检索 / 整理时间**：2026-12-29（Asia/Shanghai）。**检索窗口**：以 2026-12-15 至 12-29 为主，个别条目（Dungeons II DLC 12-01、VRChat 2026.4.2 11-24、VRChat AI 标注 10 月底）为背景/旧闻，已逐条标注。

## 0. 使用说明

### 0.1 核实级别（每个主题开头标注）

- **A｜当事方原文/官方页面已读**：如 Minecraft.net 官方文章、Xbox Wire、VRChat 官方 Steam 公告、BBC 原文、少数派原文、IT之家报道原文、中新网原文；官方/厂商口径会另行说明。
- **B｜媒体正文已读（含转述）**：GamesIndustry.biz、PC Gamer、BBC 等媒体正文；其中的第三方数据、匿名信源、分析机构估算均按原文标注，不当作已认定事实。
- **C｜仅标题 / 导语 / 摘要**：未获取完整正文（如 Variety 只渲染了导语、RSS 摘要、爆料）；只写标题/导语明确出现的内容，不扩写。

### 0.2 时间与口径约定

- 中文站点页面时间多为**北京时间（UTC+8）**；IT之家 RSS 的 pubDate 是 GMT，本简报以**页面显示时间为准**并换算 UTC；少数派 RSS 为 +0800。Steam 新闻的 `date` 为 Unix 时间戳（UTC）。
- Minecraft 官方文章只标日期（如 `Published 12/8/26`），未标时刻/时区，本简报按该日期记。
- 北美时间：12 月 **PT = PST = UTC-8**；**ET = EST = UTC-5**。原文用 PT/ET 的，本简报保留原文并给出换算后的 UTC（换算为编辑计算，非原文）。
- 同一事件不同来源口径不同（零售销售量 / 零售额、主机收入 / MAU、Steam 单平台在线、分析机构样本），**不要合并成单一数字**。
- 未抓到正文、仅有标题/摘要、或属于爆料/预测的，均标注「未核实 / 仅 RSS / 爆料」；**不要用记忆补数字、人名、引语**。

### 0.3 本次抓取与原始资料位置

- 已读取 `.run/demo2-research/` 下既有资料：`recent-items.txt`、4 篇 Minecraft 官方 HTML、`steam-vrchat.json`、各站 RSS XML。
- 本次新抓取并保存：`.run/demo2-research/raw/`（各文章 HTML 与正文提取 `.txt`）；`.run/demo2-research/*.txt`（Steam 公告正文、PC Gamer / 36氪 / Variety 条目、各 RSS 的 JSONL 索引）。
- 抓取方式：Python `urllib`（浏览器 UA）直连；下列目标页均返回 200，**唯 36氪返回反爬验证页**（见第 8 节），36氪正文改用 RSS 内的长文/全文。
- 与旧记录不同：GamesIndustry.biz 文章页本次可直接抓取并读到正文（此前记录为 403）；Variety 仍只有导语；BBC、Xbox Wire、中新网、少数派、IT之家正文均已读到。

### 0.4 主题总表（频道 → topic slug）

> topic slug 为建议值（小写、连字符），可按项目频道命名规范调整。频道 slug 建议：`minecraft`、`vrchat`、`console`、`acg`、`photo`、`fitness`、`opensource`。

| 频道 | topic slug | 一句话 | 日期（UTC） | 核实 |
|---|---|---|---|---|
| Minecraft | `mc-deep-freeze` | 12/8 免费 game drop：frostbites、ice balls、snow forts、ice crystals | 2026-12-08 | A |
| Minecraft | `mc-snowball-showdown` | 12/26–1/2 Bedrock 三队雪球活动，56 个 Icebreakers、四款披风、观看奖励 | 2026-12-21 公告 | A |
| Minecraft | `mc-humblers-awaken` | Dungeons II 首个 DLC + 免费更新 + 雪傀儡披风 + PS5 修复 | 2026-12-01 | A |
| Minecraft | `mc-new-year-sale-2026` | Marketplace 新年特卖 33% off、每日 75% doorbuster、送礼得派克大衣 | 2026-12-17 | A |
| Minecraft | `mc-gta6-bleed` | Ampere：GTA 6 从 Minecraft 抢走最多「彻底转投」玩家 | 2026-12-17 | B |
| Minecraft | `mc-winter-spotlight` | Marketplace 冬季 Spotlight 12/22–1/4 + 服务器冬季节庆 | 2026-12-21 文中 | A |
| VRChat | `vrchat-89979-concurrent` | Steam 同时在线 89,979 人创新高（Steam 单平台） | 2026-12-26 峰值 | B |
| VRChat | `vrchat-nye-bbno` | bbno$ + Ironmouse 跨年演出，1/1 04:40 UTC，全平台免费 | 2026-12-10 公告 | A |
| VRChat | `vrchat-kaguya-live` | Cosmic Princess Kaguya! 12/26 12:00 UTC 在 VRChat 演出 | 2026-12-23 公告 | A |
| VRChat | `vrchat-miku-yozora` | 初音未来 YOZORA PROGRAM 12/5、12、19 共 9 场免费演出 | 2026-12-04 公告 | A |
| VRChat | `vrchat-release-2026-4-2` | 2026.4.2：Live Now、Public Instance Ownership、World Upvotes、桌面直臂控制 | 2026-11-24 | A |
| VRChat | `vrchat-ai-labeling` | 10 月旧闻：95% 受访者希望标注，VRChat 暂不设 AI 标签/过滤器 | 2026-10-30 转载 | C（二手） |
| Console | `gta6-55-percent` | GTA 6 发售三周仍占玩家时长 55%，整体时长 -39%（22,585 人样本） | 2026-12-18 | B |
| Console | `gta6-november-charts` | 英国 ONS +0.3%、美国 11 月支出 +31% 至 $7.14B、Newzoo 主机收入/MAU 第一 | 2026-12-17/18 | B |
| Console | `ny-game-awards-2027` | GTA 6 获 6 类 8 项提名；2027 新增 3 个类别 | 2026-12-16 | B |
| Console | `steam-machine-love` | PC Gamer 作者自述爱死 Steam Machine：便利、mod、但 RAM 危机推高价格 | 2026-12-26 | B |
| Console | `xbox-skydance-halo-warcraft` | 光环首部剧情长片、魔兽剧集（Kilter Films 三人执行制片） | 2026-12-18/19 | A+B |
| Console | `genai-game-dev-debate` | Paradox 强制 AI 争议、Bleszinski 称绝大多数开发者都在用、Tabletop Simulator 承认 AI 辅助编程 | 2026-12-18/21/28 | B |
| Console | `danganronpa-2x2-leak` | Spike Chunsoft 对泄露片段「firm action」、严重者追究法律行动 | 2026-12-26 | B |
| Console | `ea-savvy-entertainment` | EA 加入 Savvy Entertainment，Andrew Wilson 兼任 CEO | 2026-12-16 | B |
| Console | `gamemaker-layoffs` | GameMaker 商业模式调整并裁员，负责人 Russell Kay 回应 | 2026-12-17 | B |
| Console | `eu-state-aid-games` | 欧盟国家援助新规首次明确覆盖游戏，2027-01-01 适用 | 2026-12-16 | B |
| ACG | `boonie-bears-we-2027` | 《熊出没·我们》定档 2027-02-06（大年初一），系列第 13 部 | 2026-12-29 | A |
| ACG | `house-of-the-dragon-piracy-2026` | 《龙之家族》S3 登顶 TorrentFreak 2026 盗版下载榜 | 2026-12-29 | A |
| ACG | `harry-potter-hbo-premiere` | HBO 新版《哈利·波特》首播三天 4680 万；Ellison 称赞 | 2026-12-28/29 | C（导语）+既有资料 |
| ACG | `cctv-spring-festival-2027-venues` | 2027 总台羊年春晚分会场：太原、南昌、广州、敦煌 | 2026-12-29 | A |
| ACG | `xo-kitty-cancelled` | 《XO, Kitty》三季后被 Netflix 取消，Anna Cathcart 发文 | 2026-12-29 | C（导语） |
| ACG | `filoni-star-wars-recycling` | Dave Filoni 反驳「回收星战角色」说法 | 2026-12-29 | C（导语） |
| ACG | `acg-kaguya-vrchat` | 跨频道：Kaguya VRChat 演出 | 2026-12-26 | A |
| ACG | `acg-miku-yozora` | 跨频道：初音未来 YOZORA PROGRAM | 2026-12-04 | A |
| ACG | `acg-danganronpa-2x2-leak` | 跨频道：Danganronpa 2x2 泄露 | 2026-12-26 | B |
| Photo | `leica-q2-monochrom` | 派友 23,800 元二手 Q2 Monochrom 体验：13 档动态范围、10 万 ISO | 2026-12-29 | A |
| Photo | `lightlog-film-app` | 胶片记录 App LightLog：参数、参考图、批量写 EXIF；Plus 8/68/298 元 | 2026-12-20（RSS 12-29 再列） | A |
| Photo | `lexar-muse-ssd` | 雷克沙 Muse 缪斯：全球最薄、磁吸接口、512GB 1498 元 / 1TB 2668 元 | 2026-12-29 | A |
| Photo | `iphone-18e-camera-button-rumor` | 爆料：iPhone 18e 模具升级，或增设相机控制按钮（未官宣） | 2026-12-29 | C（爆料） |
| Photo | `pc-hardware-highlights-2026` | PC Gamer 2026 硬件亮点：昆虫大脑玩 Doom、binocular overlap、跳舞音箱等 | 2026-12-26/27 | B |
| Fitness | `chen-lin-100km-dq` | Chen Lin 深圳 100km 夺冠后被取消成绩：缺充电线；申诉中 | 2026-12-29 | A |
| Fitness | `new-year-climb-2027` | 2027 全国新年登高健身大会 1/1 开幕，主会场居庸关长城、江郎山 | 2026-12-29 | A |
| Fitness | `china-148-world-titles-2026` | 2026 年中国运动员 32 个项目 148 个世界冠军 | 2026-12-29 | A |
| Fitness | `pickleball-finals-guangzhou` | 全国全民健身大赛职工匹克球总决赛广州举行，28 队 341 人 | 2026-12-29 | A |
| Fitness | `nhs-heart-attack-warning` | NHS 警告年末心梗高峰：12/30–31 入院比平时高近五分之一 | 2026-12-29 | A |
| Opensource | `droidmony-harmonyos-android` | Droidmony：安卓上以应用运行 HarmonyOS 7，无需刷机/Root/虚拟机，120Hz | 2026-12-29 | A |
| Opensource | `pocketnt-0-2-9` | PocketNT 0.2.9：免 root 在安卓跑未修改 Windows 程序，1.9K Star | 2026-12-29 | A |
| Opensource | `deepin-27-agent-os` | deepin 27 前瞻：Agent OS，权限可追踪可撤销，计划接入 ChatGPT/Claude/WorkBuddy 等 | 2026-12-29（前瞻 12-28） | A |
| Opensource | `deepseek-v41-ascend` | 日经：DeepSeek V4.1 Flash 改进版 12/14 发布，训练同时用英伟达与华为芯片 | 2026-12-29 | B |
| Opensource | `deepseek-outage-dec29` | DeepSeek 12 月第 10 次故障：15:25–15:59、16:41–17:09 两次性能下降 | 2026-12-29 | A |
| Opensource | `ai-jobs-entry-level` | WSJ：AI 压低初级程序员招聘，资深更抢手；数据中心建设成就业最大拉动 | 2026-12-29（WSJ 12-28） | B |
| Opensource | `anthropic-claude-desktop-test` | Anthropic 承认 Claude Desktop 反欺诈测试：<10% 个人账号，已关闭并删数据 | 2026-12-29 | A |
| Opensource | `moore-threads-ai-compute` | 摩尔线程张建中：中美 AI 算力 1:7，2027 年 5 万亿参数才够竞争 | 2026-12-29 | A（厂商口径） |
| Opensource | `us-data-center-permits-2026` | 2026 美国数据中心建设许可 +83%，弗吉尼亚近半 | 2026-12-29 | B |
| Opensource | `ai-native-games-36kr` | 36氪：WorldOS 年化营收千万美元级；AI 进入游戏研发运营 | 2026-12-29 | B（RSS 全文） |

---

## 一、Minecraft（建议频道 slug：`minecraft`）

### 1.1 `mc-deep-freeze` — Deep Freeze：年度最后一个免费 game drop

- **标题建议**：《Deep Freeze 上线：今年最后一个免费更新，用冰球打 frostbite》
- **日期**：2026-12-08（官方文章 `Published 12/8/26`，未标时刻/时区）
- **来源**：Minecraft 官方（作者 Sofia Dankis）— <https://www.minecraft.net/en-us/article/play-deep-freeze>
- **核实**：A｜官方文章正文已读（正文仅两段；meta description 有补充）
- **已核实事实**：
  1. 官方称 Deep Freeze 是「the last game drop of the year」，已在 Minecraft: Bedrock Edition 与 Java Edition **免费**上线（原文 `free*`）。
  2. 文中列出的内容包括：用 **ice balls** 击退 **frostbite mobs**、用 **snow bricks** 建造 **snow forts**、欣赏 **ice crystals**，以及「many other frozen features」。
  3. 官方 meta 描述原文：`Battle frostbite mobs with ice balls, build snow forts with snow bricks, and discover ice crystals among the new frozen features.`；文章把世界形容为「everything seems covered in ice」。
  4. 脚注：需拥有 Bedrock 或 Java 版本（单独出售）；主机在线多人需对应平台的在线订阅（单独出售）。
- **口径 / 限制 / 未证实**：文章很短，**未给**版本号、更新日志、生物数值、方块合成表、上线具体时刻；「免费」指 game drop 本身免费，仍需本体。不要补写官方文中没有的机制。
- **讨论角度**：① 今年的更新节奏（最后一个 game drop）你满意吗？② 冰系更新里最想先玩哪一项：打 frostbite、搭雪堡还是找冰晶？③ 免费 drop 与付费 Marketplace 内容并行，你怎么看？

### 1.2 `mc-snowball-showdown` — Snowball Showdown：三队雪球大战（12/26–1/2）

- **标题建议**：《Snowball Showdown 开打：三队混战、56 个 Icebreakers、四款披风怎么拿》
- **日期**：公告 2026-12-21（`Published 12/21/26`）；活动 **2026-12-26 10:00 PT – 2027-01-02 23:59 PT**（PST=UTC-8，换算约 2026-12-26 18:00 UTC – 2027-01-03 07:59 UTC）
- **来源**：Minecraft 官方（作者 Sofia Dankis）— <https://www.minecraft.net/en-us/article/snowball-showdown>
- **核实**：A｜官方文章正文 + 奖励细则已读
- **已核实事实**：
  1. 活动在 **Bedrock** 的冬季主题服务器举行，12 月 26 日至 1 月 2 日；官方 credits：**Timbers Studio**（创意方向、项目管理、宣传物料）、**Cubecraft**（基础设施、玩家安全、服务器管理）、**Soul Studios**（体验设计与开发）、**Embody Games**（外观与素材）。
  2. 三支队伍：**Arctic Allays、Frosty Foxes、Frozen Frostbite**；加入时选队并锁定，不可换队；每队有两位 Minecraft 内容创作者 **Cold Coaches**（共六名队长）。
  3. 玩法：用 blasters 发射雪球；击碎漂浮的黄色方块 **+10 XP**、红色三角 **+25 XP**、冰晶 **+100 XP**；升级项含回血、雪球伤害/速度等；**等级上限 100**；受伤过多会丢一半技能点；可按 EU / US / Asia 选区域，可单人或组队（队长有皇冠标记）。
  4. 奖励：完成 **Daily Icebreakers** 解锁三款队伍披风（需在 8 天活动期内完成每日团队活动，约 2027-01-03 发放）；获胜队伍成员且满足参与条件可再得 **Champions Cape**（按队伍总积分判定，获胜队伍在 Minecraft.net 公布）；个人完成全部 **56 个 icebreakers** 也可得 **Avalanche Cape**；披风自动发放到参与用的微软账号，在 Java 版用同一账号登录也能看到。
  5. 观看奖励：在开启 drops 的 **Twitch 或 TikTok** 观看合格 Minecraft 直播累计 **≥15 分钟**可得兑换码；六位队长的 Twitch 频道各有专属外观；官方称最多可拿 **8 个**观看任务奖励；兑换码须在 **2027-03-31 23:59 PT** 前于 `minecraft.net/redeem` 兑换，数量有限。
  6. 页面顶部 `UPDATE`：第二天战况 **Frosty Foxes 第一、Arctic Allays 第二**（未标更新时间，非最终结果）。
- **口径 / 限制 / 未证实**：活动与奖励时间均以 **PT** 为准；「8 天」是免责声明口径；披风为外观、不可转让/退款；地区与余额限制适用；每日奖励每账号限 1；Twitch/TikTok 的 drop 由平台处理。`UPDATE` 无时间戳，排名不要当最终成绩。
- **讨论角度**：① 你选哪队？为什么？② 「选队即锁定 + 每日任务」的 FOMO 设计，你觉得好玩还是累？③ 看直播拿奖励 vs 自己打，哪个更划算？

### 1.3 `mc-humblers-awaken` — Minecraft Dungeons II 首个 DLC「The Humblers Awaken」

- **标题建议**：《Dungeons II 首个 DLC 上线：Sift 地下新威胁、经典皮肤回归、雪傀儡披风》
- **日期**：2026-12-01（`Published 12/1/26`）
- **来源**：Minecraft 官方（作者 Per Landin）— <https://www.minecraft.net/en-us/article/the-humblers-awaken-out-today>
- **核实**：A｜官方文章正文已读
- **已核实事实**：
  1. 官方称这是 **Minecraft Dungeons II 的首个 DLC**；故事发生在 **the Sift** 维度地下，古老威胁苏醒；玩家深入 Sift 未探索区域，面对全新 mobs、区域与装备，并调查动乱原因。
  2. 同日上线**免费更新**：新挑战、更多武器与护甲，以及初代 Minecraft Dungeons 的经典皮肤 **Hal、Hex、Adrienne**，和穿原版服装的 **Valorie**。
  3. **Brave Haven** 提供 **Daily 与 Weekly trials**：规则扭曲型 modifiers + 更高难度，例子包括巨型蜘蛛、持续 TNT 爆炸、灵魂弹。
  4. 免费 **Snow Golem Cape**：在 Dungeons II 中用关联微软账号兑换码 **ALWAYSFROSTY**，即可在 Dungeons II 与 Minecraft 中获得；兑换截止 **2026-12-31**。
  5. 页面 `Update` 称已修复 **PS5** 上 Deluxe Edition / Deluxe Upgrade 玩家在发售时无法进入该 DLC 的问题。
- **口径 / 限制 / 未证实**：PS5 修复为文章内 Update（无独立时间戳）；披风兑换限每账号一次、数量有限；「首个 DLC」为官方表述；官方未给 DLC 售价、流程时长、具体 mob 名称。
- **讨论角度**：① 你为 DLC 买单还是只拿免费更新？② Brave Haven 的「规则扭曲 + 高难度」试炼好玩吗？③ 经典皮肤回归：Hal、Hex、Adrienne、Valorie 你选谁？

### 1.4 `mc-new-year-sale-2026` — Minecraft Marketplace 新年特卖（12/17–1/12）

- **标题建议**：《Minecraft 新年特卖：33% off、每日 75% doorbuster，送礼还能拿 Puffy Pine Parka》
- **日期**：2026-12-17（`Published 12/17/26`）；特卖 **2026-12-17 10:00 PT – 2027-01-12 10:00 PT**（约 18:00 UTC – 18:00 UTC）
- **来源**：Minecraft 官方（作者 Silva Kuusniemi）— <https://www.minecraft.net/en-us/article/new-years-sale-2026>
- **核实**：A｜官方文章正文 + 免责声明已读
- **已核实事实**：
  1. 特卖期间 Marketplace 内容 **33% off**，官方点名 **Aether Legends**、**Prizma Visuals 2.2**。
  2. 每天 1 个 **doorbuster**，**75% off**；官方点名的 doorbuster 例子：**The Bloop**、**Biomes O' Plenty**。
  3. 年底前通过游戏内 Marketplace 与 Dressing Room 送出符合条件的礼物，可免费获得 **Puffy Pine Parka**；每账号限 1 件，送礼后 24 小时内在物品栏出现。
  4. **时间冲突**：正文写 `gift before December 31 10AM PT`；同页免责声明写 `December 31, 2026 (10:00PM PT)`。
  5. 免责声明：需 Bedrock；**Minecoins、订阅（Marketplace Pass、Realms Plus）、独家内容、Featured Servers 物品与免费物品不参与**送礼活动。
- **口径 / 限制 / 未证实**：送礼截止时间正文与免责声明冲突（10AM vs 10PM PT），引用时务必注明；「33% off / 75% off」为官方表述，具体商品与库存以商店为准；特卖结束时间为 2027-01-12 10:00 PT。
- **讨论角度**：① 今年特卖你准备买什么？② 每日 doorbuster 是惊喜还是「逼你天天上线」？③ 送礼才送的外套：你会为了外套送礼吗？

### 1.5 `mc-gta6-bleed` — Ampere：GTA 6 从 Minecraft 抢走最多「彻底转投」的玩家

- **标题建议**：《GTA 6 从 Minecraft 抢走的玩家最多？Ampere 说 440 万人转来、53% 没回流》
- **日期**：2026-12-17 17:51 UTC（GamesIndustry.biz）
- **来源**：GamesIndustry.biz（引 Ampere Analysis）— <https://www.gamesindustry.biz/gta-6-stole-the-most-players-from-minecraft>
- **核实**：B｜GI 正文已读；Ampere 数据为分析机构估算
- **已核实事实**：
  1. Ampere 研究 GTA 6 11 月发售时玩家从哪些游戏迁移；**「完全转投」最多的是 Minecraft**：10 月玩过 Minecraft 的人中有 **440 万**在 11 月开始玩 GTA 6，其中 **53%（230 万）**在 11 月完全没再回 Minecraft。
  2. 其他「未回流比例」：EA Sports FC 26 **51%**、Battlefield 6 **50%**、GTA 5 **37%**、Rocket League **30%**、Roblox **27%**。
  3. Fortnite 10 月玩家中有 **1,030 万**在 11 月玩 GTA 6，但仅 **200 万**停止玩 Fortnite，其余 **830 万**两边都玩；Call of Duty 有 **740 万**转来、其中 **580 万（78%）**两边都玩；EA Sports FC 27 有 **630 万**转来、**490 万（78%）**两边都玩。
  4. Ampere 高级研究经理 **Louise Wooldridge** 的 caveat：GTA 6 于 **11 月 19 日**发售，部分「共享玩家」可能只是 11 月早些时候玩过原游戏、之后没再回来；部分流失也属于自然用户更替；Ampere 将在 **1 月**发布后续报告。
- **口径 / 限制 / 未证实**：估算/样本方法未披露；「switching」以「10 月玩过、11 月玩 GTA 6 且 11 月未回原游戏」定义；**不能写成「Minecraft 流失了 230 万玩家」**——这是样本推算的 10 月玩家中的比例。
- **讨论角度**：① 你身边有人因为 GTA 6 暂时不玩 MC 了吗？② 「两边都玩」的 830 万 Fortnite 玩家说明大作未必零和？③ 1 月后续报告你最想看什么？

### 1.6 `mc-winter-spotlight` — Marketplace 冬季 Spotlight 与服务器冬季节庆（轻量话题）

- **标题建议**：《除了雪球大战，Minecraft 还有这些冬季节庆可以玩》
- **日期**：文章 2026-12-21；活动 **12 月 22 日–1 月 4 日**（年份按上下文为 2026–27）
- **来源**：Minecraft 官方 Snowball Showdown 文章「More ways to play」段落 — <https://www.minecraft.net/en-us/article/snowball-showdown>
- **核实**：A｜官方文章段落已读
- **已核实事实**：
  1. 12 月 22 日至 1 月 4 日，Marketplace 的 **Winter Spotlight** 提供冬季主题 pack。
  2. 服务器 tab 有冬季特别活动，官方举例：**Farm it!**（种作物、养作物、做货）、**Rob a Mob**（偷神秘蛋）、**Treasure Hunt**（找牛奶与饼干）。
- **口径 / 限制 / 未证实**：仅为官方文章中的一段，未给 pack 名称/价格/玩法细节。
- **讨论角度**：① 冬季 pack 里你最想推荐哪一个？② 服务器冬季节庆你玩过哪些？

---

## 二、VRChat（建议频道 slug：`vrchat`）

### 2.1 `vrchat-89979-concurrent` — VRChat 在 Steam 的同时在线人数创新高 89,979

- **标题建议**：《VRChat 同时在线 89,979：差一点 9 万，Steam 单平台的新纪录》
- **日期**：峰值 **2026-12-26**（PC Gamer 文中 `Just yesterday`，报道时间 2026-12-27 18:01 UTC）
- **来源**：PC Gamer（作者 Justin Wagner，引 SteamDB）— <https://www.pcgamer.com/games/vr/vrchat-hits-a-new-all-time-concurrent-player-count-peak-on-steam-for-the-holidays-nearly-a-decade-after-release/>
- **核实**：B｜PC Gamer 正文已读；数据为 SteamDB 的 Steam 单平台口径
- **已核实事实**：
  1. SteamDB 数据显示 VRChat 于 12 月 26 日在 **Steam 上的同时在线人数达到 89,979 人**的新高，「差点摸到 9 万」。
  2. PC Gamer 发稿时在线 **58,820** 人；游戏 **2017 年 2 月**发售，接近 10 年。
  3. 文章称 VRChat 每逢新年都会刷新纪录（人们试用新头显）；并称它无需 VR、也无需 Steam 即可玩（原文 `you don't need VR nor Steam to play it`）。
  4. PC Gamer 提到跨年 **bbno$** 虚拟演唱会将在节日期间举行。
- **口径 / 限制 / 未证实**：**Steam 单平台同时在线，不是全平台总在线**；「历史新高」为 PC Gamer/SteamDB 口径，不是 VRChat 官方新闻稿。
- **讨论角度**：① 你是因为新头显入坑的吗？② 一个「不算游戏」的社交应用为何能留人？③ 跨年演出会再破纪录吗？

### 2.2 `vrchat-nye-bbno` — 跨年：bbno$ + Ironmouse，VRChat NYE 2027

- **标题建议**：《bbno$ 和 Ironmouse 要在 VRChat 陪你跨年：免费、全平台、不用 VR》
- **日期**：公告 2026-12-10 17:27 UTC（Steam 公告 `date`）；演出 **2026-12-31 23:40 ET = 2027-01-01 04:40 UTC**
- **来源**：VRChat 官方 Steam 公告「New Year's Eve with bbno$!」— <https://steamstore-a.akamaihd.net/news/externalpost/steam_community_announcements/1851729137115488>
- **核实**：A｜官方公告正文已读
- **已核实事实**：
  1. **bbno$** 将在 VRChat 跨年演出，特别嘉宾 **Ironmouse**；12 月 31 日 23:40 ET 开始（1 月 1 日 04:40 UTC）。
  2. **免费，无需 VR**；下载 VRChat 即可，Steam/PC、独立 Meta Quest 头显、iPhone 与 Android 的 VRChat app 全平台可看。
  3. 演出在全新 NYE 世界举行，官方形容为 `a love letter to y2k style, à la frutiger aero`；12 月 31 日全天（不论时区）**「VRChat NYE 2027」**世界会出现在特别列表里。
  4. 12 月 31 日全天有社区内容直播（`all-day stream, featuring community-made content`）；世界内有社区的 **booths、posters、graffiti**；商店会上架 bbno$ 主题内容。
  5. 带朋友：在 `vrch.at/nye27-steam` 免费登记领票 → 获得邀请码 → 朋友登记 → 两人都得到一只 **companion**（官方只给谜语：`he'll keep your papers together and organized`）。
- **口径 / 限制 / 未证实**：演出时长公告未提；「全天直播」无节目单；companion 具体名称/外观未公布；主题商品未公布价格；「all day」指世界展示，非演出时长。
- **讨论角度**：① 你会在哪个平台看？② 带朋友拿 companion 的拉新设计，你吃这一套吗？③ y2k / frutiger aero 审美你怎么看？

### 2.3 `vrchat-kaguya-live` — Cosmic Princess Kaguya! 角色在 VRChat 现场演出

- **标题建议**：《Cosmic Princess Kaguya! 角色 12/26 在 VRChat 开唱，Black onyX 助阵》
- **日期**：公告 2026-12-23 18:23 UTC；演出 **2026-12-26 12:00 UTC**（21:00 JST / 07:00 EST / 04:00 PST）
- **来源**：VRChat 官方 Steam 公告 — <https://steamstore-a.akamaihd.net/news/externalpost/steam_community_announcements/1852363463756555>
- **核实**：A｜官方公告正文已读
- **已核实事实**：
  1. 动画电影《Cosmic Princess Kaguya!》角色将在 12 月 26 日于 VRChat 演出，属于电影世界观中的 **「Tsukuyomi Kansha-sai: Mecha-Uma Pancake Party」**感恩节。
  2. **Kaguya、Iroha、Yachiyo** 在世界 live stage 演出；电影中的 rival group **Black onyX** 作为特别嘉宾登场。
  3. 电影里 **Tsukuyomi** 是线上虚拟空间；VRChat 中有官方版 Tsukuyomi 世界；演出可中途加入/离开；**全平台可看、无需 VR**。
  4. 演出前可逛 Tsukuyomi 世界：**Yachiyo 教 VRChat 操作**、**fan art exhibition**、休息座位；live stage 于 12 月 26 日（JST）开放，世界名 `【公式】ツクヨミ感謝祭ライブ会場【超かぐや姫！】`。
  5. 主办方要求**使用从原作者处获得授权的 avatar**；可能移除骚扰表演者或观众的人；特效加载速度视设备与网络而定。
- **口径 / 限制 / 未证实**：公告未给演出时长、曲目、重播安排；世界链接 `vrchat.com/home/launch?worldId=wrld_2dfd7562-8127-4091-856b-f34a2947b22b`，短链 `vrch.at/kaguya-steam`。
- **讨论角度**：① 电影角色「走进」VRChat，你怎么看这种联动？② 你是为了看演出还是逛世界？③ 授权 avatar 的规定合理吗？

### 2.4 `vrchat-miku-yozora` — 初音未来 YOZORA PROGRAM 免费演出

- **标题建议**：《初音未来 YOZORA PROGRAM 免费开唱：4 首歌、9 场、PC/Quest/手机都能看》
- **日期**：公告 2026-12-04 18:29 UTC；演出 **12 月 5、12、19 日 00:00、05:00、13:00 UTC**
- **来源**：VRChat 官方 Steam 公告 — <https://steamstore-a.akamaihd.net/news/externalpost/steam_community_announcements/1851095567579428>
- **核实**：A｜官方公告正文已读
- **已核实事实**：
  1. **免费、无需买票、无需 VR**；所有场次内容相同，错过可看另一场。
  2. 曲目（官方列 4 首）：`"Bloom Out"`（2026，RinYuu ver.）by **emon(Tes.)**；`"Stardust Roller Coaster"`（2025，Unasaka ver.）by **Camellia**；`"Milkomeda"`（2024，OgiPote ver.）by **marasy**；`"Senbonzakura"`（2023，Naoki Saito ver.）by **Kurousa-P**。
  3. 演出时间 **12 月 5、12、19 日的 0:00、5:00、13:00 UTC**；活动世界 24 小时开放至 **12 月 20 日**，但 live 演出只在上述时间。
  4. 商店：新商品 + 回归商品，**Hatsune Miku (Mikudayo) Companion** 回归；售卖至 **12 月 20 日**。
  5. 观看：PC、独立 Meta Quest、iPhone/Android VRChat app；搜索世界 `HATSUNE MIKU YOZORA PROGRAM 2026` 或世界 `wrld_e9de2a2c-9ff5-4bef-aebe-c399737d7a6c`；活动指南 `discovervr.chat/miku/playback`。
- **口径 / 限制 / 未证实**：世界关闭的具体时刻未给（只说 until Dec 20）；「9 场」为 3 天 × 3 时段（编辑计算，公告未写总场次数字）；曲目版本/年份以公告为准。
- **讨论角度**：① 你抢到哪一场？② 这 4 首里你的入坑曲是哪首？③ 虚拟演唱会免费 + 卖周边，能成为常态吗？

### 2.5 `vrchat-release-2026-4-2` — VRChat 2026.4.2 更新

- **标题建议**：《VRChat 2026.4.2：桌面用户终于有 Direct Arm Control 了》
- **日期**：2026-11-24 21:15 UTC（Steam 公告 `date`）
- **来源**：VRChat 官方 Steam 公告 — <https://steamstore-a.akamaihd.net/news/externalpost/steam_community_announcements/1849827110447858>；详细补丁 `https://docs.vrchat.com/docs/vrchat-202642`
- **核实**：A（公告正文）；补丁页本次未抓取
- **已核实事实**：
  1. **Release 2026.4.2** 已上线。
  2. 更新 **「Live Now」tab**。
  3. 推出 **Public Instance Ownership**、**World Upvotes**。
  4. 为**桌面用户**推出 **Direct Arm Control**；公告写 `& more`，未展开。
- **口径 / 限制 / 未证实**：公告很短；各项功能细节在补丁页（本次未抓），不要编具体行为。
- **讨论角度**：① 桌面用户的 Direct Arm Control 你试了吗？② Public Instance Ownership 能解决公共房间的什么问题？③ World Upvotes 会不会变成刷票？

### 2.6 `vrchat-ai-labeling` — 旧闻：VRChat 调查后决定暂不设 AI 标签/过滤器

- **标题建议**：《95% 受访者想要 AI 标注，VRChat 为什么决定再等等？》（**务必写明是 10 月底旧闻**）
- **日期**：PlayGround.ru 经 Steam 新闻转载 **2026-10-30 22:43 UTC**；文中称团队 **10 月 28 日**发布调查结果
- **来源**：PlayGround.ru（俄媒）— <https://steamstore-a.akamaihd.net/news/externalpost/PlayGround.ru%20-%20%D0%BE%D1%84%D0%B8%D1%86%D0%B8%D0%B0%D0%BB%D1%8C%D0%BD%D0%B0%D1%8F%20%D0%B3%D1%80%D1%83%D0%BF%D0%BF%D0%B0/1847920302240693>
- **核实**：C｜二手转述；VRChat 官方调查原文本次未直接抓取
- **已核实事实**：
  1. 俄媒称 VRChat 团队 10 月 28 日公布平台状况调查结果：**95%** 受访者希望有某种形式的 AI 标注。
  2. 团队决定暂不引入「AI 生成」专门标签，也不加此类内容过滤器。
  3. 原因之一：用户提出的标注方案太多——调查记录了 **3,141 种组合**，没有任何一种获得超过 **10%** 的票。
  4. 团队担心强制标注适得其反：有人诚实标注、有人把 AI 生成/辅助内容冒充纯手工 → 引发用户「自发调查」、猜疑和骚扰未用 AI 的创作者；团队称这「可能催生我们不想鼓励的负面行为模式」。
  5. 部分社区成员不满：质疑调查意义；也有人认为过滤器本意是让每个人自行隐藏不想要的内容；截至该文发稿 VRChat 未单独回应批评。
- **口径 / 限制 / 未证实**：**这是 10 月底旧闻**，若在 12 月底/1 月引用必须写明时间；数字与引语均来自俄媒转述，不是 VRChat 官方原文；「95% 希望标注」的问卷样本量/措辞未知；原 Steam 条目因俄文标题编码问题已本地转码，标题原文意为「VRChat 开发者拒绝标注 AI 内容，尽管 95% 受访玩家支持」。
- **讨论角度**：① 平台该不该强制标注 AI 内容？② 「标注会引发猎巫」是合理担忧还是借口？③ 过滤器 vs 标签，你更想要哪个？

---

## 三、主机 / 独立游戏 / 行业（建议频道 slug：`console`）

### 3.1 `gta6-55-percent` — GTA 6 发售三周仍占玩家时长 55%，整体时长下降 39%

- **标题建议**：《GTA 6 三周后还占玩家 55% 时长：Open World 追踪了 22,585 人》
- **日期**：2026-12-18 13:34 UTC（GamesIndustry.biz）
- **来源**：GamesIndustry.biz（引 Open World 追踪研究）— <https://www.gamesindustry.biz/gta-6-still-accounts-for-55-of-players-gaming-time-three-weeks-after-launch-according-to-new-data>
- **核实**：B｜GI 正文已读；Open World 为游戏咨询公司，数据为样本追踪
- **已核实事实**：
  1. GTA 6 发售三周后仍占其玩家总游戏时长的 **55%**；整体游戏时长较发售前**下降 39%**，竞品只收复一小部分。
  2. Open World 追踪 **22,585 名**有发售前游玩记录的 GTA 6 玩家、**30 款游戏**，时间 **2026-11-18 至 12-08**。
  3. 竞品平均收复约**四分之一**流失玩家和 **44%** 的发售前时长；30 款游戏中 **26 款**在第 2、3 周游玩时长回升，但「中位游戏仍只有 GTA 6 发售周玩家发售前时长的 **42%**」。
  4. **Rainbow Six Siege** 几乎收复全部时长（**99%**），周活约为发售前的三分之二，人均时长多 **50%**；**Fortnite** 靠迷你赛季 Treasure Hunters 赢回约 **46%** 流失玩家，但随后周末日活约为 **12 月 5 日**决赛日的一半；**Call of Duty** 仅收复 **25%** 发售前时长，**The Division 2** 为 **30%**。
  5. Open World 研究与数据分析执行副总裁 **Kerri Norton**：多数人还没把时间还给其他游戏，而是先回到「非游戏日常」；她建议发行商思考「今晚不想错过」的理由。
- **口径 / 限制 / 未证实**：Open World 是游戏咨询公司；样本为追踪的 GTA 6 玩家，不是全量玩家；「55% / 39% / 44% / 42%」均为该样本口径；引语为 Norton 原话（英文原文见 GI）。
- **讨论角度**：① 大作吃掉 55% 时长，对行业是繁荣还是挤压？② 你回归其他游戏了吗？③ R6 的 99% 收复说明什么？

### 3.2 `gta6-november-charts` — GTA 6 的 11 月成绩单：英国 ONS、美国支出、Newzoo 三份数据

- **标题建议**：《三份 11 月数据看 GTA 6：英国零售 +0.3%、美国支出 +31%、Newzoo 主机双榜第一》
- **日期**：ONS 2026-12-18 15:12 UTC；美国支出 2026-12-17 14:00 UTC；Newzoo 2026-12-17 15:02 UTC
- **来源**：GamesIndustry.biz（分别引 ONS / Circana / Newzoo）— <https://www.gamesindustry.biz/gta-6-helps-boost-uk-retail-sales-index-by-03-in-november-ons-reports> ；<https://www.gamesindustry.biz/gta-6-and-ocarina-of-time-boost-us-video-game-spending-31-to-714bn-in-november-2026> ；<https://www.gamesindustry.biz/gta-6-tops-newzoos-november-console-revenue-and-mau-charts-after-12-days-on-sale>
- **核实**：B｜GI 正文已读；三套数据口径不同
- **已核实事实**：
  1. **英国 ONS**：11 月零售销售量环比 **+0.3%**，媒体归因包括 GTA 6 与《塞尔达传说：时之笛》重制版及黑五折扣；ONS 高级统计师 **Hannah Finselbach** 称二手店、电脑店、玩具店反映游戏与主机卖得好。GI 首段用 `retail price index`、第二段用 `retail volumes increased 0.3%`，RSS 标题用 `retail sales index by 0.3%`，**措辞不一致**。
  2. **英国补充**（GI 引 RSM UK / NielsenIQ）：电子销售同比 **+35%**；GTA 6 三天首发期英国游戏零售额周环比 **+99%** 至 **1.42 亿英镑**；实体销售 **3,200 万英镑**，占英国实体软件总销量 **74%**，其中 **88%** 发生在 **11 月 19 日**发售日。
  3. **美国 Circana**：11 月游戏支出同比 **+31%** 至 **71.4 亿美元**，创 11 月纪录；GTA 6 成为美国历史上最大游戏首发（一个月内），PS5 与 Xbox Series 销量第一；《时之笛》重制版 11 月 5 日发售后超过《Donkey Kong Bananza》成为 Switch 2 最畅销游戏；主机硬件支出 **+56%** 至 **11 亿美元**（Switch 2 +82%、Xbox Series +207%、PS5 +26%）；配件 **+22%** 至 **4.03 亿美元**。
  4. **Newzoo**：GTA 6 发售 **12 天**即登顶 11 月主机收入与 MAU 榜，并领跑 1–11 月新游戏收入榜；主机收入 Top 20 为**美英德法西意六国**口径，前五：GTA 6、EA Sports FC 27、Fortnite、《时之笛》重制版、Call of Duty HQ；PC 收入第一为 Fortnite（与《海贼王》联动后）。
- **口径 / 限制 / 未证实**：三个来源口径不同（英国零售销售量/额、美国游戏支出、六国主机收入/MAU），**不要合并**；GTA 6 发售日为 11 月 19 日；Newzoo Top 20 为六国主机收入口径。
- **讨论角度**：① 游戏成了英国零售的「救命稻草」？② 美国 11 月游戏支出 +31%，你贡献了多少？③ 主机硬件销量大涨说明什么？

### 3.3 `ny-game-awards-2027` — New York Game Awards 2027：GTA 6 获 6 类 8 项提名

- **标题建议**：《NYGA 2027 提名：GTA 6 八提六类，新增最佳恐怖/多人/配角奖》
- **日期**：2026-12-16 09:17 UTC
- **来源**：GamesIndustry.biz — <https://www.gamesindustry.biz/gta-6-receives-eight-nominations-across-six-categories-for-new-york-game-awards-2027>
- **核实**：B｜GI 正文已读
- **已核实事实**：
  1. GTA 6 获 **8 项提名、跨 6 个类别**：**Best Game of the Year、Best Writing、Best World、Best Music**。
  2. **Lead Actor**：Dylan Rourke（饰 Jason Duval）与 Manni L. Perez（饰 Lucia Caminos）；**Supporting Actor**：Bobby Moynihan（饰 Cal Hampton）与 Stephen Root（饰 Brian Heder）。
  3. 2027 年新增 3 个类别：**Best Horror Game、Best Multiplayer Game、Best Supporting Actor**；**Troy Baker** 获 Andrew Yoon Legend Award。
  4. **Nintendo** 以 12 项提名（7 类、11 款游戏）成为提名最多发行商；**Control Resonant、Resident Evil Requiem、Big Walk、Mewgenics** 各获 3 项提名并入围 GOTY。
  5. 第 16 届颁奖礼原文写 `January 19, 2026` 在曼哈顿 SVA Theatre 举行，并将通过 NYVCC 的 YouTube/Twitch 与 IGN 直播——年份与「2027 ceremony」矛盾，**疑为笔误**。
  6. 背景（RSS 摘要，未读全文）：GTA 6 此前在 The Game Awards 2026 获 9 项提名中的 8 项，包括 GOTY 与 Manni L. Perez 的最佳表演。
- **口径 / 限制 / 未证实**：原文年份笔误；GTA 6 的「6 个类别」与「8 项提名」对应：GOTY、Writing、World、Music 各 1 + Lead Actor 2 + Supporting Actor 2 = 8；TGA 背景来自 RSS 摘要。
- **讨论角度**：① GTA 6 能否横扫 NYGA？② 新增的最佳恐怖/多人/配角奖合理吗？③ 你最看好哪款独立游戏？

### 3.4 `steam-machine-love` — PC Gamer 作者自述：我爱我的 Steam Machine

- **标题建议**：《「我超爱我的 Steam Machine，不管网上怎么说」：一位 PC Gamer 作者的自白》
- **日期**：2026-12-26 14:00 UTC
- **来源**：PC Gamer（作者 Joshua Wolens）— <https://www.pcgamer.com/hardware/steam-machines/i-bloody-love-my-steam-machine-no-matter-what-the-internet-says-and-i-hope-valve-sticks-to-its-guns/>
- **核实**：B｜正文已读（观点评论）
- **已核实事实**：
  1. 作者自述年底「一时赌气」买了一台 Steam Machine，称它是自己「想要的全部游戏硬件」；他承认这台机器「因 RAM 危机被定价得离谱地贵」，但仍希望 Valve 坚持做硬件。
  2. 背景：Valve 十多年前推出第三方 Linux Steam Machine「几乎没人买」；今年推出第一方 Steam Machine，运行 **SteamOS 3.0 与 Proton**；PC Gamer 的 Andy 在评测中给了 **62%**。
  3. 作者喜欢「主机式」体验：拿起 Steam Controller 就唤醒 TV、主机与上次的游戏；睡眠时后台继续下载；不用面对 Windows PC 的登录/HDR 等折腾。
  4. 相比主机，他看重 mod 自由：恢复 GTA Vice City 被删的电台内容；用 **TSLRCM** 玩 KOTOR 2 删减内容；用 **OpenMW** 跑 Morrowind、**Luxtorpeda** 一键装 fan mod；能自己调设置跑到 60fps（或至少 40fps），而主机要等厂商的 performance mode。
  5. 他的愿望：Steam 能根据用户数据自动为 Machine 配好画质/帧率预设、玩家可分享预设（类似 Steam Input profiles）；他接受 **1440p Medium**，认为「方便、少折腾」比 4K/光追更重要。
- **口径 / 限制 / 未证实**：这是评论/个人观点，不是评测数据；62% 是 PC Gamer 另一篇评测的分数；价格「离谱地贵」是作者评价；mod 举例为作者个人体验。
- **讨论角度**：① 你愿意为「主机式便利 + PC 自由」付溢价吗？② Steam Machine 的最大问题到底是价格还是定位？③ 自动调画质预设，你信 Valve 吗？

### 3.5 `xbox-skydance-halo-warcraft` — Xbox × Skydance：《光环》首部剧情长片、《魔兽》剧集

- **标题建议**：《光环要拍首部剧情长片、魔兽要拍剧集：Xbox 把两大 IP 交给 Skydance》
- **日期**：Xbox Wire **2026-12-18**（署名 Kayleen Walters）；GamesIndustry.biz **2026-12-19 12:23 UTC**
- **来源**：Xbox Wire — <https://news.xbox.com/en-us/2026/12/18/expanding-the-worlds-of-halo-and-warcraft-with-skydance/> ；GamesIndustry.biz — <https://www.gamesindustry.biz/xbox-partners-with-skydance-for-halo-movie-and-warcraft-tv-series>
- **核实**：A（官方公告）+ B（GI 补充）
- **已核实事实**：
  1. Xbox 宣布扩大与 Skydance 的合作：《光环》将开发**首部剧情长片**（first-ever Halo feature film）；《魔兽》将开发**电视剧集**。
  2. 《魔兽》剧集由 **Kilter Films** 的 **Jonathan Nolan、Lisa Joy、Athena Wickham** 执行制片；Kilter Films 曾联合制作《辐射》剧集（GI）。
  3. 公告由 **Kayleen Walters** 署名，她是 **President of XBOX XP**（前 Mojang 负责人，GI）；这是 Xbox XP 旗下首个公告，Xbox XP 是 **10 月成立**的跨媒体部门（GI）；两个项目均**未公布**上映/播出窗口（GI）。
  4. Xbox Wire 列出的既有合作：**2027-07-23** 由 Skydance 的 Warner Bros. 与 Xbox 推出《A Minecraft Movie Squared》（2025 年《A Minecraft Movie》续集）；**2028-06-30** 派拉蒙推出《Call of Duty: Modern Warfare》电影，**Peter Berg** 执导并与 **Taylor Sheridan** 共同编剧；CoD 系列终身收入超 **400 亿美元**。
  5. GI 补充：Halo 电视剧 2022 年由 Paramount 推出、2024 年第二季后取消；2016 年《魔兽》电影评价负面；Skydance 今年收购了 Warner Bros；Skydance 董事长兼 CEO **David Ellison** 与 Xbox CEO **Asha Sharma** 均发表声明。
  6. GI 称双方此前合作「已交付两部 Minecraft 电影」，与 Xbox Wire 称续集 2027-07-23 上映**不一致**（见口径）。
- **口径 / 限制 / 未证实**：无上映/播出时间；「首部剧情长片」为 Xbox 官方表述（此前有 2022 年 Paramount 电视剧）；GI 与 Xbox Wire 关于「两部 Minecraft 电影」的说法冲突，引用时以 Xbox Wire 的日期为准，或写「此前合作《Minecraft》电影系列」；Kilter Films 的 Fallout 剧集信息来自 GI。
- **讨论角度**：① 光环电影你最怕/最期待什么？② 魔兽拍剧集比电影合适吗？③ 游戏 IP 影视化，下一个该是谁？

### 3.6 `genai-game-dev-debate` — 生成式 AI 进游戏开发：Paradox 政策、Bleszinski 言论、Tabletop Simulator 声明

- **标题建议**：《AI 成了「公司方向」：Paradox 强制使用争议、Bleszinski 说大家都在用、Tabletop Simulator 承认 AI 辅助编程》
- **日期**：Paradox **2026-12-18 11:22 UTC**；Bleszinski **2026-12-21 13:47 UTC**；Tabletop Simulator **2026-12-28 22:42 UTC**
- **来源**：GamesIndustry.biz ×2 — <https://www.gamesindustry.biz/paradox-interactive-reportedly-makes-generative-ai-a-company-direction-not-a-personal-choice-with-new-policy-mandating-its-use> ；<https://www.gamesindustry.biz/gears-of-war-creator-cliff-bleszinski-says-vast-majority-of-devs-are-using-ai-though-nobodys-willing-to-admit-theyre-doing-it> ；PC Gamer（作者 Tyler Colp）— <https://www.pcgamer.com/gaming-industry/game-development/tabletop-simulator-dev-uses-ai-assisted-programming-but-denies-use-of-ai-generated-art-following-community-suspicions/>
- **核实**：B｜三篇正文均已读
- **已核实事实（Paradox）**：
  1. GI 引 Vertical Slice 看到的 AI town hall 演示：新政策要求 **`mandatory use`**，并称 **`refusing has consequences`**；员工须 `be ready to show where AI is part of your work and to explain where it is not`；演示称 `What we no longer accept: Opting out. Waiting it out. Hoping AI goes away. Choosing not to build the skill.`
  2. Paradox 数据/分析/AI 副总裁 **Serge de Gosson de Varennes** 据称在 Slack 承认 `the tone [of the presentation] landed badly`；有员工称 AI 使用被纳入绩效评估；一名员工说管理层 `extremely patronising`。
  3. Paradox 发言人回应：过去一年是一系列 **optional town halls**；`regrettably, some of the language and tone used in parts of the presentation was unnecessarily aggressive`，不代表公司想沟通的方式；期望员工探索测试 AI，`the teams have flexibility and freedom`；`we do want them to utilise AI and have a plan for it`。
- **已核实事实（Bleszinski）**：
  4. 《战争机器》创作者 **Cliff Bleszinski** 在 Indie Game Joe 播客说：`vast majority` 的开发者在以某种方式使用 AI，`nobody's willing to admit they're doing it`；他自己 `wouldn't touch it anytime soon`；举《光与影：33 号远征队》早期用生成式 AI 做墙上海报占位为例，称其 `immediately became this scarlet letter`；建议用 **`AI-assisted`** 这个词。
- **已核实事实（Tabletop Simulator）**：
  5. **Berserk Games** 的 **Jason Henry** 发完整 AI 声明：承认使用 **`AI-assisted programming`** 来更高效写代码、做自动化测试、调查 bug（因 Unity 在淘汰旧系统，AI 工具对重写旧系统「特别有用」）；否认新 logo 及 `any of the artwork, models, textures, icons or other player-facing assets` 由生成式 AI 制作。
  6. 为何商店页没披露：Valve 的 AI 披露规则只要求披露玩家可见的 AI 生成资产，不要求披露代码（PC Gamer 转述）；Henry 称 `The logo was 100% made by human hands`，并否认一条声称有 Discord 截图证明 AI `style test` 的 X 帖子；他承认团队 `suck at PR`，并在 Steam 为 2.0 更新问题道歉：`I'm sorry. We should have caught more of these issues before we released 2.0.`
- **口径 / 限制 / 未证实**：Paradox 的「强制使用/绩效挂钩」来自 Vertical Slice 与匿名员工，**Paradox 官方只承认「部分措辞语气不当」**，未逐条确认；Bleszinski 是个人观点；Tabletop Simulator 的 AI 声明是公司说法，社区仍不满；「AI 辅助编程是否导致 2.0 破坏 mod」尚无定论（PC Gamer 称 unclear）。
- **讨论角度**：① 公司能不能「强制」员工用 AI？② 如果开发者都在用却不愿承认，问题出在哪？③ 披露边界：代码要披露吗？美术呢？

### 3.7 `danganronpa-2x2-leak` — Danganronpa 2x2 泄露片段：Spike Chunsoft 称将「firm action」

- **标题建议**：《Danganronpa 2x2 片段泄露，Spike Chunsoft：删帖，严重者追究法律责任》
- **日期**：2026-12-26 18:29 UTC（PC Gamer）；Spike Chunsoft X 帖 **2026-12-26**
- **来源**：PC Gamer（作者 Justin Wagner）— <https://www.pcgamer.com/games/visual-novel/spike-chunsoft-says-it-will-take-firm-action-against-leaked-danganrona-2x2-footage-and-pursue-further-legal-action-in-the-most-serious-cases/>
- **核实**：B｜PC Gamer 正文已读（含公司声明引语）
- **已核实事实**：
  1. Spike Chunsoft 在 X 发声明：`numerous videos and images containing footage of Danganronpa 2x2, which appear to have been obtained through unauthorized means` 正在网上传播。
  2. 公司呼吁粉丝不要观看或转发；称若发现侵权将采取 **`firm action`**，包括要求平台下架内容；对 `particularly serious or malicious violations` 将追究进一步法律行动，包括通过适当法律程序申请披露上传者信息。
  3. 声明说：`We will not tolerate actions that compromise the expectations of those eagerly anticipating this title.` 并为由此造成的担忧致歉。
  4. 系列创作者 **Kazutaka Kodaka** 引用转发，并开玩笑说：`Please report any misconduct to Spike Chunsoft. Anyone who engages in or gets involved in such activities will inevitably suffer misfortune due to my cursed technique.`
  5. PC Gamer 介绍该作为《Danganronpa 2: Goodbye Despair》重制版，含 **alternate story mode** 与更大的 **3D 地图**（去年公布）。
- **口径 / 限制 / 未证实**：本简报不描述泄露内容；`firm action` 是公司声明，是否已采取具体法律行动未披露；PC Gamer 对游戏内容的描述为媒体表述。
- **讨论角度**：① 泄露对悬疑游戏伤害有多大？② 公司该「求删」还是直接追责？③ 你如何看待玩家对泄露内容的传播？

### 3.8 `ea-savvy-entertainment` — EA 加入 Savvy Entertainment，Andrew Wilson 兼任 CEO

- **标题建议**：《EA 被纳入 Savvy Entertainment：Andrew Wilson 同时掌舵两家》
- **日期**：2026-12-16 16:05 UTC
- **来源**：GamesIndustry.biz — <https://www.gamesindustry.biz/electronic-arts-to-become-part-of-savvy-entertainment>
- **核实**：B｜GI 正文已读
- **已核实事实**：
  1. PIF 宣布 EA 将加入 **Savvy Entertainment** 的公司组合，与手游公司 **Scopely**、电竞公司 **ESL FaceIt Group** 并列；Savvy Entertainment 是 **Savvy Games Group** 的新名称，后者为 PIF 子公司。
  2. **Andrew Wilson** 留任 EA CEO，同时出任 Savvy Entertainment CEO；**Stuart Canfield** 任 Savvy Entertainment CFO，同时保留 EA CFO。
  3. PIF 新闻稿称各公司将 `continue to operate with their own creative identities and operating autonomy within the applicable governance arrangements`；Wilson 称将 `scale to drive growth for existing businesses and invest in creating new forms of entertainment`。
  4. PIF 牵头的财团以 **550 亿美元**收购 EA，交易于 **8 月**完成；EA **10 月**宣布关闭 BioWare。
- **口径 / 限制 / 未证实**：GI 用词是 `added to Savvy Entertainment's portfolio`，**不等于法律意义上的合并/并入**；引语来自 PIF 新闻稿；收购金额为 GI 表述。
- **讨论角度**：① EA 被纳入 PIF 游戏帝国，对玩家意味着什么？② 工作室「运营自主」能保留多少？③ 体育/射击 IP 会更快商业化吗？

### 3.9 `gamemaker-layoffs` — GameMaker 商业模式调整并裁员

- **标题建议**：《GameMaker 裁员：负责人称行业「serious challenges」，未来以更小核心团队继续》
- **日期**：2026-12-17 11:21 UTC
- **来源**：GamesIndustry.biz — <https://www.gamesindustry.biz/gamemaker-announces-layoffs-to-provide-a-more-sustainable-future-for-its-cross-platform-engine>
- **核实**：B｜GI 正文已读
- **已核实事实**：
  1. GameMaker 宣布商业模式调整，导致**数量未披露**的裁员；受影响员工包括内容与软件工程师 **Ashley Douglas**、QA 技术员 **Cameron Home**、社区与市场协调员 **Rebecca O'Sullivan**（在 LinkedIn 分享）。
  2. GameMaker 负责人 **Russell Kay** 称行业存在 `serious challenges`，重组是为了 `a more sustainable future` 和继续服务开发者社区；`This restructuring has resulted in the loss of several brilliant colleagues`；未来以 `smaller core team` 继续。
  3. 今年早先 GameMaker 转为 **source-available**；**10 月**宣布下一代运行时 **GMRT** 从明年起以商业免费许可提供。
  4. GameMaker 近期采用 **Godot 的 AI 贡献指南**：禁止 AI 生成文本用于人与人沟通、禁止 AI agent 提交 PR、限制 AI 生成代码与面向用户的媒体（图片/音频）。
- **口径 / 限制 / 未证实**：裁员人数未披露；Kay 的发言来自 GI 引述的公开信；「明年」指 2027。
- **讨论角度**：① 引擎公司靠什么活？② 小团队引擎的「可持续」路在哪？③ 对 Godot 的 AI 贡献指南，你支持吗？

### 3.10 `eu-state-aid-games` — 欧盟国家援助新规首次明确覆盖游戏

- **标题建议**：《游戏终于算「欧洲文化」了：欧盟国家援助新规 2027 年生效》
- **日期**：2026-12-16 20:48 UTC
- **来源**：GamesIndustry.biz — <https://www.gamesindustry.biz/eu-state-aid-rules-now-cover-games-letting-member-states-fund-studios-without-commission-sign-off>
- **核实**：B｜GI 正文已读
- **已核实事实**：
  1. 欧盟委员会通过新国家援助规则，**首次明确覆盖游戏**；在新 **GBER**（自 **2027-01-01** 适用）下，成员国可支持游戏的**前期制作、制作与发行**，无需事先通报。
  2. EGDF 称文化类游戏支持计划上限为每计划每年 **2,500 万美元（2,200 万欧元）**，而电影等视听计划可达 **9,400 万美元（8,250 万欧元）**；制作援助上限 **50%**；EGDF 对上限 `deeply disappointed`。
  3. EGDF 董事总经理 **Jari-Pekka Kaleva**：`Today, Europe recognizes that games are part of European culture.` 并称这为成员国投资欧洲创意、人才与数字文化主权提供明确法律基础。
  4. EGDF 代表 **28** 个国家级行业协会、**25** 个欧洲国家 **2,500+** 工作室、**4.5 万+** 从业者。
- **口径 / 限制 / 未证实**：规则来自欧委会新闻稿经 EGDF 转述，欧委会原文未抓；金额为 EGDF 表述；引语为 Kaleva 原话。
- **讨论角度**：① 游戏终于和电影同列「文化」？② 2,200 万欧上限够不够？③ 其他地区能借鉴吗？

---

## 四、二次元 / 动画 / 影视（建议频道 slug：`acg`）

### 4.1 `boonie-bears-we-2027` — 《熊出没·我们》定档 2027 年 2 月 6 日（大年初一）

- **标题建议**：《熊出没第 13 部新春电影定档大年初一：熊大变顶流歌手，光头强成老板》
- **日期**：2026-12-29 16:04 北京时间（08:04 UTC）
- **来源**：IT之家（作者 问舟）— <https://www.ithome.com/1/049/178.htm>
- **核实**：A｜IT之家正文已读；剧情来自定档预告
- **已核实事实**：
  1. 贺岁电影 **《熊出没·我们》** 发布定档预告及海报，定档 **2027 年 2 月 6 日（大年初一）**全国上映。
  2. 这是《熊出没》系列**第 13 部**新春电影；导演 **瞿才佳、马康杰**；编剧 **蒋琳、刘圳杰、徐芸、李雅娴**；配音 **张秉君、张伟、谭笑**。
  3. 预告剧情：**熊二**醒来被告知**熊大**已离开十年，但自己的记忆与现实矛盾；熊大离开狗熊岭十年，成了**顶流歌手**、登上摇滚演唱会舞台，还解锁其他新身份；**光头强**成了**大老板**；**毛毛**性格更张狂；新角色 **吉拉**以**赫爻族族长**身份登场并帮助熊二寻找熊大。
  4. 预告展示了摇滚演唱会场馆、秋日森林、**强哥大酒楼**等新场景；定档海报上熊大、熊二、光头强、吉吉和毛毛挤在一起，配文 **「一直在一起，一直是我们」**。
- **口径 / 限制 / 未证实**：剧情来自定档预告，不是成片；「顶流歌手/大老板」等为预告信息；票房/口碑未知。
- **讨论角度**：① 熊大变顶流歌手、光头强当老板，这个设定你买账吗？② 系列第 13 部，你还会去电影院吗？③ 预告里最戳你的细节是？

### 4.2 `house-of-the-dragon-piracy-2026` — 《龙之家族》第三季登顶 2026 年 BitTorrent 盗版下载榜

- **标题建议**：《2026 盗版美剧榜：龙之家族 S3 第一，力压辐射 S2 与七王国的骑士》
- **日期**：2026-12-29 17:08 北京时间（09:08 UTC）
- **来源**：IT之家（作者 问舟，引 TorrentFreak 年度报告）— <https://www.ithome.com/1/049/234.htm>
- **核实**：A｜IT之家正文已读；TorrentFreak 原报告未抓
- **已核实事实**：
  1. TorrentFreak 年度报告：HBO **《龙之家族》第三季**是 2026 年 BitTorrent 盗版下载量最高的电视剧；第二是亚马逊 Prime Video **《辐射》第二季**，第三是 HBO **《七王国的骑士》**。
  2. 这是《龙之家族》继 **2022、2024** 年后**第三次**登顶；该剧 2026 年推出第三季。
  3. 今年统计方法调整：不再单纯比较单集下载量，而是统计新一季首播后 **60 天内**的总下载量（兼顾周更与整季上线）。
  4. 第 4–10 名：黑帮领地、指环王：力量之戒、幻视任务、嗜血法医：杀魔复生、黑袍纠察队、塔尔萨之王、末日地堡；**Netflix 无剧进入前十**；Paramount+ 与 Prime Video 各 3 部，Apple TV 仅《末日地堡》，迪士尼仅《幻视任务》。
  5. IT之家注：榜单基于 **BitTorrent 流量采样估算**，BT 只是盗版渠道的一部分，还有盗版网站流媒体未计入。
- **口径 / 限制 / 未证实**：为估算榜单，不是精确观看量；方法变更使跨年比较需谨慎；TorrentFreak 原文未抓。
- **讨论角度**：① 盗版榜能代表热度吗？② 为什么 HBO 总是被「重点盗版」？③ 周更 vs 整季上线，哪种更容易被盗？

### 4.3 `harry-potter-hbo-premiere` — HBO 新版《哈利·波特》首播三天 4680 万；David Ellison 称赞

- **标题建议**：《HBO 新版哈利·波特首播三天 4680 万：创纪录之后，争议也来了》
- **日期**：Variety 收视稿 **2026-12-28 20:03 UTC**；Ellison 回应 **2026-12-29 01:33 UTC**
- **来源**：Variety — <https://variety.com/2026/tv/news/harry-potter-hbo-premiere-ratings-1236985154/> ；<https://variety.com/2026/tv/news/david-ellison-harry-potter-record-breaking-hbo-premiere-1236985405/>
- **核实**：C｜Variety 仅抓到标题 + JSON-LD 导语；补充数据来自既有资料 `docs/demo-data-sources.md`
- **已核实事实**：
  1. HBO 新版 **《哈利·波特》**（Harry Potter and the Philosopher's Stone）**圣诞日**首播；Variety 称前三天**跨平台全球观众 4,680 万**，创 HBO 与 HBO Max 纪录。
  2. Variety 导语称 HBO 还宣称 `unprecedented subscriber acquisition`（导语在此截断）。
  3. **David Ellison**（Skydance 董事长兼 CEO）发文：`Congratulations to the @hbo and @hbomax teams on Harry Potter and the Philosopher's Stone becoming the biggest series premiere in their history! What a testament to @jk_rowling extraordinary imagination...`；Variety 标题称其为 `Testament to the Enduring Magic of J.K. Rowling's World`。
  4. **既有资料**（`docs/demo-data-sources.md`，本次未重新抓取）：数据由 Nielsen 对 HBO 有线频道的测量与 Skydance 对 HBO Max 播放量的统计合并；比《龙之家族》首播 **2,880 万**高 **38.5%**；原版电影在 HBO Max 观看量环比 **+110%**。
- **口径 / 限制 / 未证实**：Variety 正文未完整抓取（仅导语）；「4,680 万」为**跨平台、前三天**口径；`biggest series premiere in their history` 为 Ellison 表述；不要扩写未抓到的引语；2,880 万/38.5%/110% 三个数字来自既有资料，引用时注明出处。
- **讨论角度**：① 经典 IP 重拍，是还原还是炒冷饭？② 跨平台合并统计的口径合理吗？③ 你会因为剧集回去重看电影吗？

### 4.4 `cctv-spring-festival-2027-venues` — 2027 年总台羊年春晚分会场官宣

- **标题建议**：《2027 羊年春晚分会场：太原、南昌、广州、敦煌，你pick哪个？》
- **日期**：2026-12-29 16:04 北京时间（08:04 UTC）
- **来源**：IT之家（作者 汪淼）— <https://www.ithome.com/1/049/179.htm>
- **核实**：A｜IT之家正文已读
- **已核实事实**：
  1. 中央广播电视总台《2027 年春节联欢晚会》分会场发布活动 12 月 29 日举行，分会场：**山西太原、江西南昌、广东广州、甘肃敦煌**。
  2. 2027 年总台**羊年春晚**主题：**「绵绵吉祥 喜气洋洋」**。
  3. 主标识 **「绵绵吉祥纹」**，取羊角扶摇之姿，三只羊角纹样环环相接，呼应 **「三阳开泰」**。
- **口径 / 限制 / 未证实**：分会场/主题/标识为官方发布；节目单、主持人、艺人阵容未公布。
- **讨论角度**：① 四个分会场你去过哪个？② 羊年主题/标识你打几分？③ 你最期待哪个分会场的节目？

### 4.5 `xo-kitty-cancelled` — 《XO, Kitty》三季后被 Netflix 取消，Anna Cathcart 发文

- **标题建议**：《XO, Kitty 三季收官：Anna Cathcart 说「心里永远刻着一个 XO」》
- **日期**：2026-12-29 05:48 UTC
- **来源**：Variety — <https://variety.com/2026/tv/news/xo-kitty-anna-cathcart-reacts-netflix-series-cancellation-1236985429/>
- **核实**：C｜仅标题与导语
- **已核实事实**：
  1. Netflix 剧集 **《XO, Kitty》** 在**三季**后被取消。
  2. 主演 **Anna Cathcart** 周日在社交媒体发文致敬该剧；她饰演 titular **Kitty Song Covey**。
  3. 该剧是 **Jenny Han** 畅销书/电影系列的衍生剧（Variety 导语）。
  4. Variety 标题引语：**`A Corner of My Heart Will Always Have an XO Engraved on It`**。
- **口径 / 限制 / 未证实**：仅导语；取消日期、主创回应、是否寻求续订等未抓到，不要补写。
- **讨论角度**：① 三季就结束，你觉得可惜吗？② 衍生剧如何摆脱「原作影子」？③ 你最喜欢哪一季？

### 4.6 `filoni-star-wars-recycling` — Dave Filoni 反驳「回收星战角色」说法

- **标题建议**：《「我从没把 Ahsoka 当成义军崛起第五季」：Filoni 回应星战「回收角色」质疑》
- **日期**：2026-12-29 04:16 UTC
- **来源**：Variety — <https://variety.com/2026/tv/news/star-wars-boss-dave-filoni-characters-ahsoka-rebels-1236985418/>
- **核实**：C｜仅标题与导语
- **已核实事实**：
  1. Lucasfilm 总裁兼首席创意官 **Dave Filoni** 反驳「他在星战各项目中反复回收同一批角色」的说法。
  2. 他于 **1 月**从首席创意官升任现职；深度参与 **《Ahsoka》《The Mandalorian》《The Book of Boba Fett》**。
  3. Variety 标题引语：他 `never thought` of `Ahsoka` as `Rebels` Season 5：`It's just so separate`。
- **口径 / 限制 / 未证实**：仅导语与标题；完整论证与更多引语未抓到。
- **讨论角度**：① 星战是在「回收」还是在「延续」？② 《Ahsoka》到底像不像《义军崛起》第五季？③ 你希望星战下一个新故事讲什么？

### 4.7 `acg-kaguya-vrchat` — 跨频道：Cosmic Princess Kaguya! × VRChat（详见 2.3）

- **日期**：演出 2026-12-26 12:00 UTC（21:00 JST）；公告 2026-12-23
- **来源**：VRChat 官方 Steam 公告（同 2.3）
- **已核实事实**：**Kaguya、Iroha、Yachiyo** 在 Tsukuyomi 世界 live stage 演出；rival group **Black onyX** 特别嘉宾；全平台可看、无需 VR；需使用获授权 avatar。
- **口径 / 限制**：同 2.3；电影本身的制作/上映信息本次未抓取。
- **讨论角度**：① 动画电影用 VRChat 做「售后演出」，是新的宣发方式吗？② 你会为了演出去看电影吗？③ 虚拟角色演出的边界在哪？

### 4.8 `acg-miku-yozora` — 跨频道：初音未来 YOZORA PROGRAM（详见 2.4）

- **日期**：演出 12 月 5/12/19 日 00:00、05:00、13:00 UTC；公告 2026-12-04
- **来源**：VRChat 官方 Steam 公告（同 2.4）
- **已核实事实**：4 首曲目；免费、无需门票/VR；PC/Quest/手机；商店至 12 月 20 日。
- **口径 / 限制**：同 2.4。
- **讨论角度**：① 初音未来为什么能长红？② 免费演出 + 周边，是虚拟演出的标准模式吗？③ 你最想在 VRChat 看到谁的演出？

### 4.9 `acg-danganronpa-2x2-leak` — 跨频道：Danganronpa 2x2 泄露（详见 3.7）

- **日期**：2026-12-26
- **来源**：PC Gamer（同 3.7）
- **已核实事实**：同 3.7（公司声明、`firm action`、Kodaka 回应）。
- **口径 / 限制**：同 3.7；不描述泄露内容。
- **讨论角度**：① 悬疑游戏如何防剧透？② 玩家社区该如何对待泄露？③ 重制版加新剧情，是诚意还是风险？

---

## 五、摄影 / 器材（建议频道 slug：`photo`）

### 5.1 `leica-q2-monochrom` — 派友 23,800 元入手二手 Leica Q2 Monochrom

- **标题建议**：《2 万预算买二手徕卡 Q2 Monochrom：一位派友的胡同扫街体验》
- **日期**：2026-12-29 09:03 UTC（RSS 17:03 +0800）
- **来源**：少数派「社区速递 172｜徕卡 Q2 Monochrom、国行 Apple 智能与派友 AI 账单」（Matrix 机器人 整理；作者 **@别惹小炸毛**）— <https://sspai.com/post/121846>
- **核实**：A｜原文已读；个人体验，非评测
- **已核实事实**：
  1. 作者 **@别惹小炸毛** 在北京胡同扫街，预算约 **2 万元**（全画幅机身 + 镜头），在二手市场以 **23,800 元**入手一台约**九成新**的 **Leica Q2 Monochrom**（卖家在天津，作者坐高铁当面交易）。
  2. 文中称 **Leica Q2** 于 **2019 年 3 月**发布，**4,730 万像素**全画幅传感器 + 固定式 **Summilux 28mm f/1.7 ASPH** 镜头；Q2 Monochrom 在沿用这套架构基础上去除传感器表面的彩色滤镜，换来更纯粹的解析力、最高 **13 档动态范围**、最高 **100,000** 可用高感。
  3. 外观：取消标志性红标，机身刻字更克制；作者称通体磨砂黑，扫街低调。
  4. 缺点：镜头相对机身偏沉、重心容易前倾；这代镜头盖设计松垮易脱落，导致方形遮光罩和镜头盖磕痕较多；对焦偶尔不满意；夜晚高光容易过曝「死白」。
  5. 作者说所有样张**未经后期**（平台图片上限 5MB，有压缩）；并反思用几万元相机拍拾荒者/环卫工人/流浪汉的「消费苦难」问题，这次克制没有拍。
- **口径 / 限制 / 未证实**：**23,800 元是个案二手成交价，不是市场行情**；「13 档 / 100,000 ISO」为作者文中表述（未标厂商规格来源）；「九成新」为作者判断；个人体验，不代表评测结论。
- **讨论角度**：① 2 万预算，你会买二手 Q2 Monochrom 还是新机？② 黑白相机是「减法」还是「噱头」？③ 街拍伦理：遇到值得记录但处境弱势的人，你按不按快门？

### 5.2 `lightlog-film-app` — 胶片摄影记录 App LightLog：把参数、参考图与 EXIF 放回照片

- **标题建议**：《拍完胶片掏出手机再拍一张：LightLog 如何把拍摄记录写回底片扫描件》
- **日期**：页面 `datePublished` **2026-12-20 01:29 UTC**（北京时间 12-20 09:29）；少数派 RSS 于 **2026-12-29 10:39 北京时间**再次列出，疑为 App+1 栏目推荐
- **来源**：少数派（作者 **JasonGO**，开发者自述）— <https://sspai.com/post/120982>
- **核实**：A｜原文已读；含利益相关声明（作者即开发者）
- **已核实事实**：
  1. LightLog 是作者 **JasonGO** 用 Swift 开发的 iOS 独立 App：2024 年入坑胶片摄影，2025 年中用闲置 M2 Mac mini 从零学 Swift，先自己写 + ChatGPT，后把代码实现交给 **Codex**；**2026 年 10 月**先上架 1.0；写文时 App 内已记录 **9 卷胶卷、233 张照片**。
  2. 功能：胶卷与器材库存管理（胶卷唯一五位编码、相机/镜头序列号、卡口匹配）；拍摄记录（默认只需选光圈与快门，可长按快门呼出**环形菜单**记录曝光补偿，可留**参考图**）；拍摄笔记支持录音并在本地转写为文字（iPhone 端侧语音识别），录音和文字都保留。
  3. 冲扫后：导入底片扫描件，用参考图**批量匹配**（按选择顺序、文件名升/降序），一键为整卷批量写入 **EXIF** 并导出到系统相册；Plus 用户可按日期、胶卷、器材、帧号自定义命名规则并批量重命名。
  4. 离线：核心工作流（拍摄记录、匹配、EXIF 写入）不依赖服务端；需要相机、位置、照片、麦克风与语音识别权限。
  5. 价格与平台：App Store；支持简体中文、繁体中文、英语、日语；免费版在当前设备累计记录 **3 卷**胶卷（库存胶卷不占额度），可体验批量匹配与批量 EXIF 导出；**LightLog Plus 国区：每月 8 元 / 每年 68 元 / 终身买断 298 元**。
- **口径 / 限制 / 未证实**：作者即开发者（利益相关）；「3 卷免费」是当前设备累计；价格为国区、文章发布时；「Codex 写代码」为作者自述；App 上线时间为 2026 年 10 月（1.0）；**RSS 的 12-29 日期与页面首发日期 12-20 不一致**，若写「12 月 29 日」需注明是少数派再推荐/App+1 收录。
- **讨论角度**：① 胶片党会为「写 EXIF」付费吗？② 免费 3 卷 + 68 元/年，这个定价合理吗？③ 你会用 AI 写自己的小工具吗？

### 5.3 `lexar-muse-ssd` — 雷克沙 Muse 缪斯移动固态硬盘：全球最薄、磁吸接口、ProRes 4K120 直录

- **标题建议**：《雷克沙 Muse 缪斯发布：3.8mm 厚、磁吸接口，512GB 1498 元起》
- **日期**：2026-12-29 16:02 北京时间（08:02 UTC）
- **来源**：IT之家（作者 马卡）— <https://www.ithome.com/1/049/175.htm>
- **核实**：A｜IT之家正文已读（厂商发布信息）
- **已核实事实**：
  1. 雷克沙（Lexar）推出 **Muse 缪斯**超薄移动固态硬盘：卡片式机身、全金属、圆角；边缘厚约 **1mm**、最厚处约 **3.8mm**，**号称全球最薄**；**512GB 1498 元、1TB 2668 元**；目前在全国 **300 余家** Apple 授权专营店独家发售。
  2. 连接：定制 **Pogo-Pin 磁吸数据接口** + 超短磁吸柔性数据线，靠近自动吸附对位；标配磁吸卡套可固定在兼容 iPhone 背面；磁吸 Pin 接口负责数据传输，磁吸卡套负责固定，两者独立。
  3. 性能：最高读取 **1050MB/s**、最高写入 **1000MB/s**；支持兼容 iPhone 将 **Apple ProRes 4K 120 帧**视频直接录到硬盘；也可连接 USB-C 的 iPad、MacBook、Mac mini 等。
  4. 工艺：定制超薄 PCB、高密度堆叠、一体成型；此前在 **IFA 2026** 完成全球首秀，获八项国际媒体大奖，并获 **2027 CES 创新奖**（移动设备、配件及应用类别）。
- **口径 / 限制 / 未证实**：厂商发布信息经 IT之家转述；「全球最薄」为厂商宣称；「300 余家」为发稿时数据；ProRes 4K120 直录需兼容 iPhone；**文中正文未给重量**（相关文章标题另提 26.5g，未在正文核实）。
- **讨论角度**：① 1498 元买 512GB 磁吸 SSD，值吗？② 磁吸接口会成为 iPhone 外设新标准吗？③ 你会为了 ProRes 4K120 直录买它吗？

### 5.4 `iphone-18e-camera-button-rumor` — 爆料：iPhone 18e 模具升级，或增设相机控制按钮（未官宣）

- **标题建议**：《iPhone 18e 爆料：模具升级、或加相机控制键，高刷仍存疑》
- **日期**：2026-12-29 15:58 北京时间（07:58 UTC）
- **来源**：IT之家（作者 归泷，引博主 **@数码闲聊站**）— <https://www.ithome.com/1/049/170.htm>
- **核实**：C｜**博主爆料，苹果未官宣**
- **已核实事实**：
  1. 博主 **@数码闲聊站** 12 月 29 日发文称 **iPhone 18e 模具升级**，`疑似加了拍照键`，有望增设相机控制按钮；是否配高刷屏仍存疑。
  2. 同一爆料称 **iPhone Air 2** 为 48MP 双摄（增加一颗超广角）、换 2nm 芯片、加大电池；iPhone 18/18e「基本也就这样了」。
  3. IT之家参考：**2026 年 3 月**苹果推出 **iPhone 17e**（A19、256GB 起步、国行 4499 元起，目前国补价 4299 元起）；本月初 **@SonnyDickson** 分享 iPhone 18e 机模照片，显示顶部可能用灵动岛取代刘海。
- **口径 / 限制 / 未证实**：全部为博主爆料/传闻，**苹果未官宣**；「或增设」不是确定；价格/配置以发布为准。
- **讨论角度**：① e 系列加相机控制键，你最想要哪个升级？② 高刷和相机键二选一，你选哪个？③ 爆料季你信几成？

### 5.5 `pc-hardware-highlights-2026` — PC Gamer 2026 硬件亮点与「positives」盘点（轻松话题）

- **标题建议**：《果蝇大脑玩 Doom、350 美元的 OLED：PC Gamer 的 2026 硬件亮点》
- **日期**：2026-12-26 18:00 UTC（highlights）；2026-12-27 14:00 UTC（positives）
- **来源**：PC Gamer（作者 Dave James；James Bentley）— <https://www.pcgamer.com/hardware/insect-brains-playing-doom-binocular-overlap-and-dancing-amazon-speakers-were-just-some-of-our-hardware-highlights-of-2026/> ；<https://www.pcgamer.com/hardware/there-were-some-positives-about-pc-hardware-in-2026/>
- **核实**：B｜正文部分已读（highlights 读到果蝇与 Waymo 段落；「binocular overlap」「dancing Amazon speakers」仅见标题，段落未读）
- **已核实事实**：
  1. 「hardware highlights of 2026」：**Google** 把成年雄性**果蝇**的大脑和中枢神经系统映射为 3D 神经形状，重建超过 **166,000 个神经元**；三天内就被用来玩 **《Doom》《Mario 64》《Beat Saber》**（PC Gamer 描述）。
  2. 同文作者 Dave James 还写了他在旧金山体验 **Waymo** 无人出租车的趣事（车辆在 45° 坡上犹豫不决、叫客服等）。
  3. 「positives about PC hardware in 2026」：**Logitech G Pro X2 Superstrike** 的 HITS 感应触发；**Epomaker HE 75 V2 TMR** 键盘；**Valve 的 Steam Frame 与 Steam Controller** 获好评（Steam Machine 被称 `letdown`）；**Intel G3 Extreme** 进入 MSI Claw 8 与 Acer Predator Atlas 8；**Alienware AW2726DM** OLED 显示器 **$350 MSRP**，黑五期间多款 OLED 低于 **$300**；**320Hz** Alienware **$250**、**400Hz** KTC **$350**。
  4. 两篇都提到 **2026 年内存危机 / AI 抢资源**导致硬件涨价。
- **口径 / 限制 / 未证实**：年度盘点/作者观点；「166,000 神经元」为 PC Gamer 表述；**「binocular overlap」「dancing Amazon speakers」只核到标题**，正文段落未读，若要用请先补读原文。
- **讨论角度**：① 2026 年你最满意的硬件是什么？② 内存危机下你还会升级吗？③ 果蝇玩 Doom，是酷还是离谱？

---

## 六、跑步 / 健身 / 户外（建议频道 slug：`fitness`）

### 6.1 `chen-lin-100km-dq` — 中国越野跑者 Chen Lin 深圳 100km 夺冠后被取消成绩：缺充电线

- **标题建议**：《跑了 11 小时 19 分夺冠，却因一根充电线被取消成绩：Chen Lin 的申诉与赛事规则的模糊地带》
- **日期**：2026-12-29 06:36 UTC（BBC 页面 `firstPublished`）
- **来源**：BBC News（作者 Kelly Ng）— <https://www.bbc.com/news/articles/ckvgg58j8rxqo>
- **核实**：A｜BBC 正文已读
- **已核实事实**：
  1. 中国职业越野跑者 **Chen Lin**（35 岁）在**上周末**于**深圳**举行的 **Torx Chn100** 100km 比赛中第一个完赛，成绩 **11 小时 19 分 06 秒**；随后被告知因缺少**充电线（charging cable）**被取消资格（disqualified）——该线在强制装备清单中。
  2. Chen 提出异议，称自己已通过此前三次装备检查（起点一次、赛中两次）且均无问题；赛事组织方 **Letour Sports** 回应称，没有充电线，她的**充电宝就不再「functional」**（不符合规则要求的可用状态）。
  3. BBC 指出：**英文版**强制装备清单写的是「a fully-charged power bank and charging cable」，而**中文版**只写了「functional power bank」；组织方称虽然措辞不同，本意是跑者须携带能提供应急供电的充电宝，而 Chen 的设备不支持无线充电，因此无法做到。
  4. 另有**两名跑者**因类似原因被取消资格。
  5. Chen 在周日（12 月 27 日）发在微信的视频中落泪质问：此前每个检查点都可以因缺充电线终止她的比赛，而不是等她「在严寒中冲过终点、几乎耗尽体力」才告知；「官员和组织者是否也应承担部分责任？」；微信上有大量支持与反对声音（有人认为处罚过重、规则不清，也有人认为没线的充电宝「毫无用处」）。
  6. BBC 称赛事组织方保留官方申诉渠道至**当天结束**；Chen 出生于山西，2023 年与 **Adidas** 签约成为职业越野跑者；今年 8 月在 **2026 UTMB** 女子 100 英里组获**第 14 名**。
- **口径 / 限制 / 未证实**：BBC 未写比赛具体日期（只说「上周末」）、未写最终申诉结果；「夺冠」是 BBC 表述（成绩第一，但后被取消）；赛事规则中英文版本差异是 BBC 的发现，组织方有自身解释；**不要写「她作弊」或「她没错」**，双方说法并列呈现。
- **讨论角度**：① 强制装备该「按清单字面」还是「按安全目的」执行？② 检查点已放行、终点才追罚，程序上合理吗？③ 中英文规则不一致，责任该谁承担？

### 6.2 `new-year-climb-2027` — 2027 年全国新年登高健身大会 1 月 1 日启幕

- **标题建议**：《元旦去哪儿？2027 全国新年登高：居庸关长城首次成全国主会场，江郎山连续第 12 年》
- **日期**：2026-12-29 16:10 北京时间（约 08:10 UTC）
- **来源**：中国新闻网 — <https://www.chinanews.com.cn/ty/2026/12-29/10756642.shtml>
- **核实**：A｜中新网正文已读
- **已核实事实**：
  1. **2027 年全国新年登高健身大会**将于 **2027 年 1 月 1 日**启幕；今年全国主会场设在**北京昌平居庸关长城**、**浙江江山江郎山**；各省级主会场和各地分会场同期联动。
  2. 大会由**国家体育总局、中央广播电视总台**共同主办；自 **1996 年**在北京八达岭长城启航以来已连续举办 **31 届**，每年参与群众超 **百万人**。
  3. **北京昌平居庸关长城**将**首次**成为全国主会场，也是自 **2017 年**以来北京再次成为全国主会场；**居庸关长城垂直挑战赛**同期举办，设**精英组、挑战组、体验组**三个组别；**乒乓球奥运冠军丁宁**将宣读《全民健身倡议书》。
  4. 居庸关主会场设新年祈福墙、「长城勇士通关文牒」打卡集章、明代文化互动体验、新年市集等；倡导绿色出行，参与者可获「环保勇士」纪念奖励。
  5. **浙江江山江郎山**自 **2016 年**起**连续第十二次**作为全国主会场；以「登高领头羊·十二福启新」为主线，策划「全国新年登高」「生肖十二福」两条线路，并引入本土「浙BA」球队元素。
  6. 活动主题：**「登高逐梦 扬帆起航」**。
- **口径 / 限制 / 未证实**：活动安排为组委会发布；「每年参与群众超百万人」为大会口径；具体报名方式/各地分会场名单未在文中给出。
- **讨论角度**：① 元旦登高，你打算去哪儿？② 居庸关首次主会场，会挤爆吗？③ 新年登高是仪式感还是真健身？

### 6.3 `china-148-world-titles-2026` — 2026 年中国运动员在 32 个项目上获得 148 个世界冠军

- **标题建议**：《148 个世界冠军、28 项世界纪录：2026 中国体育成绩单》
- **日期**：2026-12-29 16:57 北京时间（约 08:57 UTC）
- **来源**：中国新闻网（中新社北京 12 月 29 日电）— <https://www.chinanews.com.cn/ty/2026/12-29/10756710.shtml>
- **核实**：A｜中新网正文已读
- **已核实事实**：
  1. 国家体育总局竞技体育司 **12 月 29 日**发布《2026 年我国运动员取得成绩报告》：2026 年中国运动员共在 **32 个项目**上获得 **148 个世界冠军**。
  2. 其中**奥运项目 46 个、非奥运项目 102 个**；报告列出分项目数量（例：射击 17、举重 17、武术套路 17、跳水 9、跳伞 7、武术散打 7、乒乓球 5、羽毛球 2、体操 3、健美 10 等）。
  3. **15 人 9 队 43 次创 28 项世界纪录**（射击、场地自行车、举重、短池游泳、跳伞、航海模型、攀岩项目）；其中奥运项目 7 人 3 队 17 次创 11 项、非奥运项目 12 人 6 队 26 次创 17 项。
  4. 新中国成立以来，中国运动员获世界冠军 **4,401 个**、创世界纪录 **1,485 次**；改革开放以来分别为 **4,377 个**、**1,311 次**。
- **口径 / 限制 / 未证实**：为官方报告数据经中新网转述；「世界冠军」认定标准、统计截止日期未在文中说明；报告原文未抓。
- **讨论角度**：① 148 个世界冠军里，你印象最深的是哪一场？② 非奥项目占 102 个，冷门项目该被更多看见吗？③ 这份成绩单能代表 2027 吗？

### 6.4 `pickleball-finals-guangzhou` — 全国全民健身大赛职工匹克球总决赛广州举行

- **标题建议**：《28 支队、341 名选手：职工匹克球总决赛在广州开打》
- **日期**：2026-12-29 16:47 北京时间（约 08:47 UTC）
- **来源**：中国新闻网（记者 张璐）— <https://www.chinanews.com.cn/ty/2026/12-29/10756556.shtml>
- **核实**：A｜中新网正文已读
- **已核实事实**：
  1. **第二届全国全民健身大赛职工匹克球赛总决赛**暨 **2026 年中国职工匹克球系列赛「五彩嘉年华」总决赛**在**广州铁路职业技术学院体育馆**举行；从全国 **15 个分站赛**选拔而来，**28 支队伍、341 名选手**参加，均为机关、企事业单位职工。
  2. 赛事设 **CPCT600 混合团体赛、常青组混合团体赛**两大团体组别，以及 **11 个单项组别**；特别设置**青苗匹克球展演**，培养青少年后备力量。
  3. 赛事同步纳入 **CPC 中国匹克球巡回赛**体系，实现「一站参赛，两套积分」。
  4. 组委会称将持续做好青苗公益项目，推进匹克球进校园。
- **口径 / 限制 / 未证实**：为组委会向中新网介绍；具体成绩/名次未在文中列出；「近日」举行，无精确日期。
- **讨论角度**：① 匹克球为什么突然火了？② 职工赛 + 青苗展演，这个项目能进校园吗？③ 你所在城市有匹克球场吗？

### 6.5 `nhs-heart-attack-warning` — NHS 警告年末心梗高峰：12 月 30–31 日入院比平时高近五分之一

- **标题建议**：《NHS 提醒年末心梗高发：12 月 30、31 日比平时多近两成，别把胸痛当消化不良》
- **日期**：2026-12-29 03:21 UTC
- **来源**：BBC News（作者 Nick Triggle，Health correspondent）— <https://www.bbc.com/news/articles/c6kgg9vv94jgo>
- **核实**：A｜BBC 正文已读（英国 NHS 口径）
- **已核实事实**：
  1. NHS 警告：过去两年，**12 月 30、31 日**因心脏病发作（heart attacks）和心脏骤停（cardiac arrests）入院的患者比平时高**近五分之一**，英格兰平均每天 **275 人**。
  2. 医生解释：寒冷天气血管收缩；流感等呼吸道病毒在冬季更活跃；NHS England 还称节日期间的压力、作息和饮食变化也可能增加风险。
  3. 心梗早期迹象包括：**胸部不适、呼吸急促、恶心感、皮肤苍白/发蓝/发灰**（深色皮肤者可在手掌上更易观察）。
  4. NHS England 副医疗总监 **Prof Ramani Moonesinghe**：能快速识别症状至关重要；「立刻拨打 **999** 能大幅提高生存机会，拖延求助会让心肌受损更多」。
  5. 案例：**Mark Evans**（60 岁，赫特福德郡）2024 年圣诞节后帮女儿搬家时以为只是消化不良，症状出现一天后才叫救护车，结果在医院跨年；他说「回想起来，我不该等」。
  6. 英国心脏基金会医疗官 **Prof Bryan Williams** 称此时节对已有心脏问题的人风险更高，注意保暖等简单措施有帮助；「如果怀疑心梗，立刻打 999，每一分钟都重要」。
- **口径 / 限制 / 未证实**：这是**英国 NHS 语境**（急救电话 999），面向中国读者应注明；BBC 未给出具体研究出处；**不要把它写成医疗建议或中国急救指引**，可提示「如有不适请及时就医」。
- **讨论角度**：① 节日期间为什么心脑血管风险更高？② 你或家人会把胸痛当成「胃不舒服」吗？③ 冬季运动/熬夜/饮食，哪些习惯该改？

---

## 七、开源 / 开发 / AI 工作（建议频道 slug：`opensource`）

### 7.1 `droidmony-harmonyos-android` — 开发者开源 Droidmony：在 Android 上以应用形式运行 HarmonyOS 7

- **标题建议**：《安卓手机跑 HarmonyOS 7：Droidmony 开源，无需刷机/Root/虚拟机》
- **日期**：2026-12-29 17:16 北京时间（09:16 UTC）
- **来源**：IT之家（作者 归泷）— <https://www.ithome.com/1/049/253.htm>
- **核实**：A｜IT之家正文已读（开发者自述）
- **已核实事实**：
  1. 开发者 **@OpenHarmony810** 近日发布开源项目 **Droidmony**，支持在 **Android 上直接以应用形式运行 HarmonyOS 7**。
  2. 开发者称 Droidmony「几乎以原生速度运行」：**无需刷机、Root 或借助虚拟机**，并支持 **120Hz 高刷**和 **GPU 加速**，甚至可手动安装 **HAP** 应用。
  3. 目前 **仅适用于搭载骁龙平台的设备**，可「变身」**Pura 70 Pro+** 和 **MateBook Pro** 运行 HarmonyOS 7 系统。
- **口径 / 限制 / 未证实**：为开发者自述经 IT之家转述，**未独立验证**；仅骁龙设备；稳定性、兼容性、HarmonyOS 7 授权与法律风险未提及；IT之家页面附有项目链接但抓取文本未含具体地址，引用前需回查原文。
- **讨论角度**：① 在安卓上跑鸿蒙，是技术炫技还是有真实需求？② 兼容层/容器方案的边界在哪？③ 你会拿备用机试吗？

### 7.2 `pocketnt-0-2-9` — PocketNT 0.2.9：免 root 在 Android 上运行未修改的 Windows 程序

- **标题建议**：《手机跑 Win11 程序：PocketNT 0.2.9 更新，免 root、无需虚拟机，已 1.9K Star》
- **日期**：2026-12-29 15:46 北京时间（07:46 UTC）
- **来源**：IT之家（作者 故渊）— <https://www.ithome.com/1/049/164.htm>
- **核实**：A｜IT之家正文已读
- **已核实事实**：
  1. 开源项目 **PocketNT** 于 **12 月 29 日**密集更新，最新版本 **0.2.9**；项目让 Android 手机在**没有虚拟机**的情况下、**免 root** 直接运行 Windows 程序。
  2. PocketNT 是**用户模式的 NT 内核**：把未经修改的 Windows 程序和微软自家 DLL 加载到普通 Android 进程中；**ARM64** 代码直接在手机 CPU 上运行、系统调用由 PocketNT 响应；**x64 与 32 位 x86** 程序借助 **Windows 11 for Arm 自带的 Prism 转换器**运行。
  3. GitHub 页面：LICENSE 文件提交于 **12 月 25 日**，截至报道已获 **1.9K Star**；已支持运行 **Edge、Firefox、VS Code、LibreOffice、VLC** 等；图形通过 **Vulkan** 在手机 GPU 上运行 **Direct3D 11**。
  4. **0.2.9** 集中修复 0.2.5 以来问题：「开始」菜单列表支持松手后继续滑动、新增「最近添加」分组、长按程序可固定到桌面；桌面本身减少约 **30 MB** 占用；显示可选横屏/竖屏/跟随手机，最大化窗口填满屏幕、缩放不再闪烁；游戏可自定义屏幕按键，游戏能获知 **512 MB 至 1 GB** 显存；测试中 **ONLYOFFICE 与 ShareX** 已能运行。
  5. **0.2.8** 优化弱网下 Windows 下载体验（显示下载速度、提示无网络/服务器无响应/连接较弱），修复重装 Windows 后应用数秒退出的问题；「开始」图标不再自动加入 Android 应用列表。
- **口径 / 限制 / 未证实**：为项目/IT之家口径，兼容性与稳定性未独立验证；**不是完整 Windows 系统**，而是用户模式 NT 内核；「1.9K Star」为发稿时数据；IT之家页面附 GitHub 链接，抓取文本未含具体地址。
- **讨论角度**：① 这算「手机变 PC」的可行路线吗？② 用户模式 NT 内核的兼容性上限在哪？③ 你最想在手机上跑哪个 Windows 程序？

### 7.3 `deepin-27-agent-os` — deepin 27 前瞻：Agent OS，向第三方智能体开放系统上下文与安全能力

- **标题建议**：《deepin 27 要做 Agent OS：给 ChatGPT、Claude、WorkBuddy 发「系统权限」，但可追踪可撤销》
- **日期**：2026-12-29 16:20 北京时间（08:20 UTC）；IT之家称 deepin **12 月 28 日**发布前瞻
- **来源**：IT之家（作者 问舟）— <https://www.ithome.com/1/049/223.htm>
- **核实**：A｜IT之家正文已读（**前瞻/计划，非已发布版本**）
- **已核实事实**：
  1. deepin 发布 **deepin 27 前瞻**：打造面向各类 AI Agent 的操作系统安全底座 **Agent OS**，围绕系统上下文、任务执行、权限管理、记忆和安全审计，让不同 Agent 获得系统能力的同时受到**可追踪、可撤销**的权限约束。
  2. 小 U 同学已迭代：1.0 提供 AI 问答，2.0 支持文档编写和应用调用，3.0 具备任务规划与执行能力。
  3. 架构：**控制面与执行面分离**——控制面负责身份识别、权限授权、任务调度和审计记录，不直接执行操作；执行面负责文件处理、进程调用、网络访问和模型调用，在**沙箱**中运行，最后把执行证据写入**任务账本**；授权**限时、限范围**。
  4. **「双子空间」**：用户正常桌面与「智行空间」隔离，小 U 在独立空间操作浏览器和桌面软件；Agent 的文件修改先保存在隔离层，任务完成后生成**变更清单**，用户确认后才写入真实环境。
  5. **主动预办**默认**只读预演**，外发信息、改日程、更新任务状态等原则上需确认；高风险操作若用户未及时响应将**自动拒绝**并留记录。
  6. 记忆分四层（事件、摘要、偏好、派生），默认仅存本机、对本人可见；删除原始记录时派生信息同步失效。安全六项：身份与委托、最小权限、文件隔离、网络出口、任务恢复、可信审计；审计用**哈希链**记录。
  7. 生态：不跟现有 Agent 产品竞争，做统一基础设施；第三方 Agent 可通过标准 **Skill / MCP** 接口在用户授权后接入；文中列举 **ChatGPT、Claude、WorkBuddy、QwenWork** 称未来也可用；开放五大 SIG 方向（上下文、网关、模型与推理引擎、工具、原生应用）；分三阶段推进。
- **口径 / 限制 / 未证实**：**这是前瞻/路线图，不代表已交付**；「计划」「将」为原文用词；第三方 Agent 接入是「未来也可在授权后使用」；五大 SIG、三阶段等为 deepin 规划。
- **讨论角度**：① 你敢把系统权限交给 Agent 吗？② 「控制面/执行面分离 + 变更清单确认」能解决 AI 乱改文件吗？③ 操作系统做 Agent 底座，第三方 Agent 会买账吗？

### 7.4 `deepseek-v41-ascend` — 日经：DeepSeek V4.1 Flash 改进版训练同时使用英伟达与华为芯片

- **标题建议**：《日经：DeepSeek V4.1 Flash 改进版训练用上华为芯片，昇腾 2027 出货目标超 200 万颗》
- **日期**：2026-12-29 14:59 北京时间（06:59 UTC）；日经中文网 12 月 29 日报道
- **来源**：IT之家（作者 故渊，编译《日经中文网》）— <https://www.ithome.com/1/049/101.htm>
- **核实**：B｜IT之家正文已读；原始日经/路透报道未抓
- **已核实事实**：
  1. 《日经中文网》报道：DeepSeek 等中国 AI 企业正围绕**华为半导体**深化合作；**DeepSeek 于 12 月 14 日发布旗舰模型「V4.1 Flash」改进版，训练环节同时使用英伟达和华为芯片**；此前华为芯片主要用于该模型的**推理**环节。
  2. DeepSeek 于 **12 月 1 日**公开使用**昇腾**提升推理效率的软件，以降低其他 AI 企业适配昇腾的难度。
  3. 其他企业：月之暗面 **12 月 22 日**发布 **Kimi K3.2 Flash**，推理环节支持华为等国产芯片；**Kimi K3.1 Pro**（10 月发布）同样支持昇腾；稀宇科技 **12 月初**公开的 **M4** 模型通过与华为合作提升推理效率。
  4. 华为副董事长兼轮值董事长**徐直军 12 月 11 日**表示，**2026 年昇腾出货量已突破 100 万颗**，计划五年内增至 **10 倍**；路透社报道华为力争 **2027 年出货量超过 200 万颗**，达 2026 年的两倍以上。
  5. IT之家援引 **IDC**：**2026 年上半年**华为在中国数据中心 AI 芯片市场出货量份额 **28%**，接近英伟达的 **34%**。
  6. 昇腾由**中芯国际**等企业代工；订单集中下，**中芯国际 2026 年第三季度工厂开工率达 97%**。
- **口径 / 限制 / 未证实**：日经/路透转述，DeepSeek 未在文中直接置评；**「开工率 97%」是中芯国际 2026 Q3 的全厂数据，不是「昇腾代工厂明年开工率」**；**「200 万颗」是华为 2027 年目标（路透），不是 2026 年**；「V4.1 Flash 改进版」不是全新旗舰。
- **讨论角度**：① 训练用国产芯片，意味着什么？② 推理→训练的跨越有多难？③ 2027 年 200 万颗目标现实吗？

### 7.5 `deepseek-outage-dec29` — DeepSeek 12 月第 10 次故障：网页与 API 两次性能下降

- **标题建议**：《DeepSeek 又崩了：12 月第 10 次故障，15:25–15:59、16:41–17:09 两次性能下降》
- **日期**：2026-12-29 16:50 北京时间（08:50 UTC）
- **来源**：IT之家（作者 问舟，引 DeepSeek 服务状态页）— <https://www.ithome.com/1/049/229.htm>
- **核实**：A｜IT之家正文已读；状态页原文未抓
- **已核实事实**：
  1. **2026 年 12 月 29 日**，DeepSeek 服务状态页发布事件报告，确认网页与 API 出现性能下降；事件状态标记为「已解决」，持续约 **34 分钟**。
  2. 状态页记录：性能下降发生于北京时间 **12 月 29 日 15:25 至 15:59**；受影响服务包括 **DeepSeek V4 Pro API、DeepSeek V4.1 Flash API 以及对话服务**。
  3. 15:25 更新记录显示「正在排查问题，以定位原因」，三项服务均标记为性能下降；15:59 更新为「本次问题已解决，服务已恢复」。
  4. 故障解决后，DeepSeek 于 **16:41** 再次出现网页/API 性能下降；截至 **17:09** 已解决，持续约 **28 分钟**。
  5. IT之家称这是 DeepSeek 本月累计**第十次（第七天）**发生较严重故障，此前故障时长均低于 **15 分钟**；截至发稿官方未进一步说明，未披露原因、受影响用户范围或请求失败比例。
- **口径 / 限制 / 未证实**：基于 DeepSeek 状态页与 IT之家报道；「第十次」为 IT之家统计口径；原因未公布。
- **讨论角度**：① 一个月十次故障，你还能把工作流押在单一 API 上吗？② 状态页写「已解决」但没给原因，这算透明吗？③ 你会做多模型备份吗？

### 7.6 `ai-jobs-entry-level` — WSJ：AI 压低初级程序员招聘，资深人才更抢手

- **标题建议**：《WSJ：初级程序员招聘被 AI 压缩，资深更抢手；数据中心建设才是就业最大拉动》
- **日期**：2026-12-29 15:17 北京时间（07:17 UTC）；《华尔街日报》**12 月 28 日**发文
- **来源**：IT之家（作者 故渊，编译 WSJ）— <https://www.ithome.com/1/049/111.htm>
- **核实**：B｜IT之家正文已读；WSJ 原文未抓
- **已核实事实**：
  1. 麻省理工学院经济学家 **Lindsey Raymond** 与微软研究院的 **Eleanor Dillon** 分析一批科技公司推出 AI 工具后的招聘变化：AI **显著减少**企业对**初级程序员**的招聘需求；**高级程序员**招聘保持稳定，企业更倾向经验更丰富、学历更高的人。
  2. 编程强度较低的初级技术岗位基本未受冲击，例如**基础设施工程师**；文章认为关键看 AI 接手了岗位的哪部分工作。
  3. 数据中心建设是当前就业最大拉动力：截至 **2026 年 11 月**，美国建筑业今年新增就业约 **10 万个**；非住宅建筑企业和承包商新增 **11.1 万个**岗位（含数据中心工人）；美国商务部数据：**2026 年前 10 个月数据中心建设支出同比增长 53%**。
  4. 其他：Burning Glass Institute 劳动经济学家 **Guy Berger** 认为 2027 年许多人要花更多时间筛选 AI 生成的海量信息；MIT 的 **Arjun Ramani** 与 **Whitney Zhang** 发现 AI 润色的申请传递信息更少，雇主转向内部推荐、过往经验等更耗时信号。
  5. 研究机构 **Epoch AI**：截至 **12 月 27 日**，软件厂商与安全研究人员借助新型 AI 工具已发现近 **19,000 个**安全漏洞，去年同期约 **5,400 个**。
- **口径 / 限制 / 未证实**：为 IT之家编译；研究样本/方法未在文中给出；「初级程序员招聘暴跌」是 IT之家标题表述，正文为「显著减少」；**不要写成「AI 导致失业」的确定因果**。
- **讨论角度**：① 初级程序员还有入行窗口吗？② 你所在的岗位，AI 接手了哪部分？③ 「数据中心建设拉动就业」能持续到 2027 吗？

### 7.7 `anthropic-claude-desktop-test` — Anthropic 承认 Claude Desktop 反欺诈检测测试：<10% 个人账号，已关闭并删数据

- **标题建议**：《Anthropic 回应 Claude Desktop 设备扫描：测试 12 天、覆盖不到 10% 个人账号，已关闭并删数据》
- **日期**：2026-12-29 17:45 北京时间（09:45 UTC）
- **来源**：IT之家（作者 问舟，引 Anthropic 官网）— <https://www.ithome.com/1/049/283.htm>
- **核实**：A｜IT之家正文已读；Anthropic 官网原文未抓
- **已核实事实**：
  1. Anthropic 宣布已**关闭**此前在 Claude Desktop 开展的**反欺诈检测测试**，并**开始删除**测试期间收集的数据。
  2. 测试于 **2026 年 12 月 15 日至 27 日**运行，仅覆盖使用 Claude Desktop 的**不到 10%** 的 **Free、Pro、Max、Ultra** 个人账号；**Team、Enterprise** 企业账号未受影响；**未曾读取用户的聊天或文档内容**。
  3. 目的：识别批量创建虚假账号、转售账号等滥用行为；公司承认测试中加入的代码访问范围**超出实际测试所需**，可能允许访问比实际收集范围更广的数据。
  4. 收集的数据：设备标识符、硬件信息、操作系统版本、磁盘加密状态、杀毒软件状态、网络连接类型（含是否使用代理）；设备所在地区、时区、语言、电脑是否由远程访问、是否由企业或学校管理；部分设备标识符**哈希**后才发送。
  5. Anthropic 强调：未读取聊天记录、文档内容，未收集键盘输入，检测无法控制用户设备；不涉及 Claude API 账号、终端版 Claude Code、Team/Enterprise、第三方 Claude 安装版及 Claude for Government；即使用户在工作设备上用个人账号，也可能被纳入。
  6. **iOS/Android 版 Claude 此前也包含类似测试代码**，现已关闭；正在删除桌面与移动端数据，后续移动端更新将移除代码；桌面端稳定版 **20.3155.2** 已移除，latest 渠道需 **≥20.9373.0**，staggered 渠道需 **≥19.39161.8**；用户无需主动申请删除，法律要求保留的少量数据除外。
- **口径 / 限制 / 未证实**：为 Anthropic 官方说法经 IT之家转述；「测试目的为反欺诈」「未读取聊天记录」是公司表述；**这是既有热点 3（Claude 客户端设备扫描争议）的后续**，可作为 tech/开源频道补充。
- **讨论角度**：① 反欺诈与用户知情权的边界在哪？② 代码「访问范围超出所需」意味着什么？③ 你会检查客户端版本并升级吗？

### 7.8 `moore-threads-ai-compute` — 摩尔线程张建中：中美 AI 算力 1:7，2027 年 5 万亿参数模型才能参与竞争（可选）

- **日期**：2026-12-29 16:43 北京时间（08:43 UTC）
- **来源**：IT之家（作者 归泷）— <https://www.ithome.com/1/049/227.htm>
- **核实**：A｜IT之家正文已读（**厂商发布会口径，未独立核实**）
- **已核实事实**：
  1. 摩尔线程创始人、董事长兼 CEO **张建中** 在 MUSA 开发者大会上表示：预计 **2027 年 5 万亿以上参数**的模型才能参与竞争，**10 万亿以上**才可能跻身全球前三；**美国与中国的 AI 算力是 7:1**，差距必须通过芯片填补。
  2. 同日发布：「庐山」工程第一片晶圆首秀；夸娥 3.0 十万卡超级智算集群（AI 算力 **240 EFLOPS**、系统内存 **25PB**、存储 **350PB**）；MTT SGX6000H 服务器；旗舰 GPU **MTT S6000**（AI 算力为 S5000 的 3 倍，原生支持 FP4 至 FP64）；推理 GPU **MTT T1000**（192GB 显存）；**MTT C256** 超节点（256 颗 S6000、**610 PFLOPS**）。
- **口径 / 限制 / 未证实**：均为厂商发布会表述；性能/算力数字未独立验证；「1:7」为张建中个人判断。
- **讨论角度**：① 1:7 的差距怎么追？② 国产 GPU 的软件生态比算力更难吗？③ 2027 年 5 万亿参数是拐点吗？

### 7.9 `us-data-center-permits-2026` — 2026 年美国数据中心建设许可同比 +83%，弗吉尼亚近半（可选）

- **日期**：2026-12-29 17:00 北京时间（09:00 UTC）
- **来源**：IT之家（作者 远洋，引 Tom's Hardware / MLQ.ai）— <https://www.ithome.com/1/049/231.htm>
- **核实**：B｜IT之家正文已读；MLQ.ai 原始数据未抓
- **已核实事实**：
  1. MLQ.ai 数据（截至 **12 月 24 日**）：**2026 年美国数据中心建设许可数量同比激增 83%**，从 2025 年的 **1,138 份**升至 **2,080 份**；近半数位于**弗吉尼亚州**，加上得州、亚利桑那州合计约占 **82%**。
  2. 许可涵盖新建、扩建及消防安全等市政审批，**无论最终是否获批**均计入；2023 年 164 份、2024 年 491 份；2026 年 5 月 309 份、7 月 88 份、11 月 184 份。
  3. 弗吉尼亚州**劳登县**一地 **674 份**，约占全美三分之一；企业口径：**AWS 281 份**、Equinix 128 份、微软 102 份；超过四分之一许可未具名运营商。
  4. 统计局限：许可数量**不能直接等同于实际建成**的数据中心数量（含单个电梯等小型工程）；ConstructConnect 统计 2026 年 1–10 月实际破土动工 **201 个**；美国人口普查局：10 月数据中心建筑支出折年率 **1,052 亿美元**、同比 **+94%**（仅建筑本身）。
  5. 劳登县监事会已投票暂停最长 **12 个月**的新项目表决，可能影响在审 **33 个**项目；SemiAnalysis 认为全美 300 多项地方禁令预计仅会拖延 **3 个**项目。
- **口径 / 限制 / 未证实**：许可数 ≠ 建成数；MLQ.ai 数据仍在补录；「+83%」为许可数量同比。
- **讨论角度**：① 许可激增能代表 AI 基建热度吗？② 地方「暂停令」会拖慢数据中心吗？③ 数据中心该建在电网/水源紧张的地方吗？

### 7.10 `ai-native-games-36kr` — 36氪：WorldOS 年化营收千万美元级；AI 进入游戏研发运营（可选）

- **日期**：2026-12-29（两篇 36氪，RSS 显示 17:45 与 16:00 +0800）
- **来源**：36氪 — <https://36kr.com/p/4133022027245058> ；<https://36kr.com/p/4132926415759105>
- **核实**：B｜**36氪页面被反爬拦截，正文取自 RSS 内的长文/全文**
- **已核实事实**：
  1. 36氪体验的 AI 原生应用 **WorldOS**（美国创业公司 **Entropia**）：每部作品是一个「世界」，创作者设定人物与规则，玩家说出想做什么、AI 推演后果；据 SensorTower 等平台数据推算，上线数月**年化营收已达千万美元级别**；日本是表现最突出的市场之一。
  2. 商业化：玩家用「电量」按回合付费，付费玩家消耗的电量有一部分计入创作者收益；改编作品的原作者与改编者也能分成；平台模块市场（时钟、聊天、角色状态、任务面板等）已有**数千个可复用模块、数万张原创地图**；部分世界创作者月兼职收入达**数千美元**（36氪了解/TikTok 分享，非平台官方数据）；少数重度玩家单月花费可达数千美元。
  3. 第二篇《从游戏出发，AI 时代的下一门生意在哪？》：据《2026 中国游戏产业 AI 发展报告》，国内收入排名前 50 的游戏企业中约**八成**已公开披露 AI 布局；网易《逆水寒》手游已诞生超 **4,000 万位 AI 门客**；腾讯游戏 Motus 团队用 AI 把角色骨骼绑定与蒙皮从数天缩短到数小时。
  4. 趣丸科技案例：TT 语音拥有 **2 亿**用户；趣丸千音把译制周期从 30 天缩短到 3 天、成本下降九成；深度服务超 100 家影视漫客户、10 万个 OPC、运营 3,000 多个 YouTube 频道。
- **口径 / 限制 / 未证实**：36氪页面反爬，正文来自 RSS；WorldOS 营收为 SensorTower 等推算，非官方财报；创作者收入为个案/平台外分享；第二篇为年终特稿、含趣丸科技案例，注意商业宣传倾向。
- **讨论角度**：① AI 原生游戏，玩家买的是「玩法」还是「想象力」？② 按回合付费 + 创作者分成，能跑通吗？③ 当人人都能做游戏，创作者靠什么赚钱？

---

## 八、未抓到正文 / 需谨慎的来源清单

| 来源 / 条目 | 情况 | 处理建议 |
|---|---|---|
| Variety 4 篇（XO Kitty、Filoni、Ellison、HP 收视） | 页面仅渲染 JSON-LD **导语**（约 500 字符），完整正文未抓到 | 只用标题 + 导语 + 已给引语；不要扩写 |
| 36氪 2 篇（WorldOS、AI 游戏特稿） | 页面返回**反爬验证页**（约 25KB，无标题），正文取自 RSS 的长文/全文 | 可引用，注明「据 36氪 RSS 全文」；URL 仍可点 |
| PlayGround.ru（VRChat AI 标注） | Steam 新闻 JSON 中为 **cp1251 乱码**，已本地转码；原始 PlayGround.ru 页面与 VRChat 官方调查原文未抓 | 只当二手转述，必须写明「2026-10-30 转载、文中称 10-28 发布」 |
| VRChat 官方公告 | 来自 **Steam 新闻接口**的 Steam 社区公告转载，未抓 VRChat 官方论坛/网站原文 | 时间戳用 Steam 公告 `date`；正文引语按公告原文 |
| Minecraft Deep Freeze | 官方正文**极短**（两段），无更新日志 | 只写官方列出的要素，不补机制 |
| GamesIndustry.biz | 本次文章页**可直接抓取并读到正文**（与旧记录 403 不同）；RSS 仍只有摘要 | 正文数据可直接引用；注意其「据……报道」的二手部分 |
| LightLog（少数派 120982） | 页面 `datePublished` 为 **2026-12-20**；RSS 于 **12-29** 再次列出 | 写「12 月 20 日发布、12 月 29 日再推荐」或只写 12 月 20 日 |
| NYGA（GamesIndustry.biz） | 原文写颁奖礼 `January 19, 2026`，与 2027 ceremony 矛盾 | 引用时注明「原文年份疑为笔误」 |
| Minecraft New Year Sale | 送礼截止时间**正文 10AM PT vs 免责声明 10:00PM PT** | 引用时注明两处不一致，以官方免责声明为准 |
| Xbox × Skydance（GI vs Xbox Wire） | GI 称此前「已交付两部 Minecraft 电影」；Xbox Wire 称续集 2027-07-23 上映 | 以 Xbox Wire 日期为准，或写「此前合作《Minecraft》电影系列」 |
| 少数派 Leica 段（121846） | Matrix 社区周报中的**作者投稿**，价格为个案二手成交 23,800 元 | 不写成市场价/评测结论；标注「个人体验」 |
| 《熊出没·我们》 | 剧情来自**定档预告**，非成片 | 写「预告显示/定档预告中」 |
| iPhone 18e | 博主爆料，苹果**未官宣** | 标题与正文都标注「爆料/传闻」 |
| GTA 6 数据（Open World / Ampere / Circana / Newzoo / ONS） | 分别为样本追踪、分析机构估算、市场统计、官方统计，口径不同 | 每个数字都带口径；不要跨来源相加 |
| NHS 心梗稿 | **英国 NHS 语境**，急救电话 999 | 面向中国读者注明语境，不当作医疗建议 |
| Anthropic 回应 | 公司官方说法，原始官网未抓 | 用「Anthropic 称/表示」 |
| Danganronpa 2x2 | 公司声明 + PC Gamer 转述；泄露内容本身不应传播 | 不描述泄露内容，只写公司回应 |
| 中新网 3 篇（登高/148 冠军/匹克球） | 正文已读，但官方报告/组委会原文件未抓 | 用「据中新网报道」；数字按原文 |
| IT之家 各篇 | RSS pubDate 是 GMT，页面时间为北京时间；本次以页面时间标注并换算 UTC | 写稿时用北京时间更贴近读者 |

---

## 九、建议优先使用的 10 个最扎实热点

> 排序综合考虑：来源层级（官方/正文）、数字与细节密度、时效性（12 月 26–29 日）、跨频道延展性。

1. **`gta6-55-percent`（console）** — Open World 样本、口径、引语齐全，数字具体（55% / 39% / 22,585 人 / 30 款游戏），讨论面广（大作虹吸、玩家时间）。
2. **`xbox-skydance-halo-warcraft`（console）** — Xbox 官方公告 + GI 补充，IP 大、细节足（Kilter Films 三人、2027-07-23 Minecraft 续集、2028-06-30 CoD 电影）；注意两处口径冲突。
3. **`vrchat-nye-bbno`（vrchat）** — 官方公告、时效最强（12/31 23:40 ET = 1/1 04:40 UTC），免费/全平台/无需 VR、带朋友得 companion，适合跨年前后发帖。
4. **`mc-snowball-showdown`（minecraft）** — 官方规则/奖励细则完整（三队、56 个 Icebreakers、四款披风、Twitch/TikTok 15 分钟），活动持续到 1/2，可做攻略帖。
5. **`mc-deep-freeze`（minecraft）** — 官方免费更新，冬季时效强、门槛低，适合「你最喜欢哪个新内容」轻讨论。
6. **`boonie-bears-we-2027`（acg）** — 中文合家欢 IP、定档大年初一，预告信息具体（熊大顶流歌手、光头强老板、吉拉），春节档话题可延续。
7. **`house-of-the-dragon-piracy-2026`（acg）** — TorrentFreak 年度榜 + 方法调整 + 完整 Top10，争议点天然（盗版能否代表热度）。
8. **`chen-lin-100km-dq`（fitness）** — BBC 全文，人名/成绩/时间/规则差异齐全，规则与程序正义讨论度高；注意双方说法并列。
9. **`deepin-27-agent-os`（opensource）** — 细节最丰富的国产 OS 前瞻（控制面/执行面、双子空间、变更清单、哈希链审计），适合技术向深度讨论；必须标注「前瞻/计划」。
10. **`leica-q2-monochrom`（photo）** — 少数派全文、价格与型号具体（23,800 元、Q2 Monochrom、13 档、100,000 ISO），可带出黑白摄影与街拍伦理。

**紧随其后（可替换）**：`harry-potter-hbo-premiere`（4680 万 + Ellison 表态，Variety 导语）、`anthropic-claude-desktop-test`（既有热点 3 的官方后续）、`gta6-november-charts`（三套 11 月数据）、`lightlog-film-app`（胶片 App，功能/价格齐全）、`pocketnt-0-2-9`（免 root 跑 Windows 程序，极客话题）、`ny-game-awards-2027`（GTA 6 八提六类）。

---

## 十、给内容创作代理的使用提醒

1. **先看核实级别**：C 级（Variety 导语、爆料、二手转述）不要写成「已证实」；B 级中的分析机构数据（Open World、Ampere、Circana、Newzoo、SensorTower 推算）要带「估算/统计口径」。
2. **每个主题的事实与角度分开**：第 1–7 节的「讨论角度」只是运营建议，不要写进「事实」段落。
3. **时间写法**：中文稿建议「北京时间 + UTC」双写；海外活动保留 PT/ET 并换算 UTC；旧闻（VRChat AI 标注 10 月底、Dungeons II DLC 12-01、VRChat 2026.4.2 11-24）必须写明日期。
4. **不要合并口径**：GTA 6 的英国 ONS、美国 Circana、Newzoo 主机榜、Open World 时长、Ampere 迁移是五套不同数据；VRChat 89,979 是 Steam 单平台。
5. **敏感与合规**：不写政治、军事冲突、灾难、未成年人、个人隐私；Danganronpa 泄露不描述内容；NHS 稿注明英国语境、不作医疗建议；Chen Lin 稿并列双方说法、不预判申诉结果；Leica 稿的 23,800 元是个案不是行情；iPhone 18e 与 deepin 27 分别标注「爆料」「前瞻」。
6. **原始资料可复查**：正文提取件在 `.run/demo2-research/raw/*.txt`，Steam 公告在 `.run/demo2-research/vrchat-*.txt`，RSS 条目在 `.run/demo2-research/*-items.jsonl`。



