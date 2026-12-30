# 演示数据第二阶段 · 内容创作规范（供内容子代理使用）

> 目标：为「群岛 Isles」新增 7 个公开频道、21 个虚构用户、70 条帖子及评论/点赞等互动。
> 所有事实必须来自 `research-brief.md`（由调研子代理根据 2026-12-29 实际抓取的网页整理）或 `docs/demo-data-sources.md`；**不得编造数字、人名、引语、日期或来源**。
> 写作语言：简体中文。社区口吻，第一人称，像真实用户在频道里发帖/回帖，而不是新闻稿。

## 1. 文件与导出

每个内容子代理只写自己负责的文件（见任务分配），文件格式为 ESM：

```js
/**
 * 第二阶段扩展内容：xxx 频道。
 * 事实来源见 research-brief.md / docs/demo-data-sources.md。
 */
export const POSTS = [
  { ... }, // 见下方字段
];
```

不要 import 其他内容文件；不要写数据库或调用写接口。只写内容文件。

## 2. 帖子字段

```js
{
  key: 'mc1',                    // 全局唯一，建议频道前缀 + 序号：mc1..mc10, vr1..vr10, con1.., acg1.., ph1.., fit1.., os1..
  channel: 'minecraft',          // 新频道 key：minecraft / vrchat / console / acg / photo / fitness / opensource
  board: '生存与建筑',            // 必须是该频道 boards 之一
  author: 'block_chen',          // 必须是该频道 members 之一（key）
  topic: 'mc-deep-freeze',       // 话题 slug，见 §4；同一话题至少 2 条帖子，且作者不同
  pinned: false,                 // 仅频道置顶帖为 true；每频道恰好 1 条，且作者必须是该频道 owner
  title: '……',                   // 18–40 字左右，像社区帖子标题；不要用新闻通稿标题
  createdAt: '2026-12-18T09:20:00Z', // UTC；必须在 2026-12-16T00:00:00Z ~ 2026-12-29T10:00:00Z 之间，且晚于事实发生/报道时间
  views: 320,                    // 80–930 整数；越热的话题/越早的帖子可越高
  shares: 4,                     // 0–20 整数
  likes: 5,                      // 3–6 整数（脚本会从频道其他成员中选人点赞，不含作者）
  content: '第一段……\n\n第二段……', // 150–380 个非空白字符；2–4 段；中文 >= 110 字；不出现 @ 与「作为 AI」
  comments: [
    { by: 'mu_zi', text: '……', replies: [ { by: 'block_chen', text: '……', to: 'mu_zi' } ] },
    { by: 'he_yu', text: '……' },
  ],
}
```

### 评论要求
- 每帖评论总数（顶级 + 楼中楼）**2–5 条**，至少 1 条顶级；建议 2–3 条顶级，0–2 条楼中楼。
- 评论者 `by` 必须是该频道成员；`replies[].by` 同样必须是成员；`to` 是被回复者（默认顶级评论作者），必须是成员。
- 允许帖子作者在自己帖子下补充说明，但每帖至少有 1 位其他成员评论。
- 评论要口语化、短句、有来有回；允许不同意见、轻微吐槽，但不人身攻击、不引战、不复制正文。
- 评论时间由脚本自动排在帖子之后（按固定随机分布），不用在内容里写时间。

### 事实与口径（最重要）
- 帖子要明确时间锚点与来源（如「看到 IT之家 12 月 29 日的报道」「Xbox 12 月 18 日官方公告」「Minecraft 官网 12 月 21 日的文章」），用社区口吻转述，不要伪造引语。
- 数字、人名、日期、产品名必须与 `research-brief.md` 一致；估算/分析机构数据要写明「估算/样本口径未披露」；诉讼要写「指控/否认/未裁决」；爆料要写「爆料，未官宣」；媒体转述要注明媒体名。
- 不要写政治/军事冲突/灾难/未成年人/个人隐私/低俗内容；不要写攻击操作细节；不要冒充真实人物发帖（帖子作者都是虚构用户）。
- 不要大段照抄来源原文；用「我」的感受 + 事实转述 + 提问/观点。
- 每帖结尾自然带一个讨论问题或邀请分享，但不要每帖都用同一个句式。

## 3. 频道、成员、板块、置顶作者

> 成员矩阵见 `personas.mjs` 的 `NEW_CHANNELS`。下面列出可直接引用的 key 与昵称。

### minecraft（方块与红石）— owner: `block_chen`（陈方块）
- 成员：block_chen、redstone_li（李红石）、creeper_xiao（小苦）、mu_zi（木子）、he_yu（何宇）、xiao_bei（小北）、pad_zhou（手柄周）
- 板块：综合讨论 / 生存与建筑 / 红石与模组 / 服务器与联机
- 必含热词：`Minecraft`、`Deep Freeze`、`雪球大作战`、`Minecraft Dungeons II`

### vrchat（VRChat 夜航站）— owner: `zhou_yuan`（周远）
- 成员：zhou_yuan、world_lin（林世界）、avatar_yu（阿羽）、vr_dan（蛋总）、cosplay_qiu（邱邱）、xiao_bei（小北）、mu_zi（木子）、he_yu（何宇）、tang_tang（糖糖）
- 板块：综合讨论 / 活动与演出 / 地图与创作 / 新手互助
- 必含热词：`VRChat 跨年`、`bbno$`、`初音未来`、`Cosmic Princess Kaguya`

### console（主机与大作）— owner: `pad_zhou`（手柄周）
- 成员：pad_zhou、indie_mao（猫独立）、award_tang（唐奖）、zhou_yuan（周远）、he_yu（何宇）、mu_zi（木子）、xiao_bei（小北）、vr_dan（蛋总）
- 板块：综合讨论 / 主机游戏 / 独立游戏 / 行业观察
- 必含热词：`Steam Machine`（`GTA 6` 已存在，可自然使用）

### acg（二次元放映厅）— owner: `anime_su`（苏新番）
- 成员：anime_su、manga_he（何漫画）、cosplay_qiu（邱邱）、avatar_yu（阿羽）、tang_tang（糖糖）、chen_mo（陈默）、a_qi（阿七）、zhou_yuan（周远）
- 板块：综合讨论 / 新番与动画 / 漫画与轻小说 / Cos 与周边
- 必含热词：`龙之家族`、`熊出没`、`2027 春晚`、`Cosmic Princess Kaguya`、`初音未来`

### photo（取景框）— owner: `lens_gu`（顾镜头）
- 成员：lens_gu、film_xia（夏胶片）、city_pan（潘城市）、geek_qi（祁极客）、tang_tang（糖糖）、a_qi（阿七）、chen_mo（陈默）、xiaoman_lin（林小满）
- 板块：综合讨论 / 街拍与日常 / 胶片与后期 / 器材交流
- 必含热词：`徕卡 Q2`、`胶片摄影`

### fitness（跑过冬天）— owner: `run_ke`（柯跑跑）
- 成员：run_ke、gym_ning（宁教练）、hike_yan（严登高）、xiao_bei（小北）、zhou_yuan（周远）、he_yu（何宇）、xiaoman_lin（林小满）、a_qi（阿七）
- 板块：综合讨论 / 跑步与越野 / 健身与恢复 / 徒步与户外
- 必含热词：`越野跑`、`新年登高`

### opensource（开源与效率）— owner: `dev_yan`（严开源）
- 成员：dev_yan、geek_qi（祁极客）、ai_observer（观察员）、indie_mao（猫独立）、world_lin（林世界）、mu_zi（木子）、he_yu（何宇）、xiaoman_lin（林小满）、zhou_yuan（周远）
- 板块：综合讨论 / 开源项目 / 开发工具 / AI 与工作
- 必含热词：`DeepSeek`、`开源`

## 4. 各频道话题与帖子分配（每频道 10 条，话题至少 2 条、作者不同）

> 具体事实见 `research-brief.md`。以下是建议分配；如某条事实不够扎实，可在同频道内调整，但总帖数、话题数、必含热词必须满足。

### minecraft（10 条）
- `mc-deep-freeze`（3 条）：Deep Freeze 免费更新（12/8 上线）：frostbites、ice balls、snow forts、snow bricks、ice crystals、新冰雪生物群系等；角度：生存开荒、建筑/雪堡、Java 与 Bedrock 双版本。
- `mc-snowball`（3 条）：雪球大作战（12/21 公告，12/26–1/2，Bedrock）：三队（Arctic Allays / Frosty Foxes / Frozen Frostbites）、每日 Icebreaker、披风奖励（含 Avalanche Cape 条件）、Twitch/TikTok 观看 15 分钟奖励、Winter Spotlight（12/22–1/4）。
- `mc-dungeons`（2 条）：Minecraft Dungeons II: The Humblers Awaken（12/1 DLC）：Sift 新区域、新 mobs/装备、免费更新、经典皮肤、Brave Haven 每日/每周试炼、PS5 启动问题修复。
- `mc-sale`（1 条）：New Year Sale 2026（12/17–1/12，33% off、每日 75% doorbuster、The Bloop / Biomes O' Plenty、送礼 Puffy Pine Parka 截止 12/31 10AM PT）。
- `mc-gta6`（1 条）：GTA 6 从 Minecraft 抢走最多玩家（Ampere Analysis，12/17 报道；估算口径）。

### vrchat（10 条）
- `vr-peak`（2 条）：Steam 同时在线 89,979（12/26，PC Gamer 12/27 引 SteamDB；Steam 单平台口径；2017 年 2 月发售）。
- `vr-nye`（3 条）：New Year's Eve with bbno$（12/31 11:40 PM ET = 1/1 4:40 UTC；嘉宾 Ironmouse；免费、无需 VR、全平台；NYE 2027 world、y2k/frutiger aero；全天社区直播与 booth；带朋友注册奖励 companion）。
- `vr-kaguya`（2 条）：Cosmic Princess Kaguya! 12/26 9:00 PM JST / 12:00 UTC 在 VRChat 演出；Tsukuyomi 世界、角色 Kaguya/Iroha/Yachiyo、Black onyX；所有平台可看；fan art exhibition、控制教学。
- `vr-miku`（1 条）：Hatsune Miku YOZORA PROGRAM（12/5、12/12、12/19 的 0:00/5:00/13:00 UTC；免费；曲目；世界开放到 12/20）。
- `vr-update`（1 条）：Release 2026.4.2（Live Now tab、Public Instance Ownership、World Upvotes、Direct Arm Control for Desktop users）。
- `vr-ai-label`（1 条）：VRChat 拒绝给 AI 内容加标签/过滤器的争议（10 月 28 日调查结果；95% 受访者希望标注；3141 种组合、无一种超过 10%；担心互相举报/骚扰）。**注意这是 10 月底旧闻，帖中要写明时间**。

### console（10 条）
- `con-gta6-time`（2 条）：GTA 6 发售三周仍占玩家总游戏时长 55%，整体游戏时长下降 39%（GamesIndustry.biz 12/18；Ampere 等分析数据）。
- `con-gta6-sales`（2 条）：英国 11 月零售指数 +0.3%（ONS，12/18）；美国 11 月游戏支出 +31% 至 71.4 亿美元（GTA 6 + Ocarina of Time，12/17）；Newzoo 11 月主机收入/MAU 榜首（发售 12 天，12/17）。
- `con-gta6-awards`（1 条）：GTA 6 获 New York Game Awards 2027 六个类别 8 项提名（12/16）。
- `con-steam-machine`（1 条）：PC Gamer 12/26 评论「I bloody love my Steam Machine...」——作者为什么喜欢、对争议的看法（抓正文后写）。
- `con-xbox-skydance`（1 条）：Xbox 12/18 官宣与 Skydance 扩大合作：《光环》首部剧情长片、《魔兽》剧集（Kilter Films 诺兰/乔伊/威克姆执行制片）；此前两部 Minecraft 电影；首部《使命召唤》电影 2028。
- `con-ai-dev`（2 条）：Paradox 把生成式 AI 变成公司方向（12/18）；Cliff Bleszinski 称绝大多数开发者都在用 AI 但不愿承认（12/21）；Tabletop Simulator 承认 AI 辅助编程但否认 AI 美术（12/28）——三条可拆成 2 条帖子。
- `con-danganronpa`（1 条）：Danganronpa 2x2 泄露片段，Spike Chunsoft 称将采取「firm action」并追究法律责任（PC Gamer 12/26）。

### acg（10 条）
- `acg-kaguya`（2 条）：Cosmic Princess Kaguya! 在 VRChat 演出（同 vr-kaguya 事实，ACG 视角：动画电影 × 虚拟空间联动）。
- `acg-miku`（2 条）：初音未来 YOZORA PROGRAM 虚拟演唱会（同 vr-miku 事实，ACG 视角：虚拟歌姬演出、曲目）。
- `acg-danganronpa`（2 条）：Danganronpa 2x2 泄露与官方强硬回应（同 con-danganronpa 事实，ACG 视角：弹丸论破系列、泄露对玩家的影响）。
- `acg-bears`（1 条）：《熊出没·我们》定档 2027 年 2 月 6 日（大年初一），系列第 13 部新春电影；熊大新身份、熊二寻找熊大（IT之家 12/29）。
- `acg-dragon`（1 条）：《龙之家族》第三季成 2026 年 BitTorrent 盗版下载量最高电视剧，力压《辐射》第二季、《七王国的骑士》（TorrentFreak 年度报告，IT之家 12/29）。
- `acg-hp`（1 条）：HBO 新版《哈利·波特》首播三天 4680 万（已有资料）+ David Ellison 称赞其创纪录首播（Variety 12/29）。
- `acg-cny`（1 条）：2027 年总台羊年春晚分会场：太原、南昌、广州、敦煌（IT之家 12/29）。

### photo（10 条）
- `ph-leica`（2–3 条）：徕卡 Q2 Monochrom（少数派社区速递 12/29 的具体内容；黑白旁轴/固定镜头等以简报为准）。
- `ph-lightlog`（2 条）：LightLog 胶片摄影记录 App（少数派 App+1，12/29；具体功能/价格/平台以简报为准）。
- `ph-lexar`（1 条）：雷克沙 Muse 缪斯移动固态硬盘（12/29；全球最薄、磁吸接口、512GB 1498 元 / 1TB 2668 元、ProRes 4K 120 帧直录、300 余家 Apple 授权店）。
- `ph-iphone18e`（1 条）：iPhone 18e 模具升级/或增设相机控制按钮（12/29 IT之家，爆料性质，注明未官宣）。
- `ph-winter`（2–3 条）：季节/日常摄影讨论（年末城市夜景、跨年拍照、冬天扫街、胶片年末总结等），可结合「新年」氛围，但不要编造新闻事实；可以自然提到 12/29、跨年、冬季。
- 如需要，可把「VRChat 里拍虚拟照片」或「Minecraft Deep Freeze 雪景截图」作为摄影视角的一条，但话题 slug 用 `ph-virtual`，且不能编造事实。

### fitness（10 条）
- `fit-trail`（3 条）：BBC 12/29「Chinese trail runner stripped of 100km title over missing cable」——以简报核实的选手、赛事、缺什么 cable、处罚、申诉情况为准；角度：越野跑规则/装备检查/赛事公平/选手处境。
- `fit-hike`（2 条）：2027 年全国新年登高健身大会 1 月 1 日开幕，主会场北京昌平居庸关长城、浙江江山江郎山等（中新网 12/29）。
- `fit-champions`（1 条）：2026 年中国运动员在 32 个项目上获得 148 个世界冠军（中新网 12/29）。
- `fit-pickleball`（1 条）：全国全民健身大赛职工匹克球赛总决赛在广州举行（中新网 12/29）。
- `fit-heart`（1 条）：NHS 提醒年末心脏病发作高峰（BBC 12/29，具体建议以简报为准）。
- `fit-winter`（2 条）：冬季训练/年末总结/新年目标（个人经验分享，不编造新闻）。

### opensource（10 条）
- `os-deepseek`（2 条）：DeepSeek 12/14 发布 V4.1 Flash 改进版，训练同时使用英伟达和华为芯片；昇腾代工厂开工率 97%、明年出货目标超 200 万颗（日经中文网/IT之家 12/29）。
- `os-deepseek-outage`（1 条）：DeepSeek 12/29 网页与 API 性能下降约 34 分钟，恢复后 16:41 再次出现问题、17:09 恢复；12 月第十次故障（IT之家 12/29）。
- `os-droidmony`（2 条）：Droidmony 开源项目让 Android 以应用形式运行 HarmonyOS 7，无需刷机/Root/虚拟机，支持 120Hz（IT之家 12/29）。
- `os-pocketnt`（1 条）：PocketNT 免 root 在 Android 上运行未修改的 Windows 程序（用户模式 NT 内核），12/29 0.2.9 版本（IT之家 12/29）。
- `os-deepin`（1 条）：deepin 27 前瞻 Agent OS，向 ChatGPT、Claude、WorkBuddy 等开放系统上下文与安全能力，权限可追踪可撤销（IT之家 12/29）。
- `os-ai-jobs`（2 条）：AI 重塑美国就业，初级程序员招聘暴跌、资深人才更抢手（华尔街日报 12/28，IT之家 12/29 编译）；可结合 Tabletop Simulator 的 AI 辅助编程争议（PC Gamer 12/28）作为开发者视角。
- `os-tabletop`（1 条）：Tabletop Simulator 开发者使用 AI 辅助编程但否认 AI 生成美术，社区质疑（PC Gamer 12/28）。

## 5. 硬性校验（脚本会逐条检查，未通过会拒绝灌库）

- 每频道恰好 10 条帖子；`channel` 必须是 7 个新频道之一；`board` 必须是该频道板块；`author`、`comments[].by`、`replies[].by`、`replies[].to` 必须是该频道成员。
- `key` 全局唯一；`title` 全局唯一；**置顶帖所在话题**至少 2 条帖子且作者不同；其他话题允许只有 1 条（若 ≥2 条则作者不同）；每频道至少 4 位不同作者。
- 每频道恰好 1 条 `pinned: true`，且 `author` 等于该频道 owner；置顶帖必须属于一个有 ≥2 条帖子的话题。
- `createdAt` 在 2026-12-16T00:00:00Z ~ 2026-12-29T10:00:00Z；且同一话题的帖子时间不得早于该话题事实的报道时间（见 §4 与简报）。
- `content`：去掉空白后 150–380 字符；中文 >= 110 字；按 `\n\n` 分段 2–4 段；不含 `@`、`作为 AI`；不包含外部链接（正文可写媒体名，不放 URL）。
- `title`：约 16–40 字；不含 `@`。
- `likes` 3–6；`views` 80–930；`shares` 0–20（均为整数）。
- 评论总数 2–5（顶级 + 回复）；至少 1 条顶级；每帖至少 1 位非作者的评论者。
- 必含热词必须在该频道至少一条帖子（标题或正文）中出现；可以自然多次出现。
- 不得重复已有第一阶段的 42 条帖子标题/正文；不得写真实账号名（MistalCry、wuli123、wuli233/雾黎）或冒充真实人物。

## 6. 写作提示与风格示例（来自第一阶段）

- 好标题：`AI 法草案首次审议：6 章 81 条，开发者最关心哪一条？`、`VRChat 同时在线近 9 万：你还在 VR 里跨年吗？`、`M Stand 被方源资本收购：35 元一杯的精品咖啡你还愿意买单吗？`
- 好正文：开头一句「看到/刷到 + 媒体 + 日期 + 事实」，中段写「我」的具体体验或疑问，结尾抛一个具体问题。
- 避免：标题党、官方通稿口吻、堆砌数字、空泛鸡汤、没有事实的纯情绪。
- 评论示例：`我看了，画面比想象中稳，但个别选角还在适应。` / `同感，最好有配套的指引和模板，不然小团队只能自己猜。` / `投剧集一票加一，魔兽的人物太多了。`
