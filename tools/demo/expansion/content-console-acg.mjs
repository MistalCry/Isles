/**
 * 第二阶段扩展内容：console（主机与大作）10 条 + acg（二次元放映厅）10 条。
 *
 * 事实来源：tools/demo/expansion/research-brief.md
 *   - §3.1–3.7 主机 / 独立游戏 / 行业（gta6-55-percent、gta6-november-charts、
 *     ny-game-awards-2027、steam-machine-love、xbox-skydance-halo-warcraft、
 *     genai-game-dev-debate、danganronpa-2x2-leak）
 *   - §4.1–4.4、4.7–4.9 二次元 / 动画 / 影视（boonie-bears-we-2027、
 *     house-of-the-dragon-piracy-2026、harry-potter-hbo-premiere、
 *     cctv-spring-festival-2027-venues、acg-kaguya-vrchat、acg-miku-yozora、
 *     acg-danganronpa-2x2-leak）
 *   - §2.3 VRChat × Cosmic Princess Kaguya!、§2.4 初音未来 YOZORA PROGRAM（跨频道共用事实）
 * 字段与校验：CONTENT-SPEC.md；话题 slug、作者、板块、时间下限：CONTENT-ASSIGNMENT.md §3、§4。
 *
 * 口径备注：
 *   - GTA 6 的五套数据口径不同（Open World 样本追踪 22,585 人 / 30 款游戏、ONS 英国零售、
 *     Circana 美国支出、Newzoo 六国主机榜、Ampere 迁移），帖中分别标注、不合并、不外推全量玩家。
 *   - NYGA 原文颁奖礼年份写作 2026，与 2027 届矛盾，帖中注明疑为笔误。
 *   - Xbox Wire（2027-07-23 续集）与 GI（称此前已交付两部 Minecraft 电影）说法冲突，帖中并列。
 *   - Paradox「强制使用 / 绩效挂钩」来自 Vertical Slice 与匿名员工，官方只承认部分措辞语气不当。
 *   - Danganronpa 只写公司声明与 Kodaka 回应，不描述任何泄露内容。
 *   - 《熊出没·我们》剧情来自定档预告，非成片；盗版榜为 BitTorrent 流量采样估算。
 *   - Variety 的哈利·波特稿仅抓到导语；2,880 万 / 38.5% / +110% 来自既有资料，帖中已注明。
 * 所有作者与评论者均为 personas.mjs 中的虚构用户，不冒充真实人物。
 */

export const POSTS = [
  // ───────────────────────── console 10 ─────────────────────────
  {
    key: 'con1', channel: 'console', board: '主机游戏', author: 'pad_zhou', topic: 'gta6-55-percent', pinned: true,
    title: 'GTA 6 三周后还占 55% 时长：这次我先把样本口径看完了',
    createdAt: '2026-12-18T15:10:00Z', views: 880, shares: 14, likes: 6,
    content: '看到 GamesIndustry.biz 12 月 18 日的报道，游戏咨询公司 Open World 追踪了 22,585 名有发售前游玩记录的 GTA 6 玩家、30 款游戏（11 月 18 日到 12 月 8 日）：发售三周后，GTA 6 仍占这批玩家总游戏时长的 55%，整体游戏时长比发售前少了 39%。\n\n先说口径：这是 Open World 的样本追踪，不是全量玩家。但「整体时长下降」还是让我放下手柄想了会儿——竞品平均只收复约四分之一流失玩家和 44% 的发售前时长，30 款游戏里 26 款在第二、三周时长回升，可中位游戏仍只有发售前的 42%。被挤掉的不只是别的游戏，还有玩游戏本身的时间。\n\nOpen World 研究与数据分析执行副总裁 Kerri Norton 说，很多人先把时间还给了「非游戏日常」，还建议发行商给玩家一个「今晚不想错过」的理由。你打完一款大作之后，是立刻开下一款，还是先歇一阵？',
    comments: [
      { by: 'he_yu', text: '22,585 人、30 款游戏，样本写得挺清楚，至少不是拍脑袋。', replies: [{ by: 'pad_zhou', text: '对，所以我第一段就把口径摆出来了。', to: 'he_yu' }] },
      { by: 'award_tang', text: '中位游戏只剩 42%，这个数比 55% 更扎心。' },
      { by: 'mu_zi', text: '我打完主线也是先歇了一周，非游戏日常真实存在。' },
    ],
  },
  {
    key: 'con2', channel: 'console', board: '行业观察', author: 'he_yu', topic: 'gta6-55-percent', pinned: false,
    title: 'R6 收复 99%、CoD 只有 25%：大作虹吸之后谁把玩家留住了',
    createdAt: '2026-12-19T06:40:00Z', views: 540, shares: 6, likes: 5,
    content: '接着 GI 12 月 18 日那篇 Open World 的追踪往下看，最让我意外的是各款游戏收复失地的差距：Rainbow Six Siege 几乎把时长全拿回来了（99%），周活约为发售前的三分之二，人均时长还多了 50%；Fortnite 靠迷你赛季 Treasure Hunters 赢回约 46% 的流失玩家，但随后周末日活只有 12 月 5 日决赛日的一半；Call of Duty 只收复了 25% 的发售前时长，The Division 2 是 30%。\n\n同一批样本里，30 款游戏有 26 款在第二、三周时长回升，可中位游戏仍只有发售前的 42%。我做硬件评测这几年，越来越觉得「谁在抢时间」是个伪问题，真问题是玩家愿不愿意为它重新打开设备。R6 的朋友喊我回去，靠的不是新赛季，是那几个人还在线。\n\n样本还是那 22,585 名 GTA 6 玩家的追踪数据，不能外推到所有人。你最近被哪款游戏「喊回去」过？',
    comments: [
      { by: 'indie_mao', text: '中位游戏 42% 这个数，做独立游戏的看着心口一紧。' },
      { by: 'zhou_yuan', text: 'R6 人均时长多 50%，会不会是回去的人更核心了？', replies: [{ by: 'he_yu', text: '我也这么猜，不过样本里没拆得这么细。', to: 'zhou_yuan' }] },
      { by: 'xiao_bei', text: 'CoD 才 25%，新赛季是不是还没开？' },
    ],
  },
  {
    key: 'con3', channel: 'console', board: '行业观察', author: 'award_tang', topic: 'gta6-november-charts', pinned: false,
    title: '三份 11 月成绩单别混着读：ONS、Circana、Newzoo 各算各的',
    createdAt: '2026-12-18T16:30:00Z', views: 430, shares: 5, likes: 5,
    content: '这两天连着刷到三份 11 月数据，乍看都在夸 GTA 6，其实根本不能加在一起读。英国 ONS 说的是 11 月零售销售量环比 +0.3%，媒体把原因归到 GTA 6、《塞尔达传说：时之笛》重制版和黑五折扣上，ONS 高级统计师 Hannah Finselbach 提到二手店、电脑店和玩具店反馈游戏与主机卖得好；顺带一提，GI 同一篇里「零售价格指数」和「销售量」两种措辞并不一致。\n\n美国这边是 Circana 的口径：11 月游戏支出同比 +31% 到 71.4 亿美元，创 11 月纪录；Newzoo 又是另一套，按美英德法西意六国的主机收入与月活来算，GTA 6 发售 12 天就登顶。一个说零售量、一个说支出、一个说六国主机榜，谁也不是「全球总成绩」。\n\n我做表格时最怕把这三列拼成一行。你们平时看销量新闻，会先找口径吗？',
    comments: [
      { by: 'pad_zhou', text: 'ONS 那个 0.3% 是环比，很多人会看成同比。' },
      { by: 'mu_zi', text: '我写稿时最怕这种三套数据，标题一合并就全乱。' },
      { by: 'he_yu', text: '美国 11 月 71.4 亿美元里，主机硬件那 11 亿也很猛。', replies: [{ by: 'award_tang', text: '对，但那是 Circana 的支出口径，和英国零售量不能相加。', to: 'he_yu' }] },
    ],
  },
  {
    key: 'con4', channel: 'console', board: '综合讨论', author: 'mu_zi', topic: 'gta6-november-charts', pinned: false,
    title: '主机硬件支出 +56%：11 月美国玩家到底把钱花哪了',
    createdAt: '2026-12-19T10:15:00Z', views: 360, shares: 3, likes: 4,
    content: 'Circana 的数据里，11 月美国主机硬件支出同比 +56% 到 11 亿美元，Xbox Series 涨了 207%，Switch 2 涨 82%，PS5 涨 26%，配件也 +22% 到 4.03 亿美元。看到这几个数，我第一反应不是「游戏业真好」，而是「原来大家都在这时候换机器」。\n\n我平时在 PC 上写代码也打游戏，GTA 6 出来那阵确实动过买主机的念头，最后没下手。真正让我意外的是《时之笛》重制版：11 月 5 日发售后就超过《Donkey Kong Bananza》，成了 Switch 2 最畅销的游戏，一台新主机的销量冠军居然是一款老游戏的重制。Newzoo 那边还提到，PC 收入第一是联动了《海贼王》之后的 Fortnite。\n\n当然这几套数字口径都不一样，不能混着算。你 11 月为游戏花的最大一笔钱是什么？主机、配件，还是那款游戏本身？',
    comments: [
      { by: 'pad_zhou', text: 'Xbox Series +207%，我身边两个朋友就是这波换的机。' },
      { by: 'he_yu', text: '内存涨价的大环境下，主机反而显得划算了。', replies: [{ by: 'mu_zi', text: '你这么一说我又想把购物车加回来了。', to: 'he_yu' }] },
      { by: 'award_tang', text: '《时之笛》重制版压过《Donkey Kong Bananza》拿 Switch 2 第一，挺说明问题。' },
    ],
  },
  {
    key: 'con5', channel: 'console', board: '主机游戏', author: 'award_tang', topic: 'ny-game-awards-2027', pinned: false,
    title: 'GTA 6 八提六类：NYGA 2027 提名里的惊喜和一处笔误',
    createdAt: '2026-12-16T11:20:00Z', views: 390, shares: 4, likes: 4,
    content: 'GamesIndustry.biz 12 月 16 日消息：GTA 6 在 New York Game Awards 2027 获 8 项提名、横跨 6 类——年度最佳游戏、最佳编剧、最佳世界、最佳音乐，主演 Dylan Rourke 与 Manni L. Perez 双提，配角 Bobby Moynihan、Stephen Root 也入围。\n\n这届新增最佳恐怖、最佳多人、最佳配角三个奖，Troy Baker 获 Andrew Yoon Legend Award；Nintendo 以 12 项提名（7 类、11 款游戏）成为提名最多的发行商，Control Resonant、Resident Evil Requiem、Big Walk、Mewgenics 各 3 项并入围 GOTY。\n\n细节：原文写第 16 届颁奖礼 1 月 19 日在曼哈顿 SVA Theatre 举行，年份却写成 2026，和「2027 颁奖礼」对不上，大概率是笔误。你最看好哪个奖？',
    comments: [
      { by: 'pad_zhou', text: '新增最佳多人游戏奖，明年这一项应该挺好看。' },
      { by: 'mu_zi', text: '颁奖礼写成 1 月 19 日，我还去查了下日历。' },
      { by: 'xiao_bei', text: 'Troy Baker 拿 Legend Award，这个没什么争议。', replies: [{ by: 'award_tang', text: '他拿的是 Andrew Yoon Legend Award，原文写得很清楚。', to: 'xiao_bei' }] },
    ],
  },
  {
    key: 'con6', channel: 'console', board: '主机游戏', author: 'mu_zi', topic: 'steam-machine-love', pinned: false,
    title: 'PC Gamer 作者说他超爱 Steam Machine：贵是真的，方便也是真的',
    createdAt: '2026-12-26T16:45:00Z', views: 520, shares: 8, likes: 5,
    content: 'PC Gamer 12 月 26 日有篇挺有意思的评论，作者 Joshua Wolens 自述年底「一时赌气」买了台 Steam Machine，说这就是他想要的全部游戏硬件。他也没回避价格：因为内存危机，这台机器贵得离谱；PC Gamer 另一篇评测只给了 62%。\n\n真正打动我的是他列的使用场景：拿起 Steam Controller 就唤醒电视、主机和上次的游戏，睡眠时后台继续下载，不用折腾 Windows 的登录和 HDR。更关键的是 mod 自由——他靠 mod 恢复了 GTA Vice City 被删的电台，用 TSLRCM 补 KOTOR 2 的删减内容，用 OpenMW 跑 Morrowind，还能自己把画质调到 60 帧。他说自己接受 1440p 中画质，方便比 4K 和光追重要。\n\n我平时在 PC 上折腾环境，看完竟然有点心动。你们愿意为这种「主机式便利」付多少溢价？',
    comments: [
      { by: 'pad_zhou', text: '62% 的评测分和「我爱它」并存，这就是 Steam Machine 现在最真实的状态。' },
      { by: 'he_yu', text: '内存危机把整机价格抬上去，DIY 党也跟着遭殃。', replies: [{ by: 'mu_zi', text: '所以作者才说希望 Valve 顶住，别放弃硬件。', to: 'he_yu' }] },
      { by: 'zhou_yuan', text: '主机式睡眠下载确实香，我桌面上永远有没关的更新。' },
    ],
  },
  {
    key: 'con7', channel: 'console', board: '主机游戏', author: 'zhou_yuan', topic: 'xbox-skydance-halo-warcraft', pinned: false,
    title: '光环长片、魔兽剧集、Minecraft 续集：Xbox 把上映表排到了 2028',
    createdAt: '2026-12-19T14:10:00Z', views: 470, shares: 6, likes: 5,
    content: 'Xbox 12 月 18 日在官方博客宣布扩大与 Skydance 的合作，署名的是 Xbox XP 总裁 Kayleen Walters（GI 说她是前 Mojang 负责人），这是 10 月成立的 Xbox XP 的首份公告：光环将开发首部剧情长片，魔兽将开发电视剧集，由 Kilter Films 的乔纳森·诺兰、丽莎·乔伊、雅典娜·威克姆执行制片。\n\n我更想聊排期：A Minecraft Movie Squared 定在 2027 年 7 月 23 日，首部使命召唤电影由 Peter Berg 执导、和 Taylor Sheridan 共同编剧，2028 年 6 月 30 日上映；公告还提到使命召唤系列终身收入超过 400 亿美元。光环和魔兽这两个新项目反而都没公布上映或播出窗口。\n\n有一处口径打架：GI 说双方此前已交付两部 Minecraft 电影，Xbox Wire 却把续集排在 2027 年 7 月 23 日，说法对不上。你会先等哪一部？',
    comments: [
      { by: 'pad_zhou', text: '光环长片只要别拍成特效流水线，我愿意再信一次。' },
      { by: 'indie_mao', text: '排期都排到 2028 了，游戏改编是真成流水线了。', replies: [{ by: 'zhou_yuan', text: '流水线未必是坏事，至少项目不再停在 PPT 上。', to: 'indie_mao' }] },
      { by: 'award_tang', text: '所以到底是几部 Minecraft 电影？GI 和 Xbox Wire 说法不一样。', replies: [{ by: 'zhou_yuan', text: '我以 Xbox Wire 的官方日期为准，别的先存疑。', to: 'award_tang' }] },
    ],
  },
  {
    key: 'con8', channel: 'console', board: '独立游戏', author: 'indie_mao', topic: 'genai-game-dev-debate', pinned: false,
    title: 'Paradox 被曝要求「必须用 AI」：官方只承认部分措辞不当',
    createdAt: '2026-12-19T09:30:00Z', views: 610, shares: 9, likes: 6,
    content: 'GI 12 月 18 日报道，Paradox 的新 AI 政策被 Vertical Slice 曝了出来：一份内部 town hall 演示里写着「mandatory use」，还说「refusing has consequences」，员工得随时说明自己的工作哪里用了 AI、哪里没用。报道引用的措辞挺硬：「我们不再接受的事：选择退出、拖着等它过去、盼着 AI 消失、选择不学这项技能。」\n\n不过要把口径分清：这些细节来自 Vertical Slice 看到的演示和匿名员工，有员工说 AI 使用被算进了绩效；Paradox 发言人只承认「演示中部分措辞和语气不必要地强硬」，强调过去一年是一系列自愿参加的 town hall，团队有灵活度和自由，但公司确实希望员工去用 AI、并且有规划。\n\n我自己一个人做游戏，工具能省时间当然好，但被要求「必须用」又是另一回事。你们觉得公司该不该把 AI 使用写进考核？',
    comments: [
      { by: 'vr_dan', text: '「拒绝是有后果的」这句听着真不舒服，哪怕只是演示稿。' },
      { by: 'zhou_yuan', text: '如果绩效真跟 AI 使用挂钩，那和强制也没差多少了。', replies: [{ by: 'indie_mao', text: '但绩效这条是匿名员工的说法，官方没认，得留个问号。', to: 'zhou_yuan' }] },
      { by: 'pad_zhou', text: '做游戏的公司让员工用 AI，我好奇最后做出来的东西谁署名。' },
    ],
  },
  {
    key: 'con9', channel: 'console', board: '行业观察', author: 'vr_dan', topic: 'genai-game-dev-debate', pinned: false,
    title: 'Bleszinski 说大家都在用 AI，Tabletop Simulator 承认只用在代码上',
    createdAt: '2026-12-29T00:05:00Z', views: 450, shares: 5, likes: 4,
    content: '年末补完两条 AI 行业新闻，放一起看有意思。一条是 GI 12 月 21 日的报道：《战争机器》创作者 Cliff Bleszinski 在 Indie Game Joe 播客里说，绝大多数开发者在以某种方式用 AI，只是没人愿意承认；他自己短期内不会碰，还建议用「AI-assisted」这个词，并提到《光与影：33 号远征队》早期用生成式 AI 做墙上占位海报，结果立刻成了「红字」。\n\n另一条是 PC Gamer 12 月 28 日：Tabletop Simulator 的 Berserk Games 发声明承认用了 AI 辅助编程——写代码、自动化测试、查 bug，因为 Unity 在淘汰旧系统，AI 工具对重写旧系统特别有用；但否认新 logo 和任何美术、模型、贴图、图标由生成式 AI 制作。报道说 Valve 的披露规则只管玩家可见的 AI 资产，不管代码。\n\n我好奇边界：代码用了 AI 要不要在商店页写清楚？你们会因此改评价吗？',
    comments: [
      { by: 'indie_mao', text: 'Bleszinski 说没人愿意承认，可我身边用的人天天在群里晒。' },
      { by: 'award_tang', text: 'Tabletop Simulator 只认代码不认美术，可玩家现在对「AI 参与」这几个字本身就很敏感。', replies: [{ by: 'vr_dan', text: '对，Valve 的规则不要求披露代码，这才是争议的根。', to: 'award_tang' }] },
      { by: 'mu_zi', text: '2.0 的 mod 问题和 AI 有没有关系还没定论，但道歉大家是等到了。' },
    ],
  },
  {
    key: 'con10', channel: 'console', board: '综合讨论', author: 'xiao_bei', topic: 'danganronpa-2x2-leak', pinned: false,
    title: 'Danganronpa 2x2 片段外流，Spike Chunsoft 说要「采取坚决行动」',
    createdAt: '2026-12-26T20:10:00Z', views: 500, shares: 7, likes: 5,
    content: 'PC Gamer 12 月 26 日报道，Spike Chunsoft 当天在 X 发声明：网上正在传播大量据称通过未经授权手段获得的 Danganronpa 2x2 画面和视频。公司呼吁粉丝不要观看或转发，说一旦发现侵权会采取「坚决行动」，包括要求平台下架；对特别严重或恶意的违规，会通过适当法律程序申请披露上传者信息，并追究进一步法律责任。声明还向因此担心的玩家致歉。\n\n系列创作者 Kazutaka Kodaka 也转发了声明，照例开了个玩笑：让大家把不当行为报告给 Spike Chunsoft，说参与其中的人会因他的「诅咒之术」招来不幸。报道介绍这是《Danganronpa 2: Goodbye Despair》的重制版，会加入 alternate story mode 和更大的 3D 地图。\n\n我这边不会去搜泄露内容，只想知道：悬疑游戏碰上提前外流，你觉得该先求删还是直接追责？',
    comments: [
      { by: 'indie_mao', text: '不描述内容、只转官方声明，这个处理我点个赞。' },
      { by: 'zhou_yuan', text: 'Kodaka 那个「诅咒之术」的玩笑，放在这种声明后面居然不违和。' },
      { by: 'award_tang', text: '悬疑游戏最怕提前被拆穿，重制版还加了新剧情，保密更难。', replies: [{ by: 'xiao_bei', text: '所以官方才急着请平台下架吧。', to: 'award_tang' }] },
    ],
  },

  // ───────────────────────── acg 10 ─────────────────────────
  {
    key: 'acg1', channel: 'acg', board: '新番与动画', author: 'anime_su', topic: 'acg-kaguya-vrchat', pinned: true,
    title: 'Cosmic Princess Kaguya! 角色进 VRChat 开唱，电影也做售后了',
    createdAt: '2026-12-24T02:30:00Z', views: 860, shares: 15, likes: 6,
    content: 'VRChat 官方 12 月 23 日发公告：动画电影《Cosmic Princess Kaguya!》的角色要在 12 月 26 日 12:00 UTC（日本时间 21:00）开一场演出，属于电影世界观里的「Tsukuyomi Kansha-sai: Mecha-Uma Pancake Party」感恩节活动。Kaguya、Iroha、Yachiyo 会在 Tsukuyomi 世界的 live stage 表演，电影里的对手组合 Black onyX 作为特别嘉宾登场。\n\n每季都写评语的我，对这场联动很买账：电影里 Tsukuyomi 本来就是线上虚拟空间，搬到 VRChat 里居然一点不违和。演出前还能逛世界，有 Yachiyo 教操作、同人画展和休息座位；全平台可看、不用 VR，中途加入离开都行，但官方要求用从原作者处获得授权的 avatar。\n\n没公布时长、曲目和重播，我打算早点去占位。你会为了这场演出去补电影吗？',
    comments: [
      { by: 'manga_he', text: '电影里的虚拟空间搬进 VRChat，这设定居然对上了。', replies: [{ by: 'anime_su', text: '对，所以我才说这波联动不违和。', to: 'manga_he' }] },
      { by: 'cosplay_qiu', text: '授权 avatar 这条我得去翻翻，别到时候穿错了。' },
      { by: 'chen_mo', text: '没公布曲目和时长，我反而有点好奇会唱什么。' },
    ],
  },
  {
    key: 'acg2', channel: 'acg', board: 'Cos 与周边', author: 'cosplay_qiu', topic: 'acg-kaguya-vrchat', pinned: false,
    title: 'Cosmic Princess Kaguya! 的 VRChat 演出，让我想重新练 cos 了',
    createdAt: '2026-12-27T11:05:00Z', views: 560, shares: 7, likes: 5,
    content: '26 号晚上 8 点（12:00 UTC）那场，我提前进了 Tsukuyomi 世界，等着看 Cosmic Princess Kaguya! 的 live。Kaguya、Iroha、Yachiyo 在 live stage 上唱，Black onyX 一出场，现场气氛直接拉满；演出中途进进出出都行，对只有手机的我来说太友好了。\n\n让我印象最深的其实是演出前的安排：Yachiyo 教大家怎么操作 VRChat，旁边有同人画展和休息座位，像把电影里的「感谢祭」真的搬进了虚拟空间。官方要求使用从原作者那里获得授权的 avatar，也说了会请走骚扰表演者或观众的人——作为出 cos 的人，我特别理解这种对角色和创作者的尊重。\n\n散场后没等到重播通知，有点意犹未尽。如果 Kaguya 出官方授权的周边或 cos 向设定集，你们会冲吗？',
    comments: [
      { by: 'anime_su', text: '同人画展和休息座位，这种细节比舞台本身还打动我。', replies: [{ by: 'cosplay_qiu', text: '我也是，逛展比看演出还早进去半小时。', to: 'anime_su' }] },
      { by: 'avatar_yu', text: '特效加载看设备和网络，这句话太真实了，我手机估计得卡。' },
      { by: 'a_qi', text: 'Black onyX 一出场，气氛确实不一样。' },
    ],
  },
  {
    key: 'acg3', channel: 'acg', board: 'Cos 与周边', author: 'cosplay_qiu', topic: 'acg-miku-yozora', pinned: false,
    title: '初音未来 YOZORA PROGRAM 明天收官：4 首歌，我准备蹲晚上 9 点那场',
    createdAt: '2026-12-18T13:30:00Z', views: 480, shares: 6, likes: 5,
    content: '差点错过：初音未来在 VRChat 的 YOZORA PROGRAM 免费演出，12 月 19 日还有最后三场——0:00、5:00、13:00 UTC，换算成北京时间是早上 8 点、下午 1 点和晚上 9 点。官方说所有场次内容一样，错过一场还能看另一场，但活动世界只开到 12 月 20 日。\n\n公告列了 4 首歌：emon(Tes.) 的《Bloom Out》、Camellia 的《Stardust Roller Coaster》、marasy 的《Milkomeda》和 Kurousa-P 的《Senbonzakura》，分别是 2026、2025、2024、2023 年的版本。不用买票、不用 VR，PC、Quest 和手机都能看。商店也开到 20 号，Hatsune Miku (Mikudayo) Companion 这次回归了。\n\n我打算蹲晚上 9 点那场，白天还得上班。你准备冲哪一场？',
    comments: [
      { by: 'tang_tang', text: '晚上 9 点那场我也在，说不定能碰上。', replies: [{ by: 'cosplay_qiu', text: '那我到时候在世界里举个手。', to: 'tang_tang' }] },
      { by: 'manga_he', text: '《Senbonzakura》排在里面，我必须去听。' },
      { by: 'avatar_yu', text: '手机也能看这点太好了，不用为一场演出买头显。' },
    ],
  },
  {
    key: 'acg4', channel: 'acg', board: '综合讨论', author: 'manga_he', topic: 'acg-miku-yozora', pinned: false,
    title: '初音未来为什么能红这么多年？看完 YOZORA PROGRAM 最后一场有点感慨',
    createdAt: '2026-12-19T16:30:00Z', views: 520, shares: 5, likes: 5,
    content: '晚上 9 点（13:00 UTC）那场初音未来 YOZORA PROGRAM，我提前十分钟才摸进世界，好在手机也能看。4 首歌里，《Senbonzakura》前奏一响我就起鸡皮疙瘩，那是 2023 年 Naoki Saito 版；《Milkomeda》《Stardust Roller Coaster》《Bloom Out》分别用了 2024、2025、2026 年的版本，像把不同年份的初音排成了一条时间线。\n\n演出结束世界还开着，开到 12 月 20 日，商店里的 Hatsune Miku (Mikudayo) Companion 也卖到那天。我看漫画和轻小说这么多年，看着一个虚拟歌姬的曲目从 2023 年的版本一路排到 2026 年的版本，突然理解了「长红」是什么意思：她不是某个作品的角色，而是很多人一起养出来的声音。\n\n免费演出加卖周边，你们觉得这套模式能让虚拟演唱会一直办下去吗？',
    comments: [
      { by: 'anime_su', text: '把四个年份的版本排成时间线，这个说法有点戳我。', replies: [{ by: 'manga_he', text: '我就是被这条时间线击中，才想写点什么。', to: 'anime_su' }] },
      { by: 'zhou_yuan', text: '免费演出加卖周边，线下演唱会早就这么干了，只是搬到了线上。' },
      { by: 'tang_tang', text: 'Mikudayo Companion 回归，周边党表示钱包有点危险。' },
    ],
  },
  {
    key: 'acg5', channel: 'acg', board: '漫画与轻小说', author: 'manga_he', topic: 'acg-danganronpa-2x2-leak', pinned: false,
    title: 'Danganronpa 2x2 画面外流：官方喊话别转，Kodaka 转发开了个玩笑',
    createdAt: '2026-12-26T21:15:00Z', views: 590, shares: 8, likes: 5,
    content: '12 月 26 日，Spike Chunsoft 在 X 发声明：网上正在传播大量据称以未经授权方式获得的 Danganronpa 2x2 画面和视频。公司请粉丝不要观看或转发，说发现侵权会采取「坚决行动」，包括要求平台下架；对特别严重或恶意的违规，会走适当法律程序申请披露上传者信息，并追究进一步法律责任。声明里那句「我们不会容忍破坏那些热切期待本作的人们期待的行为」我读了两遍。\n\n系列创作者 Kazutaka Kodaka 转发了声明，照旧用玩笑口气说：有不当行为请报告给 Spike Chunsoft，参与的人会因他的「诅咒之术」招来不幸。PC Gamer 介绍，本作是《Danganronpa 2: Goodbye Despair》的重制版，会加入 alternate story mode 和更大的 3D 地图，这些是去年就公布过的。\n\n我不打算去搜任何泄露片段。作为读者，你们觉得这次官方的处理够硬吗？',
    comments: [
      { by: 'chen_mo', text: '只转声明不碰泄露内容，这样聊才对。', replies: [{ by: 'manga_he', text: '对，好奇归好奇，转发就是帮倒忙。', to: 'chen_mo' }] },
      { by: 'a_qi', text: '「诅咒之术」这个梗一出，气氛都没那么紧张了。' },
      { by: 'anime_su', text: '重制版还带 alternate story mode，本来是给老玩家的惊喜。' },
    ],
  },
  {
    key: 'acg6', channel: 'acg', board: '综合讨论', author: 'chen_mo', topic: 'acg-danganronpa-2x2-leak', pinned: false,
    title: '悬疑游戏最怕被剧透：重制版加新剧情，保密难度是不是更大了',
    createdAt: '2026-12-27T09:40:00Z', views: 410, shares: 4, likes: 4,
    content: '看到 Danganronpa 2x2 片段外流的消息，Spike Chunsoft 说会采取「坚决行动」、严重情况走法律程序，Kazutaka Kodaka 也转发玩了个「诅咒之术」的梗。PC Gamer 说这是《Danganronpa 2: Goodbye Despair》的重制版，带 alternate story mode 和更大的 3D 地图。\n\n作为看片爱写长评的人，我特别能理解悬疑游戏对剧透的敏感：重制版加新剧情，本来是为了让老玩家也有得猜，可一旦片段提前流出去，讨论区就没法逛了，最亏的是那些想干干净净体验一遍的人。另一方面，我也有点替官方捏把汗——追责声明发得再硬，也挡不住截图已经传开的事实。\n\n你们遇到提前流出的片段，会主动拉黑关键词，还是干脆躲开社区几天？',
    comments: [
      { by: 'manga_he', text: '重制版加新剧情是诚意，可保密期一漏就变成双刃剑。', replies: [{ by: 'chen_mo', text: '是，老玩家想要惊喜，传播的人只图快。', to: 'manga_he' }] },
      { by: 'a_qi', text: '我一般直接关掉社区三天，比拉黑关键词还省事。' },
      { by: 'zhou_yuan', text: '悬疑游戏发售后靠口碑，提前外流最伤的是首发那周。' },
    ],
  },
  {
    key: 'acg7', channel: 'acg', board: '新番与动画', author: 'anime_su', topic: 'boonie-bears-we-2027', pinned: false,
    title: '《熊出没·我们》定档大年初一：熊大去当顶流歌手了，这设定你敢信',
    createdAt: '2026-12-29T08:40:00Z', views: 640, shares: 11, likes: 6,
    content: 'IT之家 12 月 29 日报道，《熊出没·我们》发布定档预告和海报，定档 2027 年 2 月 6 日大年初一上映，这是系列第 13 部新春电影。导演瞿才佳、马康杰，编剧蒋琳、刘圳杰、徐芸、李雅娴，配音张秉君、张伟、谭笑。\n\n真正让我坐直的是预告里的设定：熊二醒来被告知熊大已经离开十年，可他的记忆和现实对不上；熊大离开狗熊岭这十年成了顶流歌手，站上摇滚演唱会的舞台，还解锁了别的新身份；光头强当了大老板，毛毛性格更张狂，新角色吉拉以赫爻族族长的身份登场，帮熊二找熊大。预告里还有秋日森林、强哥大酒楼这些新场景，海报上写着「一直在一起，一直是我们」。\n\n当然这些都是预告信息，成片怎样还不好说。第 13 部了，你还会去电影院看吗？',
    comments: [
      { by: 'manga_he', text: '熊大当顶流歌手、光头强当老板，这组合我确实没想到。', replies: [{ by: 'anime_su', text: '预告里还有强哥大酒楼，我看到时笑出声。', to: 'manga_he' }] },
      { by: 'a_qi', text: '大年初一带家里人去看，基本是固定节目了。' },
      { by: 'tang_tang', text: '海报那句「一直在一起，一直是我们」，配着新角色吉拉有点感慨。' },
    ],
  },
  {
    key: 'acg8', channel: 'acg', board: '综合讨论', author: 'chen_mo', topic: 'house-of-the-dragon-piracy-2026', pinned: false,
    title: '《龙之家族》S3 登顶 2026 盗版榜：统计方法变了，还能和前几年比吗',
    createdAt: '2026-12-29T09:35:00Z', views: 610, shares: 10, likes: 5,
    content: 'IT之家 12 月 29 日援引 TorrentFreak 年度报告：2026 年 BitTorrent 盗版下载量最高的电视剧是 HBO《龙之家族》第三季，第二是 Prime Video 的《辐射》第二季，第三是 HBO 的《七王国的骑士》。这已经是《龙之家族》继 2022、2024 年之后第三次登顶。\n\n我注意到一个容易被忽略的细节：今年统计方法改了，不再单纯比单集下载量，而是算新一季首播后 60 天内的总下载量，说是为了兼顾周更和整季上线两种排播。再加上榜单本身基于 BitTorrent 流量采样估算，盗版网站流媒体还没算进去，跨年比较真得谨慎。名单里 Netflix 没有剧进前十，Paramount+ 和 Prime Video 各 3 部。\n\n我很好奇，大家觉得盗版榜到底能不能代表一部剧的热度？',
    comments: [
      { by: 'tang_tang', text: 'Netflix 一部都没进前十，这个结果比第一名还让我意外。', replies: [{ by: 'chen_mo', text: '我猜是排播方式不同，整季上线和 60 天总下载量不一定对得上。', to: 'tang_tang' }] },
      { by: 'a_qi', text: '统计方法一改，和 2022、2024 那两次登顶就不好直接比了。' },
      { by: 'zhou_yuan', text: 'HBO 总在榜上，是不是更新节奏太吊人胃口。' },
    ],
  },
  {
    key: 'acg9', channel: 'acg', board: '综合讨论', author: 'tang_tang', topic: 'cctv-spring-festival-2027-venues', pinned: false,
    title: '2027 春晚分会场官宣：太原、南昌、广州、敦煌，四个城市你押哪个',
    createdAt: '2026-12-29T09:05:00Z', views: 720, shares: 12, likes: 6,
    content: '12 月 29 日总台官宣了 2027 春晚的分会场：山西太原、江西南昌、广东广州、甘肃敦煌。2027 年是羊年，主题定为「绵绵吉祥 喜气洋洋」，主标识叫「绵绵吉祥纹」，取羊角扶摇之姿，三只羊角纹样环环相接，呼应「三阳开泰」。\n\n我每年除夕都开着电视当背景音，但今年对主标识特别感兴趣——羊角这个元素既点题又讨口彩，做周边应该挺好看。四个分会场里，敦煌和太原我都没去过，广州和南昌倒是吃过美食，要是舞台能带出各自的地域味道，今年就值得守着看。不过节目单、主持人和艺人阵容目前都还没公布，想提前押宝也没处押。\n\n四个城市里你去过哪个？最期待哪个分会场的节目？',
    comments: [
      { by: 'anime_su', text: '敦煌分会场，画面想想就好看，希望别只是外景连线。' },
      { by: 'zhou_yuan', text: '「绵绵吉祥纹」三只羊角环环相接，这个设计确实有点巧。', replies: [{ by: 'tang_tang', text: '三阳开泰的梗用得很稳，周边可以期待一下。', to: 'zhou_yuan' }] },
      { by: 'a_qi', text: '节目单都还没出，我先把四个城市的美食列了个清单。' },
    ],
  },
  {
    key: 'acg10', channel: 'acg', board: '综合讨论', author: 'a_qi', topic: 'harry-potter-hbo-premiere', pinned: false,
    title: '新版《哈利·波特》4680 万创纪录：Ellison 发文祝贺，我先去查了口径',
    createdAt: '2026-12-29T02:40:00Z', views: 760, shares: 13, likes: 6,
    content: 'Variety 12 月 28 日报道，HBO 新版《哈利·波特》（Philosopher’s Stone）圣诞日首播，前三天跨平台全球观众 4,680 万，创 HBO 与 HBO Max 纪录；导语还说 HBO 宣称「前所未有的订阅拉新」，到那里就断了。随后 Skydance 董事长兼 CEO David Ellison 发文祝贺 HBO 和 HBO Max 团队，称这是他们历史上最大的剧集首播，是对 J.K. 罗琳想象力的见证。\n\n不过对了下之前公开资料的口径：这 4,680 万是 Nielsen 对 HBO 有线频道的测量，加上 Skydance 对 HBO Max 播放量的统计合并出来的；同一份资料里还有比《龙之家族》首播 2,880 万高 38.5%、原版电影在 HBO Max 观看量环比 +110% 这两个数。Variety 的正文我只看到导语，所以这几个数先当既有资料看。\n\n你们会因为一部剧，回头去重看老电影吗？',
    comments: [
      { by: 'chen_mo', text: 'Variety 只给到导语，你还能把口径拆清楚，不容易。', replies: [{ by: 'a_qi', text: '不拆清楚我怕又有人把 4,680 万当成看电视的人数。', to: 'chen_mo' }] },
      { by: 'tang_tang', text: 'Ellison 那句「对想象力的见证」，听着像在给整个 IP 站台。' },
      { by: 'zhou_yuan', text: '圣诞日首播，前三天正好横跨假期，这个时间点选得真准。', replies: [{ by: 'a_qi', text: '所以跨平台加假期，数字好看不奇怪。', to: 'zhou_yuan' }] },
    ],
  },
];
