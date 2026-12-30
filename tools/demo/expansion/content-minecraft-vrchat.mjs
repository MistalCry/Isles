/**
 * 第二阶段扩展内容：minecraft（方块与红石）+ vrchat（VRChat 夜航站）频道，共 20 条帖子。
 *
 * 事实来源（仅转述，不编造）：
 * - tools/demo/expansion/research-brief.md 的「一、Minecraft」（1.1–1.5）与「二、VRChat」（2.1–2.6），
 *   均按 2026-12-29 抓取结果整理；数字、人名、日期、时区与口径以简报为准。
 * - 分配表：tools/demo/expansion/CONTENT-ASSIGNMENT.md §1 minecraft、§2 vrchat（话题 slug、作者、板块、最早时间）。
 * - 成员/板块/owner：tools/demo/expansion/personas.mjs 的 NEW_CHANNELS。
 * - 写作风格参考 tools/demo/content.mjs 第一阶段帖子（未复用其标题与正文）。
 *
 * 口径提醒（正文中已自然注明）：
 * - Deep Freeze（12/8）与 Dungeons II 首个 DLC（12/1）为旧闻；官方文章很短，未给版本号/合成表/售价，正文不补写机制。
 * - Minecraft 新年特卖送礼截止：正文 12/31 10AM PT 与同页免责声明 10:00PM PT 冲突，mc9 已写明冲突并建议按早的算。
 * - Ampere 的 440 万/53%/230 万为分析机构估算、样本口径未披露，是「没回流」比例，不等于 Minecraft 流失 230 万玩家。
 * - VRChat 89,979 为 Steam 单平台同时在线（PC Gamer 12/27 引 SteamDB），不是全平台；2017 年 2 月发售。
 * - VRChat 2026.4.2 为 11/24 旧闻；AI 标注争议为 10 月底旧闻（PlayGround.ru 二手转述，10/30 经 Steam 新闻转载、10/28 公布调查结果）。
 * - Cosmic Princess Kaguya! 与初音未来 YOZORA PROGRAM 均只写公告已给出的内容，不补写曲目/时长/重播等未公布信息。
 *
 * 仅导出 POSTS；不 import 其他内容文件。
 */
export const POSTS = [
  // ───────────────────────── minecraft（10 条） ─────────────────────────
  {
    key: 'mc1',
    channel: 'minecraft',
    board: '生存与建筑',
    author: 'block_chen',
    topic: 'mc-deep-freeze',
    pinned: true,
    title: 'Deep Freeze 上线后，我的冬季开荒计划全改了',
    createdAt: '2026-12-16T11:30:00Z',
    views: 880,
    shares: 12,
    likes: 6,
    content:
      '12 月 8 日 Minecraft 官方发文，Deep Freeze 作为今年最后一个 game drop 免费上线 Bedrock 与 Java 版。官方写得很克制：用冰球击退 frostbite，用雪砖搭雪堡，还能找到冰晶，整个世界像被冰盖住了一样。\n\n我在自己的生存服里摸了一阵，最直观的变化是出门前得先想好退路：以前带火把就行，现在得盘算雪地里怎么周旋。官方没给版本号、合成表这些细节，只说还有很多冰冻内容，剩下的只能自己进去试。\n\n冬天本来就是开新档的季节，免费更新加雪地开荒，你们准备先搭雪堡，还是先去找冰晶？',
    comments: [
      {
        by: 'creeper_xiao',
        text: '我昨晚也开了个新档，雪地里找冰晶比想象中费劲，但真的好看。',
      },
      {
        by: 'redstone_li',
        text: '雪砖能不能做自动门？我第一反应就是这个。',
        replies: [
          { by: 'block_chen', text: '官方没细说，等你试完来帖子里汇报。', to: 'redstone_li' },
        ],
      },
    ],
  },
  {
    key: 'mc2',
    channel: 'minecraft',
    board: '生存与建筑',
    author: 'creeper_xiao',
    topic: 'mc-deep-freeze',
    pinned: false,
    title: 'Deep Freeze 生存第一课：冰球比剑好用，雪堡别贪大',
    createdAt: '2026-12-17T09:20:00Z',
    views: 520,
    shares: 4,
    likes: 5,
    content:
      '更新上线第二天我就扎进了雪地。Deep Freeze 里最实用的变化是冰球能击退 frostbite，我这种手残党终于不用每次都贴脸挥剑。官方没公布生物数值，我的体感是拉开距离、边退边扔最稳，这只是个人体验，不代表官方数据。\n\n雪砖搭雪堡也很有意思。我一开始贪大，结果材料不够，只围出一个能挤两个人的小窝，后来想通了：雪堡不是用来住的，是打不过时能躲一下的临时掩体。\n\n你们在 Minecraft 生存里是激进派还是苟活派？雪堡一般会搭多大？',
    comments: [
      {
        by: 'block_chen',
        text: '雪堡当掩体这个思路可以，我今晚就去改我那个四不像的冰屋。',
      },
      {
        by: 'mu_zi',
        text: '我连 frostbite 都没见到，光顾着铲雪了……',
        replies: [
          { by: 'creeper_xiao', text: '铲雪也是冬季生存的一部分，慢慢来。', to: 'mu_zi' },
        ],
      },
    ],
  },
  {
    key: 'mc3',
    channel: 'minecraft',
    board: '红石与模组',
    author: 'redstone_li',
    topic: 'mc-deep-freeze',
    pinned: false,
    title: '红石玩家看 Deep Freeze：冰球能不能接发射器？',
    createdAt: '2026-12-19T14:05:00Z',
    views: 310,
    shares: 2,
    likes: 4,
    content:
      'Deep Freeze 是 12 月 8 日随 Minecraft 免费上线的，官方文章只列了冰球、雪砖、雪堡和冰晶，完全没提红石交互。作为红石党，我第一反应不是去打怪，而是想拆解：冰球能不能装进发射器、雪砖能不能被活塞推动、雪堡能不能做成自动关门的陷阱。\n\n这些目前都还只是我的待测清单，官方没说过，我也不敢瞎下结论。每次加新方块，我都会先开创造模式试半天：先测碰撞和能不能推动，再想能不能接进线路。\n\n有没有已经上手试过的朋友？你们觉得哪个方向最值得先测？',
    comments: [
      {
        by: 'creeper_xiao',
        text: '等你测完出个结论，我生存里正缺一个防怪的自动门。',
      },
      {
        by: 'block_chen',
        text: '发射器这个思路我押一票，官方没写才更想自己试。',
        replies: [
          { by: 'redstone_li', text: '测完第一时间发帖，翻车也发。', to: 'block_chen' },
        ],
      },
    ],
  },
  {
    key: 'mc4',
    channel: 'minecraft',
    board: '综合讨论',
    author: 'mu_zi',
    topic: 'mc-snowball-showdown',
    pinned: false,
    title: '雪球大作战三队怎么选？选队就锁定，我是有点纠结',
    createdAt: '2026-12-22T09:15:00Z',
    views: 610,
    shares: 6,
    likes: 5,
    content:
      'Minecraft 官方 12 月 21 日公布了雪球大作战，活动 12 月 26 日到 1 月 2 日在 Bedrock 的冬季主题服务器开打。三支队伍是 Arctic Allays、Frosty Foxes 和 Frozen Frostbite，加入时选队并锁定，中途不能换。\n\n我看了下玩法：用 blasters 发射雪球，击碎黄色方块加 10 XP、红色三角加 25 XP、冰晶加 100 XP，等级上限 100，受伤多了还会丢一半技能点。可以按 EU、US 或 Asia 选区域，单人或组队都行，队长头顶有皇冠标记。\n\n官方页面顶部还挂着第二天的战况更新：Frosty Foxes 第一、Arctic Allays 第二，但没标时间，也不是最终结果。你们打算进哪队？是跟着朋友走，还是看颜色顺眼？',
    comments: [
      {
        by: 'he_yu',
        text: '我选 Frosty Foxes，狐狸看着就比 frostbite 顺眼。',
      },
      {
        by: 'xiao_bei',
        text: '选队锁定这点有点劝退，万一朋友选了别的队呢。',
        replies: [
          { by: 'mu_zi', text: '所以最好先拉群问清楚再点，别手快。', to: 'xiao_bei' },
        ],
      },
    ],
  },
  {
    key: 'mc5',
    channel: 'minecraft',
    board: '服务器与联机',
    author: 'he_yu',
    topic: 'mc-snowball-showdown',
    pinned: false,
    title: '雪球大作战奖励怎么拿？56 个 Icebreakers 和四款披风',
    createdAt: '2026-12-23T06:30:00Z',
    views: 470,
    shares: 5,
    likes: 5,
    content:
      '研究了一晚上 12 月 21 日的官方公告，雪球大作战的奖励比想象中多。完成 Daily Icebreakers 可以解锁三款队伍披风；个人把全部 56 个 icebreakers 做完，还能拿 Avalanche Cape；如果所在队伍总积分获胜且满足参与条件，再多一件 Champions Cape，四款披风就是这么来的。\n\n披风会自动发到参与时用的微软账号，用同一个账号登录 Java 版也能看到。看直播也有份：在开启 drops 的 Twitch 或 TikTok 观看合格的 Minecraft 直播累计满 15 分钟就能拿兑换码，官方说最多有 8 个观看任务奖励，要在 2027 年 3 月 31 日 23:59 PT 前兑换，数量有限。\n\n我这种上班族最关心每天得花多久，你们打算自己肝 56 个，还是挂直播拿保底？',
    comments: [
      {
        by: 'mu_zi',
        text: '56 个全做完才能拿 Avalanche，我这种摸鱼玩家估计只够三款队伍披风。',
      },
      {
        by: 'pad_zhou',
        text: 'Twitch 和 TikTok 都算吗？我还以为只有 Twitch。',
        replies: [
          {
            by: 'he_yu',
            text: '公告写的是开启 drops 的 Twitch 或 TikTok 都行，平台细节可能还得看各自页面。',
            to: 'pad_zhou',
          },
        ],
      },
    ],
  },
  {
    key: 'mc6',
    channel: 'minecraft',
    board: '综合讨论',
    author: 'xiao_bei',
    topic: 'mc-snowball-showdown',
    pinned: false,
    title: '雪球大作战开打第一天：路人队也能玩，但别乱冲',
    createdAt: '2026-12-27T15:10:00Z',
    views: 690,
    shares: 7,
    likes: 6,
    content:
      '活动 12 月 26 日一开，我就拉着朋友进了 Bedrock 的冬季服务器。选了 Asia 区域，第一把是路人队，队里有个头顶皇冠的队长，跟着他打黄色方块和红色三角，节奏一下就起来了。\n\n真实体验是别一上来就追着冰晶冲，先打小目标把等级和技能点攒起来，升级里的回血和雪球速度都很关键。我贪了一次，被围殴后直接掉了一半技能点，心疼半天。我选了 Arctic Allays，官方页面的战况更新里它暂时排第二，我们追得挺辛苦。\n\n雪球大作战还有几天，你们是单排还是组队？有没有遇到特别靠谱的队长？',
    comments: [
      {
        by: 'he_yu',
        text: '掉一半技能点太真实了，我第一把也是冲太猛。',
      },
      {
        by: 'mu_zi',
        text: '路人队队长戴皇冠这个设定挺可爱，至少知道跟谁走。',
        replies: [
          { by: 'xiao_bei', text: '对，跟着皇冠走基本不会迷路。', to: 'mu_zi' },
        ],
      },
    ],
  },
  {
    key: 'mc7',
    channel: 'minecraft',
    board: '综合讨论',
    author: 'pad_zhou',
    topic: 'mc-humblers-awaken',
    pinned: false,
    title: 'Minecraft Dungeons II 首个 DLC 上了，手柄党说点实话',
    createdAt: '2026-12-16T14:40:00Z',
    views: 380,
    shares: 3,
    likes: 4,
    content:
      'Minecraft Dungeons II 的首个 DLC「The Humblers Awaken」12 月 1 日就上线了，我拖到这周才腾出时间认真刷。故事发生在 the Sift 维度地下，官方说古老威胁苏醒，玩家要往没探索过的区域走，面对新的 mobs、区域和装备，顺便查清动乱的原因。\n\n用手柄玩下来，最让我上头的是 Brave Haven 的 Daily 和 Weekly trials：规则扭曲型 modifiers 加上更高难度，官方举的例子有巨型蜘蛛、持续 TNT 爆炸、灵魂弹。我打了一把每周试炼，被连续爆炸教做人，但确实比无脑推图有意思。\n\n官方没给 DLC 售价和流程时长，值不值我也说不好。你们是已经通关了，还是跟我一样在试炼里反复翻车？',
    comments: [
      {
        by: 'creeper_xiao',
        text: '连续 TNT 爆炸那个 modifier 听着就好玩，今晚去试试。',
      },
      {
        by: 'mu_zi',
        text: '我连本体都还没打完，DLC 先放进愿望单了。',
        replies: [
          { by: 'pad_zhou', text: '本体先通，DLC 又不会跑。', to: 'mu_zi' },
        ],
      },
    ],
  },
  {
    key: 'mc8',
    channel: 'minecraft',
    board: '综合讨论',
    author: 'creeper_xiao',
    topic: 'mc-humblers-awaken',
    pinned: false,
    title: 'ALWAYSFROSTY 别忘了兑：Dungeons II 免费披风月底截止',
    createdAt: '2026-12-18T10:25:00Z',
    views: 290,
    shares: 2,
    likes: 4,
    content:
      '给还没兑换的朋友提个醒：Minecraft Dungeons II 的免费 Snow Golem Cape 雪傀儡披风，要在 12 月 31 日前用兑换码 ALWAYSFROSTY 换，过期就没了。在 Dungeons II 里用关联的微软账号兑换，披风在 Dungeons II 和 Minecraft 里都能拿到，每账号限一次，数量有限。\n\n这波 12 月 1 日的免费更新还有新挑战、更多武器和护甲，以及初代 Minecraft Dungeons 的经典皮肤 Hal、Hex、Adrienne，还有穿原版服装的 Valorie。老玩家应该会有点感触，当年用过的角色又回来了。\n\n我是奔着披风去的，结果被经典皮肤勾住了。你们会为了披风回去打两把，还是换完就下线？',
    comments: [
      {
        by: 'pad_zhou',
        text: '谢谢提醒，我差点忘了兑，月底事情一多真的会漏。',
      },
      {
        by: 'redstone_li',
        text: 'ALWAYSFROSTY 这码起得挺可爱，官方总算有点幽默感。',
        replies: [
          {
            by: 'creeper_xiao',
            text: '名字可爱但截止日期一点不可爱。',
            to: 'redstone_li',
          },
        ],
      },
    ],
  },
  {
    key: 'mc9',
    channel: 'minecraft',
    board: '综合讨论',
    author: 'redstone_li',
    topic: 'mc-new-year-sale-2026',
    pinned: false,
    title: 'Minecraft 新年特卖：33% off 之外，送礼截止时间有两个版本',
    createdAt: '2026-12-19T07:45:00Z',
    views: 430,
    shares: 4,
    likes: 5,
    content:
      'Minecraft 官方 12 月 17 日开了 Marketplace 新年特卖，到 2027 年 1 月 12 日 10:00 PT 结束，Marketplace 内容 33% off，点名了 Aether Legends 和 Prizma Visuals 2.2；每天还有一款 75% off 的 doorbuster，官方举的例子是 The Bloop 和 Biomes O\' Plenty。\n\n想拿免费 Puffy Pine Parka 的话得注意：年底前通过游戏内 Marketplace 和 Dressing Room 送礼，每账号限一件，送礼后 24 小时内到账。但截止时间官方自己写岔了，正文写 12 月 31 日 10AM PT，同页免责声明写 10:00PM PT，我建议按早的 10AM PT 来，别卡点。\n\n另外 Minecoins、订阅、独家内容、Featured Servers 物品和免费物品不参与送礼。你们今年准备蹲哪天的 doorbuster？',
    comments: [
      {
        by: 'mu_zi',
        text: '10AM 和 10PM 差 12 个小时，官方这锅得背，卡点党小心。',
      },
      {
        by: 'he_yu',
        text: 'The Bloop 蹲一个，去年就错过一次。',
        replies: [
          { by: 'redstone_li', text: '定个闹钟，每天一款错过就真没了。', to: 'he_yu' },
        ],
      },
    ],
  },
  {
    key: 'mc10',
    channel: 'minecraft',
    board: '综合讨论',
    author: 'he_yu',
    topic: 'mc-gta6-bleed',
    pinned: false,
    title: 'GTA 6 从 Minecraft 抢走的人最多？先看清 Ampere 的口径',
    createdAt: '2026-12-20T13:30:00Z',
    views: 560,
    shares: 6,
    likes: 5,
    content:
      'GamesIndustry.biz 12 月 17 日引 Ampere Analysis 的估算：GTA 6 在 11 月 19 日发售后，10 月玩过 Minecraft 的人里有 440 万在 11 月玩了 GTA 6，其中 53%、约 230 万在 11 月没再回 Minecraft。注意这是「没回流」的比例，不能直接理解成 Minecraft 少了 230 万玩家，Ampere 的样本口径也没披露。\n\n我更好奇另一组数：10 月玩 Fortnite 的人里有 1,030 万转去玩 GTA 6，但只有 200 万停玩 Fortnite，剩下 830 万两边都玩。Ampere 的 Louise Wooldridge 也提醒，有些「共享玩家」可能只是 11 月初玩过原游戏、之后没回来，部分流失属于自然更替。\n\n我们服确实有几个人请假去玩 GTA 6 了。你们身边是彻底转投，还是两边都挂着？',
    comments: [
      {
        by: 'xiao_bei',
        text: '830 万两边都玩这组数更有意思，说明大作不一定是零和。',
      },
      {
        by: 'block_chen',
        text: '我服里两个建筑党确实消失了，不过年底本来也忙。',
        replies: [
          {
            by: 'he_yu',
            text: 'Ampere 说 1 月会出后续报告，到时候再看。',
            to: 'block_chen',
          },
        ],
      },
    ],
  },

  // ───────────────────────── vrchat（10 条） ─────────────────────────
  {
    key: 'vr1',
    channel: 'vrchat',
    board: '活动与演出',
    author: 'zhou_yuan',
    topic: 'vrchat-nye-bbno',
    pinned: true,
    title: 'VRChat 跨年怎么过？bbno$ 和 Ironmouse 陪你到 2027',
    createdAt: '2026-12-26T13:30:00Z',
    views: 910,
    shares: 14,
    likes: 6,
    content:
      '作为频道的置顶帖，先把今年 VRChat 跨年的重头戏说清楚：官方 12 月 10 日公告，bbno$ 会在 VRChat 办跨年演出，特别嘉宾是 Ironmouse，时间是 12 月 31 日 23:40 ET，也就是北京时间 1 月 1 日中午 12:40。免费、不用 VR，下载 VRChat 就能看，Steam、独立 Meta Quest 头显、iPhone 和 Android 都支持。\n\n演出在全新的 NYE 世界，官方形容是献给 y2k 风格的情书，有点 frutiger aero 的味道。12 月 31 日全天，不管你在哪个时区，「VRChat NYE 2027」世界都会出现在特别列表里。\n\n我去年就是一个人戴着头显跨的年，今年想在频道里组个局。你打算用头显还是桌面端？会去哪个时区的时间点？',
    comments: [
      {
        by: 'vr_dan',
        text: '必须头显，去年桌面端看演出总觉得隔了一层。',
      },
      {
        by: 'cosplay_qiu',
        text: '北京时间中午十二点四十太友好了，不用熬夜。',
      },
      {
        by: 'world_lin',
        text: 'NYE 2027 那个世界我想提前进去逛，y2k 风格听着就对我胃口。',
        replies: [
          {
            by: 'zhou_yuan',
            text: '官方说 31 号全天都会挂在特别列表里，到时候一起。',
            to: 'world_lin',
          },
        ],
      },
    ],
  },
  {
    key: 'vr2',
    channel: 'vrchat',
    board: '活动与演出',
    author: 'vr_dan',
    topic: 'vrchat-nye-bbno',
    pinned: false,
    title: '带朋友去 VRChat 跨年能白拿 companion？拉新设计我吃这套',
    createdAt: '2026-12-27T04:20:00Z',
    views: 640,
    shares: 8,
    likes: 5,
    content:
      'VRChat 跨年这波拉新挺会玩：按官方公告，先在官方公告的登记页免费领票，拿到邀请码后让朋友登记，两个人都能得到一只 companion。官方只给了个谜语，说它「会帮你把纸张整理得井井有条」，长什么样、叫什么名字都没公布。\n\n世界里面也不是只有舞台：全天有社区自制内容的直播，场馆里有社区的 booth、海报和涂鸦，商店还会上 bbno$ 主题内容。官方把新世界形容成 y2k 风格的情书，带点 frutiger aero 的调调，我这种老网民很难不心动。\n\n问题来了：这种「带朋友才有奖励」的设计，你们是乐意拉人，还是觉得有点被拿捏？',
    comments: [
      {
        by: 'zhou_yuan',
        text: '我已经把邀请码发给我弟了，就冲那只整理纸张的小家伙。',
      },
      {
        by: 'he_yu',
        text: '全天直播没有节目单，我可能还是当背景音挂着。',
        replies: [
          { by: 'vr_dan', text: '挂着也行，反正重点是晚上那场。', to: 'he_yu' },
        ],
      },
    ],
  },
  {
    key: 'vr3',
    channel: 'vrchat',
    board: '综合讨论',
    author: 'cosplay_qiu',
    topic: 'vrchat-nye-bbno',
    pinned: false,
    title: '社恐 Coser 的 VRChat 跨年计划：穿什么、在哪看、跟谁去',
    createdAt: '2026-12-28T09:10:00Z',
    views: 480,
    shares: 5,
    likes: 5,
    content:
      '眼看 VRChat 跨年就要到了，我这个社恐 Coser 开始焦虑穿搭。官方说新世界是 y2k 加 frutiger aero 的味道，我翻了一晚上衣柜，想给 avatar 配一套千禧年感的造型，又怕在人群里太扎眼。\n\n看演出的方式倒是很宽松：bbno$ 那场免费、不用 VR，Steam 端、独立 Quest 头显和手机 app 都能看。我纠结的是用头显还是手机——头显氛围好，但社恐一紧张就想摘下来逃跑；手机躺被窝里看又少了点仪式感。\n\n你们跨年那晚准备穿什么？是一个人安静看，还是拉上朋友一起挂机？',
    comments: [
      {
        by: 'avatar_yu',
        text: '千禧年造型稳的，银色配一点透明材质，别加太多元素。',
      },
      {
        by: 'tang_tang',
        text: '手机看其实也挺清楚，我去年就是躺床上看的。',
        replies: [
          {
            by: 'cosplay_qiu',
            text: '真的吗？那我今年先手机试试，不折腾了。',
            to: 'tang_tang',
          },
        ],
      },
      {
        by: 'vr_dan',
        text: '社恐就先进小世界热身，开场再去主会场。',
      },
    ],
  },
  {
    key: 'vr4',
    channel: 'vrchat',
    board: '综合讨论',
    author: 'mu_zi',
    topic: 'vrchat-89979-concurrent',
    pinned: false,
    title: 'Steam 同时在线 89,979：VRChat 差一点摸到 9 万',
    createdAt: '2026-12-27T19:40:00Z',
    views: 860,
    shares: 11,
    likes: 6,
    content:
      'PC Gamer 12 月 27 日引 SteamDB 的数据，VRChat 12 月 26 日在 Steam 上的同时在线人数冲到 89,979，创下新高，离 9 万只差一点点。注意这是 Steam 单平台的峰值，不是全平台总在线；报道发稿时在线人数是 58,820，高峰已经回落。\n\n文章里两个细节挺有意思：VRChat 2017 年 2 月就发售了，快十年还能在假期刷新纪录；PC Gamer 还特意写，玩它不需要 VR，甚至不需要 Steam。我自己是桌面端入坑的，没有头显照样交到了一堆朋友。\n\n跨年夜 bbno$ 的演出就在眼前，你们觉得这波峰值会不会在 1 月 1 日被再次改写？',
    comments: [
      {
        by: 'he_yu',
        text: '单平台就快 9 万，全平台加起来不敢想，可惜没官方数据。',
      },
      {
        by: 'zhou_yuan',
        text: '发稿时 58,820 说明峰值就是那一小段时间，假期效应很明显。',
        replies: [
          {
            by: 'mu_zi',
            text: '对，所以我看的是峰值不是常态，别被数字冲昏头。',
            to: 'zhou_yuan',
          },
        ],
      },
      {
        by: 'tang_tang',
        text: '我就是去年被朋友拉进来跨年的，今年还在。',
      },
    ],
  },
  {
    key: 'vr5',
    channel: 'vrchat',
    board: '综合讨论',
    author: 'he_yu',
    topic: 'vrchat-89979-concurrent',
    pinned: false,
    title: '新头显 + 假期 = 新高？从硬件角度看 VRChat 的 89,979',
    createdAt: '2026-12-28T08:05:00Z',
    views: 720,
    shares: 7,
    likes: 5,
    content:
      '做硬件评测久了，看 VRChat 这波 89,979 的 Steam 同时在线新高，我第一反应是「圣诞礼物效应」。PC Gamer 12 月 27 日的报道也提到，这款 2017 年 2 月发售的应用每逢新年都会刷新纪录，原因是不少人趁假期拆了新头显来尝鲜。\n\n但有意思的是，VRChat 并不绑死头显：PC Gamer 说它不用 VR、甚至不用 Steam 也能玩。12 月 26 日冲上 89,979，发稿时回落到 58,820，这种尖峰曲线很像「新设备、假日、演出」三件事叠在一起。\n\n跨年夜 bbno$ 的演出又会带来一波新设备用户吗？你们是哪个头显入的坑，还是纯桌面党？',
    comments: [
      {
        by: 'mu_zi',
        text: '纯桌面党举手，没头显也玩得很开心。',
      },
      {
        by: 'vr_dan',
        text: '我去年就是圣诞拆了 Quest 才入的坑，被说中了。',
        replies: [
          {
            by: 'he_yu',
            text: '哈哈，所以我说这是圣诞礼物效应，不是瞎猜。',
            to: 'vr_dan',
          },
        ],
      },
      {
        by: 'world_lin',
        text: '不过峰值之后能留下多少人，比 89,979 本身更重要。',
      },
    ],
  },
  {
    key: 'vr6',
    channel: 'vrchat',
    board: '活动与演出',
    author: 'world_lin',
    topic: 'vrchat-kaguya-live',
    pinned: false,
    title: 'Cosmic Princess Kaguya! 要来 VRChat 演出，12/26 中午别错过',
    createdAt: '2026-12-24T06:50:00Z',
    views: 540,
    shares: 6,
    likes: 5,
    content:
      'VRChat 官方 12 月 23 日公告，动画电影《Cosmic Princess Kaguya!》的角色 12 月 26 日要在 VRChat 登台，时间是 12:00 UTC，也就是东京时间晚上 9 点。演出地点是官方 Tsukuyomi 世界里的 live stage，Kaguya、Iroha、Yachiyo 都会上场，电影里的对手组合 Black onyX 作为特别嘉宾登场。\n\n演出可以中途加入或离开，全平台可看、不用 VR。开场前还能在 Tsukuyomi 世界里逛：Yachiyo 会教大家 VRChat 的操作，有粉丝画展和休息座位。主办方特别要求使用获得原作者授权的 avatar，也有权请走骚扰表演者或观众的人。\n\n官方没公布曲目和时长。你们是冲着角色去的，还是想去看看那个舞台做得怎么样？',
    comments: [
      {
        by: 'avatar_yu',
        text: '粉丝画展我很想看，不知道会不会展到演出结束。',
      },
      {
        by: 'cosplay_qiu',
        text: '授权 avatar 这条得提前确认，别到了门口才发现用不了。',
        replies: [
          {
            by: 'world_lin',
            text: '对，公告写得很明确，最好提前检查一遍自己的 avatar。',
            to: 'cosplay_qiu',
          },
        ],
      },
      {
        by: 'tang_tang',
        text: '中午十二点 UTC，这次终于不用半夜爬起来看了。',
      },
    ],
  },
  {
    key: 'vr7',
    channel: 'vrchat',
    board: '地图与创作',
    author: 'avatar_yu',
    topic: 'vrchat-kaguya-live',
    pinned: false,
    title: 'Cosmic Princess Kaguya! 的世界长什么样？舞台和画展都值得逛',
    createdAt: '2026-12-25T11:25:00Z',
    views: 390,
    shares: 3,
    likes: 4,
    content:
      '作为一个捏脸党，我对 Cosmic Princess Kaguya! 这次的联动最期待的其实不是歌，而是世界本身。官方公告说，电影里的 Tsukuyomi 是个线上虚拟空间，这次 VRChat 里就有官方版 Tsukuyomi 世界，演出舞台 12 月 26 日当天开放，世界全名是【公式】ツクヨミ感謝祭ライブ会場【超かぐや姫！】。\n\n演出前可以提前进去逛：有 Yachiyo 教 VRChat 操作的教学区、粉丝画展和休息座位。我最好奇的是舞台的灯光和特效，公告也提醒了特效加载速度会受设备和网络影响，所以别拿太老的机器硬扛。\n\n12:00 UTC 开演，可以中途进出。你会提前去逛世界，还是卡点进主会场？',
    comments: [
      {
        by: 'world_lin',
        text: '世界名里带「超かぐや姫」，搜的时候得复制全名，不然容易找错。',
      },
      {
        by: 'vr_dan',
        text: '特效加载看设备这点太真实了，我上次看演出卡成幻灯片。',
        replies: [
          {
            by: 'avatar_yu',
            text: '所以我打算提前半小时进场，把能加载的都加载完。',
            to: 'vr_dan',
          },
        ],
      },
    ],
  },
  {
    key: 'vr8',
    channel: 'vrchat',
    board: '活动与演出',
    author: 'tang_tang',
    topic: 'vrchat-miku-yozora',
    pinned: false,
    title: '初音未来 YOZORA PROGRAM 最后一天 12/19，别错过',
    createdAt: '2026-12-18T12:30:00Z',
    views: 610,
    shares: 6,
    likes: 5,
    content:
      'VRChat 官方 12 月 4 日的公告，初音未来 YOZORA PROGRAM 在 12 月 5、12、19 日三天都有演出，时段是 0:00、5:00、13:00 UTC，所有场次内容相同，免费、不用买票也不用 VR。今天已经 18 号，还没看的话只剩 19 号最后三个时段了。\n\n官方列了四首歌：Bloom Out（2026，RinYuu ver.）by emon(Tes.)、Stardust Roller Coaster（2025，Unasaka ver.）by Camellia、Milkomeda（2024，OgiPote ver.）by marasy、Senbonzakura（2023，Naoki Saito ver.）by Kurousa-P。活动世界 24 小时开放到 12 月 20 日，但 live 只在上述时段。\n\nPC、独立 Quest 和手机 app 都能看。你们看的是哪一场？四首里哪首是你的入坑曲？',
    comments: [
      {
        by: 'avatar_yu',
        text: 'Senbonzakura 居然是 Naoki Saito ver.，冲这首去。',
      },
      {
        by: 'mu_zi',
        text: '所有场次内容一样这点太友好了，错过不用慌。',
        replies: [
          {
            by: 'tang_tang',
            text: '对，公告特意写了，不用蹲首场。',
            to: 'mu_zi',
          },
        ],
      },
      {
        by: 'xiao_bei',
        text: 'Mikudayo companion 回归了，周边党有点心动。',
      },
    ],
  },
  {
    key: 'vr9',
    channel: 'vrchat',
    board: '新手互助',
    author: 'xiao_bei',
    topic: 'vrchat-release-2026-4-2',
    pinned: false,
    title: 'VRChat 2026.4.2：桌面党终于有 Direct Arm Control 了',
    createdAt: '2026-12-17T05:15:00Z',
    views: 280,
    shares: 2,
    likes: 4,
    content:
      '翻 VRChat 官方 Steam 公告才发现，2026.4.2 这个版本 11 月 24 日就上线了，算是旧闻，但新手群里还有人在问，我整理一下公告里写到的点：更新了「Live Now」tab，推出了 Public Instance Ownership 和 World Upvotes，还专门给桌面用户加了 Direct Arm Control。\n\n作为没头显、纯键鼠入坑的新手，我最在意的就是 Direct Arm Control——之前看别人挥手打招呼，我只能晃视角。不过公告写得很短，只说了「以及更多」，具体怎么操作、效果如何，得去看官方补丁页，我还没研究透。\n\n有没有已经用上的桌面党？说说值不值得为它升级。顺便问一句，Public Instance Ownership 和 World Upvotes 你们看好吗？',
    comments: [
      {
        by: 'zhou_yuan',
        text: '桌面党加一，这个更新确实戳中我们没头显的。',
      },
      {
        by: 'vr_dan',
        text: 'Public Instance Ownership 听着对房主友好，但公告没细说，先观望。',
        replies: [
          {
            by: 'xiao_bei',
            text: '同观望，等补丁页写清楚再说。',
            to: 'vr_dan',
          },
        ],
      },
      {
        by: 'he_yu',
        text: 'World Upvotes 别最后变成刷票就行。',
      },
    ],
  },
  {
    key: 'vr10',
    channel: 'vrchat',
    board: '综合讨论',
    author: 'avatar_yu',
    topic: 'vrchat-ai-labeling',
    pinned: false,
    title: '95% 受访者想要 AI 标注，VRChat 为什么决定先不加标签',
    createdAt: '2026-12-22T10:40:00Z',
    views: 450,
    shares: 5,
    likes: 4,
    content:
      '先把时间说清楚：这是 10 月底的旧闻。俄媒 PlayGround.ru 经 Steam 新闻在 10 月 30 日转述，VRChat 团队 10 月 28 日公布了平台状况调查结果：95% 的受访者希望有某种形式的 AI 标注，但团队决定暂不引入专门的「AI 生成」标签，也不加这类过滤器。\n\n理由挺具体：用户提出的标注方案太多，调查里记录了 3,141 种组合，没有一种拿到超过 10% 的票；团队还担心强制标注会适得其反，有人诚实标注，就有人把 AI 生成或辅助的内容冒充纯手工，接着引发用户自发的猜疑和骚扰。部分社区成员对这个决定不满，认为过滤器本来可以让人自己隐藏不想看的内容。\n\n这是二手转述，样本量没披露，VRChat 当时也没单独回应批评。你更想要标签还是过滤器？',
    comments: [
      {
        by: 'cosplay_qiu',
        text: '3,141 种组合也太真实了，光一个「AI 辅助」就能吵出十种定义。',
      },
      {
        by: 'world_lin',
        text: '担心猎巫我理解，但一刀切不加标签，对认真手作的人也不见得公平。',
      },
      {
        by: 'zhou_yuan',
        text: '我更想要过滤器，自己眼睛舒服比给别人贴标签重要。',
        replies: [
          {
            by: 'avatar_yu',
            text: '过滤器加一，但前提是平台得真的做出来。',
            to: 'zhou_yuan',
          },
        ],
      },
    ],
  },
];
