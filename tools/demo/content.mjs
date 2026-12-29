/**
 * 「群岛 Isles」演示数据内容清单（虚构人设 + 真实热点改写）。
 *
 * 事实只来自 docs/demo-data-sources.md（2026-12-29 抓取）；
 * 人设、频道与头像/封面来自 docs/demo-personas.md。
 * 所有时间均为 UTC；帖子正文不写攻击操作细节，不伪造引语/数据/时间。
 */

export const DEMO_PASSWORD = 'IslesDemo!2026';

/** 8 个虚构用户。gender 依 personas 文档中的头像（randomuser women/men）与人设推断。 */
export const USERS = [
  {
    key: 'xiaoman_lin',
    username: 'xiaoman_lin',
    nickname: '林小满',
    signature: '在 AI 和日常之间来回横跳',
    region: '杭州',
    gender: 'FEMALE',
    avatarUrl: 'https://randomuser.me/api/portraits/women/44.jpg',
    createdAt: '2026-08-19T09:12:00Z',
  },
  {
    key: 'zhou_yuan',
    username: 'zhou_yuan',
    nickname: '周远',
    signature: 'VRChat 常驻，偶尔写点关卡设计',
    region: '北京',
    gender: 'MALE',
    avatarUrl: 'https://randomuser.me/api/portraits/men/32.jpg',
    createdAt: '2026-08-27T13:40:00Z',
  },
  {
    key: 'a_qi',
    username: 'a_qi',
    nickname: '阿七',
    signature: '咖啡因是合法兴奋剂',
    region: '成都',
    gender: 'FEMALE',
    avatarUrl: 'https://randomuser.me/api/portraits/women/68.jpg',
    createdAt: '2026-09-05T08:25:00Z',
  },
  {
    key: 'chen_mo',
    username: 'chen_mo',
    nickname: '陈默',
    signature: '看片、听歌、偶尔写点长评',
    region: '上海',
    gender: 'MALE',
    avatarUrl: 'https://randomuser.me/api/portraits/men/45.jpg',
    createdAt: '2026-09-16T14:05:00Z',
  },
  {
    key: 'mu_zi',
    username: 'mu_zi',
    nickname: '木子',
    signature: '写代码，也写点生活',
    region: '深圳',
    gender: 'FEMALE',
    avatarUrl: 'https://randomuser.me/api/portraits/women/26.jpg',
    createdAt: '2026-09-28T11:30:00Z',
  },
  {
    key: 'xiao_bei',
    username: 'xiao_bei',
    nickname: '小北',
    signature: '下棋慢，吃瓜快',
    region: '武汉',
    gender: 'MALE',
    avatarUrl: 'https://randomuser.me/api/portraits/men/65.jpg',
    createdAt: '2026-10-12T10:18:00Z',
  },
  {
    key: 'tang_tang',
    username: 'tang_tang',
    nickname: '糖糖',
    signature: '画画、看展、追剧',
    region: '南京',
    gender: 'FEMALE',
    avatarUrl: 'https://randomuser.me/api/portraits/women/3.jpg',
    createdAt: '2026-10-26T15:22:00Z',
  },
  {
    key: 'he_yu',
    username: 'he_yu',
    nickname: '何宇',
    signature: '显卡和奶茶，总得有一个先到',
    region: '西安',
    gender: 'MALE',
    avatarUrl: 'https://randomuser.me/api/portraits/men/7.jpg',
    createdAt: '2026-11-08T07:45:00Z',
  },
];

/**
 * 5 个公开频道。boards 含建频道时自动生成的「综合讨论」；
 * 脚本只会通过 POST /channels/{id}/boards 补建其余板块。
 */
export const CHANNELS = [
  {
    key: 'tech',
    name: '深夜科技社',
    description: '聊 AI、硬件和那些改变日常的小工具；不追风口，只聊真实体验。',
    avatarUrl: 'https://api.dicebear.com/9.x/shapes/png?seed=isles-tech&size=256',
    coverUrl: 'https://api.dicebear.com/9.x/shapes/png?seed=isles-tech&size=640',
    owner: 'mu_zi',
    members: ['mu_zi', 'xiaoman_lin', 'zhou_yuan', 'he_yu'],
    boards: ['综合讨论', 'AI 观察', '数码日常'],
    createdAt: '2026-12-02T10:20:00Z',
    joinAt: {
      xiaoman_lin: '2026-12-02T14:10:00Z',
      zhou_yuan: '2026-12-03T09:25:00Z',
      he_yu: '2026-12-04T12:45:00Z',
    },
  },
  {
    key: 'games',
    name: '周末游戏局',
    description: 'VRChat、Minecraft、主机与独立游戏，周末一起开黑。',
    avatarUrl: 'https://api.dicebear.com/9.x/shapes/png?seed=isles-games&size=256',
    coverUrl: 'https://api.dicebear.com/9.x/shapes/png?seed=isles-games&size=640',
    owner: 'zhou_yuan',
    members: ['zhou_yuan', 'mu_zi', 'he_yu', 'xiao_bei'],
    boards: ['综合讨论', 'VRChat 日常', 'Minecraft 建筑'],
    createdAt: '2026-12-03T13:05:00Z',
    joinAt: {
      mu_zi: '2026-12-03T15:30:00Z',
      he_yu: '2026-12-04T09:10:00Z',
      xiao_bei: '2026-12-05T10:05:00Z',
    },
  },
  {
    key: 'life',
    name: '慢慢生活',
    description: '咖啡、城市、消费与日常的小发现。',
    avatarUrl: 'https://api.dicebear.com/9.x/shapes/png?seed=isles-life&size=256',
    coverUrl: 'https://api.dicebear.com/9.x/shapes/png?seed=isles-life&size=640',
    owner: 'a_qi',
    members: ['a_qi', 'xiaoman_lin', 'chen_mo', 'tang_tang'],
    boards: ['综合讨论', '咖啡与店', '城市漫步'],
    createdAt: '2026-12-04T08:40:00Z',
    joinAt: {
      xiaoman_lin: '2026-12-04T11:20:00Z',
      chen_mo: '2026-12-05T15:40:00Z',
      tang_tang: '2026-12-06T13:15:00Z',
    },
  },
  {
    key: 'musicfilm',
    name: '光影与歌',
    description: '电影、剧集、音乐和演出，认真聊感受。',
    avatarUrl: 'https://api.dicebear.com/9.x/shapes/png?seed=isles-musicfilm&size=256',
    coverUrl: 'https://api.dicebear.com/9.x/shapes/png?seed=isles-musicfilm&size=640',
    owner: 'chen_mo',
    members: ['chen_mo', 'a_qi', 'tang_tang'],
    boards: ['综合讨论', '影视', '音乐'],
    createdAt: '2026-12-05T11:15:00Z',
    joinAt: {
      a_qi: '2026-12-05T14:00:00Z',
      tang_tang: '2026-12-06T10:50:00Z',
    },
  },
  {
    key: 'sports',
    name: '棋盘与赛场',
    description: '国际象棋、棋类与各种赛场故事。',
    avatarUrl: 'https://api.dicebear.com/9.x/shapes/png?seed=isles-sports&size=256',
    coverUrl: 'https://api.dicebear.com/9.x/shapes/png?seed=isles-sports&size=640',
    owner: 'xiao_bei',
    members: ['xiao_bei', 'zhou_yuan', 'tang_tang'],
    boards: ['综合讨论', '国际象棋', '综合体育'],
    createdAt: '2026-12-06T09:30:00Z',
    joinAt: {
      zhou_yuan: '2026-12-06T12:20:00Z',
      tang_tang: '2026-12-07T08:55:00Z',
    },
  },
];

/** 双向好友：a 发起，b 接受。acceptedAt 晚于 requestedAt。 */
export const FRIENDSHIPS = [
  { a: 'xiaoman_lin', b: 'mu_zi', requestedAt: '2026-12-08T09:10:00Z', acceptedAt: '2026-12-08T10:02:00Z' },
  { a: 'zhou_yuan', b: 'he_yu', requestedAt: '2026-12-09T13:25:00Z', acceptedAt: '2026-12-09T14:08:00Z' },
  { a: 'a_qi', b: 'tang_tang', requestedAt: '2026-12-10T08:40:00Z', acceptedAt: '2026-12-10T09:15:00Z' },
  { a: 'chen_mo', b: 'tang_tang', requestedAt: '2026-12-11T15:05:00Z', acceptedAt: '2026-12-11T16:20:00Z' },
  { a: 'xiaoman_lin', b: 'a_qi', requestedAt: '2026-12-12T11:35:00Z', acceptedAt: '2026-12-12T12:10:00Z' },
  { a: 'xiao_bei', b: 'zhou_yuan', requestedAt: '2026-12-13T07:50:00Z', acceptedAt: '2026-12-13T08:32:00Z' },
];

/** 留 2 条未处理的好友申请。 */
export const PENDING_REQUESTS = [
  { a: 'he_yu', b: 'chen_mo', requestedAt: '2026-12-28T14:20:00Z' },
  { a: 'xiao_bei', b: 'tang_tang', requestedAt: '2026-12-29T01:05:00Z' },
];

/**
 * 42 条帖子：tech 12、games 10、musicfilm 8、life 8、sports 4。
 * 每条热点 3–5 条不同角度帖子，同一热点作者不重复。
 * comments: 每条帖子 2–5 条评论（含楼中楼 replies，回复的 parentId 指向顶级评论）。
 */
export const POSTS = [
  // ───────────────────────── tech 12 ─────────────────────────
  {
    key: 't1', channel: 'tech', board: 'AI 观察', author: 'mu_zi', topic: 1, pinned: true,
    title: 'AI 法草案首次审议：6 章 81 条，开发者最关心哪一条？',
    createdAt: '2026-12-29T01:12:00Z', views: 880, shares: 18, likes: 7,
    content: '昨天（12 月 28 日），《中华人民共和国人工智能法（草案）》提请十四届全国人大常委会第二十六次会议初次审议。据新华社、财联社等媒体报道，草案从人工智能发展、治理和国际合作等方面作出规定，为各行业应用发展预留制度空间，共 6 章 81 条，报道称其为中国人工智能领域的基础性、综合性立法。\n\n我第一反应是：81 条，落到我们这种小团队的日常开发里，到底会体现在哪？是训练数据的来源说明、上线前的评估，还是面向用户的风险提示？报道目前只给了框架，具体条款还得等草案全文和后续审议。\n\n我最好奇的是分级分类治理会怎么落到具体产品上。做大模型应用的同行们，你们最担心哪一类合规成本？',
    comments: [
      { by: 'xiaoman_lin', text: '我最关心的是应用端怎么分级，别最后全压到产品经理头上。', replies: [{ by: 'mu_zi', text: '同感，最好有配套的指引和模板，不然小团队只能自己猜。', to: 'xiaoman_lin' }] },
      { by: 'zhou_yuan', text: '81 条，光读完就要一会儿。希望草案全文早点公开。' },
      { by: 'he_yu', text: '发展与安全都写进去了，接下来就看怎么落地。', replies: [{ by: 'xiaoman_lin', text: '对，框架有了，细则才是见真章的地方。', to: 'he_yu' }] },
    ],
  },
  {
    key: 't2', channel: 'tech', board: 'AI 观察', author: 'xiaoman_lin', topic: 1,
    title: '81 条里，产品经理最想看到的是落地细则',
    createdAt: '2026-12-29T02:35:00Z', views: 420, shares: 0, likes: 5,
    content: '早上刷到 AI 法草案首次审议的消息，第一眼看到的是「6 章 81 条」和「为各行业应用发展预留制度空间」。作为产品经理，我对「预留空间」这四个字挺敏感：空间留得够不够，最后要看配套细则怎么定。\n\n我们团队最近在把 AI 接进客服和内部知识库。说实话，大家不怕规则清楚，怕的是不知道边界在哪，评审时只能凭感觉猜。报道里提到草案涵盖发展、治理和国际合作，我特别想早点看到面向应用端的分类分级思路。\n\n想问问同样在做 AI 落地的朋友：你们现在最花时间的，是技术选型，还是合规确认？',
    comments: [
      { by: 'mu_zi', text: '合规确认确实最耗时，尤其是数据来源那一块。' },
      { by: 'he_yu', text: '我们小团队连法务都没有，只能多盯官方解读。' },
    ],
  },
  {
    key: 't3', channel: 'tech', board: '综合讨论', author: 'zhou_yuan', topic: 1,
    title: '发展与安全怎么平衡？从一个玩家的角度看 AI 立法',
    createdAt: '2026-12-28T15:50:00Z', views: 260, shares: 0, likes: 4,
    content: '今天看到 AI 法草案提请初次审议的报道：12 月 28 日，十四届全国人大常委会第二十六次会议，草案共 6 章 81 条。我一个做游戏的，平时关心的是 NPC 对话和美术生成工具，很少认真读立法新闻，但这次还是停下来看了两遍。\n\n我自己的感受是，技术圈聊「发展」总是很兴奋，聊「安全」就容易变成口号。草案把发展、治理和国际合作都写进来，方向我能理解，但具体到小工作室能不能低成本地用上合规工具，才是真正影响我们敢不敢尝试的地方。\n\n你们觉得，发展与安全之间，哪一边的规则更应该先讲清楚？',
    comments: [
      { by: 'mu_zi', text: '小工作室最怕的是合规成本比开发成本还高。' },
      { by: 'xiaoman_lin', text: '我投「安全规则先讲清楚」一票，边界清楚了才敢快跑。' },
    ],
  },
  {
    key: 't4', channel: 'tech', board: 'AI 观察', author: 'he_yu', topic: 2,
    title: '你的编程助手可能正被木马盯上：开发机自查别只盯着显卡',
    createdAt: '2026-12-29T00:48:00Z', views: 520, shares: 9, likes: 5,
    content: '今天早上看到央视新闻的报道（36氪「8点1氪」转述）：国家计算机病毒应急处理中心、计算机病毒防治技术国家工程实验室等在中国境内发现针对 Windows 平台人工智能开发环境的木马病毒。它会伪装成 Windows 系统服务在后台长期驻留，利用本机 CPU 和 GPU 算力恶意「挖矿」，还企图窃取 AI 编程助手和浏览器里存的登录凭据。\n\n我平时评测硬件最在意温度和跑分，看到「偷 GPU 算力」这条还是会心头一紧：如果哪天显卡莫名满载、风扇狂转，可能不只是驱动问题。报道没有给出样本哈希和影响范围，发现时间也只写了「近日」。\n\n大家现在会定期检查开发机的系统服务和浏览器凭据吗？有没有什么不折腾又能坚持下来的自查习惯？',
    comments: [
      { by: 'mu_zi', text: '开发机真的要和日常浏览分开，我之前就吃过亏。' },
      { by: 'xiaoman_lin', text: '已经准备今晚回去查一遍系统服务和浏览器登录状态了。' },
    ],
  },
  {
    key: 't5', channel: 'tech', board: '综合讨论', author: 'mu_zi', topic: 2,
    title: '伪装成系统服务的挖矿木马，前端开发也要留个心眼',
    createdAt: '2026-12-29T02:05:00Z', views: 340, shares: 0, likes: 4,
    content: '以前总觉得「开发环境被盯上」是安全圈的事，今天看到针对 Windows 平台 AI 开发环境的木马报道，才发现攻击面已经离写代码的人很近了。报道说它伪装成 Windows 系统服务长期驻留，用本机 CPU 和 GPU 算力挖矿，还盯着 AI 编程助手和浏览器里的登录凭据。\n\n我平时为了跑构建和本地模型，开发机权限给得挺宽，浏览器里还登录着一堆工具账号。现在回头看，确实有点心大。报道没有给样本哈希和影响范围，细节还得以国家计算机病毒应急处理中心等机构的后续信息为准。\n\n想听听大家实际的做法：开发机和日常浏览要不要分开？凭据你们更愿意放浏览器、密码管理器，还是干脆用硬件密钥？',
    comments: [
      { by: 'he_yu', text: '我一般用密码管理器加硬件密钥，浏览器里尽量不留长期登录。' },
      { by: 'xiaoman_lin', text: '开发机和日常机分开这点很实用，就是多一台设备有点麻烦。' },
    ],
  },
  {
    key: 't6', channel: 'tech', board: '数码日常', author: 'xiaoman_lin', topic: 2,
    title: 'AI 编程助手的登录凭据，放在浏览器里真的安全吗？',
    createdAt: '2026-12-29T03:40:00Z', views: 230, shares: 0, likes: 4,
    content: '看到木马病毒针对 AI 开发环境的报道，我最先想到的不是挖矿，而是那句「企图窃取用户人工智能编程助手及浏览器中存储的登录凭据」。我们团队最近刚给全员开了 AI 编程助手的账号，很多人图方便，直接在浏览器里保持登录。\n\n从产品流程上看，凭据管理一直是最容易被忽略的一环：注册顺滑、续费方便，但权限和隔离常常要等出事才补。报道提到病毒会伪装成系统服务驻留，并利用本机 CPU 和 GPU 算力挖矿；具体影响范围还没披露。\n\n大家团队里有没有比较落地的凭据管理规范？比如多久轮换一次、哪些设备允许登录，欢迎分享你们的踩坑经验。',
    comments: [
      { by: 'mu_zi', text: '至少先把不用的浏览器插件和长期登录清一清。' },
      { by: 'he_yu', text: '关键还是权限最小化，能用短期令牌就别用长期密码。' },
    ],
  },
  {
    key: 't7', channel: 'tech', board: 'AI 观察', author: 'zhou_yuan', topic: 3,
    title: '反滥用还是越界？Claude 客户端 Umber Finch 模块引发的疑问',
    createdAt: '2026-12-29T00:15:00Z', views: 610, shares: 14, likes: 6,
    content: '今天刷到少数派援引 Cybernews 的报道：开发者 WildVariable 逆向分析 Claude 桌面客户端时，发现一个名为 Umber Finch 的加密二进制模块，可在用户不知情下远程启动设备扫描并回传信息。报道列出的字段包括 Windows 用户名、GUID、TPM 背书公钥、硬件配置、网络环境、键鼠操作次数、系统运行时间、屏幕锁定状态等，还能检查杀毒软件、磁盘加密、安全启动、开放端口、DNS/代理设置。\n\nAnthropic 的 Addy Osmani 回应说，这个模块用于测试识别批量账号农场及违规转售访问权限，未读取聊天记录，测试已停止；少数派称新版本中该模块已被移除。需要说明的是，这是第三方逆向与媒体报道，回应只是工程师回帖，细节最好交叉核验。\n\n反滥用我能理解，但 Claude 客户端做到这个程度，你能接受吗？',
    comments: [
      { by: 'mu_zi', text: '反滥用能理解，但远程启动扫描这件事，至少应该让用户知道。', replies: [{ by: 'zhou_yuan', text: '是的，提前告知和事后解释，感受完全不一样。', to: 'mu_zi' }] },
      { by: 'he_yu', text: '收集的字段确实有点多，尤其是键鼠操作次数这种。' },
    ],
  },
  {
    key: 't8', channel: 'tech', board: '综合讨论', author: 'mu_zi', topic: 3,
    title: '桌面客户端该不该有系统级探测能力？聊聊 Umber Finch',
    createdAt: '2026-12-29T01:45:00Z', views: 380, shares: 0, likes: 5,
    content: '做前端这几年，我越来越在意「一个 App 到底能看多少东西」。Claude 桌面客户端被曝内置 Umber Finch 模块这件事，让我有点后背发凉：据少数派援引 Cybernews 的报道，它可以在用户不知情下远程启动设备扫描并回传信息，收集范围从 Windows 用户名、硬件配置一直到键鼠操作次数、屏幕锁定状态。\n\nAnthropic 工程师 Addy Osmani 的回应是，测试目的是识别批量账号农场和违规转售访问权限，没有读取聊天记录，测试也已停止。少数派称新版本中该模块已被移除。我倾向于相信「反滥用」这个出发点，但出发点合理，不等于实现方式不需要被讨论。\n\n如果客户端要查杀毒、磁盘加密和开放端口，你觉得应该提前告知用户吗？还是说只要不读聊天记录就可以接受？',
    comments: [
      { by: 'zhou_yuan', text: '我觉得关键看有没有明确告知和退出机制。' },
      { by: 'he_yu', text: '光说没读聊天记录不够，最好能公开更多技术细节。' },
    ],
  },
  {
    key: 't9', channel: 'tech', board: '数码日常', author: 'he_yu', topic: 3,
    title: '硬件信息、TPM 公钥、键鼠次数：这份扫描清单你怎么看',
    createdAt: '2026-12-29T03:15:00Z', views: 240, shares: 0, likes: 4,
    content: '作为天天和硬件参数打交道的人，我看到 Claude 客户端 Umber Finch 模块的报道时，第一眼盯住的是那份字段清单：Windows 用户名、GUID、TPM 背书公钥、硬件配置、网络环境、键鼠操作次数、系统运行时间、屏幕锁定状态，甚至还能检查杀毒软件、磁盘加密、安全启动、开放端口、DNS/代理设置。\n\nAnthropic 的 Addy Osmani 回应称，这是为了测试识别批量账号农场及违规转售访问权限，未读取聊天记录，测试已停止，少数派则称新版本中该模块已被移除。我理解反滥用需要设备指纹，但「设备指纹」和「安全体检报告」之间的尺度，确实值得说清楚。这些说法来自媒体报道和工程师回帖，我还没看到完整官方声明。\n\n如果一款桌面工具提前弹窗告诉你它会采集这些，你还会继续用吗？',
    comments: [
      { by: 'mu_zi', text: '弹窗告知是底线，至少让我知道它在查什么。' },
      { by: 'xiaoman_lin', text: '如果只是反滥用测试，我勉强能接受；如果常态化，我会考虑换工具。' },
    ],
  },
  {
    key: 't10', channel: 'tech', board: 'AI 观察', author: 'xiaoman_lin', topic: 4,
    title: '7 名 AI 研究员宣誓作证：安全承诺还值得信吗？',
    createdAt: '2026-12-29T00:20:00Z', views: 560, shares: 11, likes: 6,
    content: '早上看到 IT之家编译的路透社报道：7 名在 OpenAI、Anthropic、Meta 等公司任职或已离职的研究人员通过法庭文件宣誓作证，指控公司为推进产品发布简化安全审查、放宽内部标准。诉讼由罗德岛、肯塔基、新罕布什尔、新墨西哥四州提起，指控相关公司违反公共妨害法，并请求法院在独立安全评估前禁止开发或发布更先进模型。\n\n这里必须说清楚：这些内容目前是诉讼指控、公司否认、法院未裁决，OpenAI、Anthropic 已对指控大体否认，法院尚未作出裁决。OpenAI 还称涉事研究员已于 10 月 1 日获晋升。我的感受挺复杂：一边是「安全承诺」听起来越来越像公关稿，另一边是宣誓证词和公司声明并存时，外行很难判断。\n\n当商业发布节奏越来越快，你觉得安全承诺还剩下多少约束力？',
    comments: [
      { by: 'mu_zi', text: '在结果出来之前，我谁也不站，只看后续证据。', replies: [{ by: 'xiaoman_lin', text: '对，至少别把指控当成判决。', to: 'mu_zi' }] },
      { by: 'zhou_yuan', text: '安全承诺和发布节奏之间的矛盾，这次算是摆到台面上了。' },
    ],
  },
  {
    key: 't11', channel: 'tech', board: '综合讨论', author: 'he_yu', topic: 4,
    title: '宣誓证词遇上公司否认：这类诉讼报道该怎么读？',
    createdAt: '2026-12-29T02:50:00Z', views: 190, shares: 0, likes: 4,
    content: '路透社 12 月 28 日的报道（IT之家 12 月 29 日编译）说，7 名 AI 研究员通过法庭文件宣誓作证，指控 OpenAI、Anthropic、Meta 等公司为推进产品发布简化安全审查、放宽内部标准。四州提起的诉讼还请求法院在独立安全评估前禁止开发或发布更先进模型。OpenAI 称涉事研究员已于 10 月 1 日获晋升。\n\n做硬件评测久了，我对「单方面说法」比较警惕。这件事目前是诉讼指控、公司否认、法院未裁决，宣誓证词听起来很重，但它仍然是一方的陈述；公司的否认也需要在法庭上接受检验。\n\n所以我想问：面对这类报道，你会先站队，还是等判决和更多证据？',
    comments: [
      { by: 'xiaoman_lin', text: '宣誓证词听起来很重，但确实还只是一方说法。' },
      { by: 'mu_zi', text: '等法院和更多证据吧，现在下结论太早。' },
    ],
  },
  {
    key: 't12', channel: 'tech', board: 'AI 观察', author: 'zhou_yuan', topic: 4,
    title: '四州起诉、请求暂停更先进模型：这场官司会影响什么',
    createdAt: '2026-12-29T05:10:00Z', views: 210, shares: 0, likes: 5,
    content: '午休时把 AI 研究员作证的报道又看了一遍。按路透社 12 月 28 日的说法，7 名研究员通过法庭文件宣誓作证，指控 OpenAI、Anthropic、Meta 等公司为推进发布简化安全审查；罗德岛、肯塔基、新罕布什尔、新墨西哥四州提起诉讼，请求法院在独立安全评估前禁止开发或发布更先进模型。\n\n再强调一次：这是诉讼指控、公司否认、法院未裁决，OpenAI 和 Anthropic 对指控大体否认，OpenAI 还说涉事研究员已在 10 月 1 日获晋升。我关心的是，这场官司会不会变成行业安全流程的分水岭，还是又一次雷声大雨点小？\n\n如果你所在的团队要发新模型，你会希望法务还是安全团队拥有最后否决权？',
    comments: [
      { by: 'xiaoman_lin', text: '如果安全团队有最后否决权，发布节奏肯定会慢下来。' },
      { by: 'he_yu', text: '我觉得法务和安全得一起签字，不能只看谁嗓门大。' },
    ],
  },

  // ───────────────────────── games 10 ─────────────────────────
  {
    key: 'g1', channel: 'games', board: 'VRChat 日常', author: 'zhou_yuan', topic: 5, pinned: true,
    title: 'VRChat 同时在线近 9 万：你还在 VR 里跨年吗？',
    createdAt: '2026-12-27T13:20:00Z', views: 760, shares: 12, likes: 7,
    content: 'PC Gamer 12 月 27 日报道，VRChat 在 Steam 上的同时在线人数于 12 月 26 日达到 89,979 人，创下历史新高。这款 2017 年 2 月发售的虚拟社交应用，似乎每逢假期都会刷新纪录。注意这是 Steam 单平台口径（PC Gamer 引 SteamDB），不是全平台总在线。\n\n官方公告还提到，12 月 26 日动画电影《Cosmic Princess Kaguya!》的角色在 VRChat 内演出，12 月 31 日还有 bbno$ 的跨年虚拟演唱会。作为常驻玩家，我最喜欢的从来不是某个功能，而是那种「大家真的在里面见面」的感觉。\n\n所以想问问还在 VR 里的朋友：你第一次进 VRChat 是什么场景？今年跨年，你打算在虚拟世界里过吗？',
    comments: [
      { by: 'xiao_bei', text: '第一次进去是被人带着逛地图，后来就自己乱跑了。', replies: [{ by: 'zhou_yuan', text: '哈哈，乱跑才是 VRChat 的正确打开方式。', to: 'xiao_bei' }] },
      { by: 'mu_zi', text: '跨年虚拟演唱会听起来不错，就是不知道那时候服务器挤不挤。' },
      { by: 'he_yu', text: '近 9 万是 Steam 单平台口径，这点报道里写得很清楚。', replies: [{ by: 'mu_zi', text: '对，别一激动说成全平台总在线了。', to: 'he_yu' }] },
    ],
  },
  {
    key: 'g2', channel: 'games', board: 'VRChat 日常', author: 'xiao_bei', topic: 5,
    title: '第一次进 VRChat 的场景：从社恐到主动搭话',
    createdAt: '2026-12-25T15:10:00Z', views: 180, shares: 0, likes: 4,
    content: '圣诞节晚上终于第一次进了 VRChat。之前一直担心自己社恐，结果发现里面的人比我想象中友好得多：有人在教新来的怎么调麦克风，有人带着一群人逛地图，还有人认真讨论周末的演出。看到官方公告说 12 月 26 日有动画电影《Cosmic Princess Kaguya!》的角色在 VRChat 内演出，我准备再去蹲一次。\n\n作为一个平时下棋的人，我本来觉得虚拟社交离自己很远，但那种「先看到对方的虚拟形象，再慢慢开口」的节奏，反而让我没那么紧张。我好像有点理解为什么假期这里会这么热闹了。\n\n你们第一次进 VRChat 时，是被人带着逛，还是自己到处乱走？',
    comments: [
      { by: 'zhou_yuan', text: '欢迎入坑，12 月 26 日那场演出可以早点去占位置。' },
      { by: 'he_yu', text: '听你说得我也想去看看了，社恐友好这点很加分。' },
    ],
  },
  {
    key: 'g3', channel: 'games', board: '综合讨论', author: 'mu_zi', topic: 5,
    title: '12 月 31 日 bbno$ 跨年虚拟演唱会：虚拟演出会成常态吗',
    createdAt: '2026-12-28T12:05:00Z', views: 300, shares: 6, likes: 4,
    content: '看到 VRChat 官方公告里说，12 月 31 日有 bbno$ 的跨年虚拟演唱会；12 月 26 日动画电影《Cosmic Princess Kaguya!》的角色刚在 VRChat 里演出过。再往前，PC Gamer 12 月 27 日的报道提到，VRChat 在 Steam 上的同时在线人数 12 月 26 日达到 89,979 人，接近 9 万。\n\n我其实不是 VRChat 的重度用户，但看到「演出」这两个字还是挺有感觉。线下演唱会要抢票、要赶路，虚拟演出对社恐和住得远的人友好太多。不过，当技术的新鲜感过去，大家还会为了看一场虚拟演出专门戴上头显吗？\n\n你们觉得虚拟演唱会会成为常态，还是只在跨年这种节点热闹一下？',
    comments: [
      { by: 'zhou_yuan', text: '我觉得会变成常态，但会更像线下演出的补充，而不是替代。' },
      { by: 'xiao_bei', text: '跨年不用挤人群，这点对我很有吸引力。' },
    ],
  },
  {
    key: 'g4', channel: 'games', board: '综合讨论', author: 'he_yu', topic: 5,
    title: 'Steam 同时在线 89,979：VRChat 的假期曲线说明了什么',
    createdAt: '2026-12-29T01:30:00Z', views: 470, shares: 0, likes: 5,
    content: 'PC Gamer 12 月 27 日引用 SteamDB 的数据：VRChat 在 Steam 上的同时在线人数于 12 月 26 日达到 89,979 人，创历史新高。我特意留意了报道里的两个细节：一是这是 Steam 单平台口径，不是全平台总在线；二是这款 2017 年 2 月发售的应用，每逢假期都会刷新纪录。\n\n从硬件评测的角度看，能让人主动戴上设备、在里面待上几个小时的软件不多。VRChat 的留存不靠画面堆料，而是靠「里面有人」。12 月 26 日有《Cosmic Princess Kaguya!》的角色演出，12 月 31 日还有 bbno$ 的跨年虚拟演唱会，内容一跟上，假期的在线曲线就起来了。\n\n你觉得这波新高是假期效应，还是虚拟社交真的开始破圈了？',
    comments: [
      { by: 'zhou_yuan', text: '留存靠「里面有人」这句说到点子上了。' },
      { by: 'mu_zi', text: '我猜假期效应占大头，但内容跟上确实很关键。' },
    ],
  },
  {
    key: 'g5', channel: 'games', board: '综合讨论', author: 'mu_zi', topic: 6,
    title: 'GTA 6 上线三周还占 55% 时长，Minecraft 流失最多玩家？',
    createdAt: '2026-12-18T14:30:00Z', views: 620, shares: 8, likes: 6,
    content: '今天刷到 GamesIndustry.biz 12 月 18 日的报道：GTA 6 发售三周后仍占其玩家总游戏时长的 55%，但整体游戏时长下降了 39%，竞品只收复了其中一小部分。同一天另一篇报道说，数据分析公司 Ampere Analysis 研究玩家在 GTA 6 于 11 月发售时从哪些游戏迁移而来，结论是 GTA 6 从《Minecraft》抢走的玩家最多。\n\n这两个数据放在一起看挺有意思：一边是大作吃掉了大半时长，一边是玩家整体的游戏时间在缩水。报道只给到了摘要，Ampere 的样本量和方法我没看到，所以「抢走最多」这个结论我会保留一点疑问。\n\n你身边有人因为 GTA 6 暂时不玩 Minecraft 了吗？还是大家其实只是少玩了别的？',
    comments: [
      { by: 'he_yu', text: '我身边真有人最近只玩 GTA 6，MC 服务器都落灰了。', replies: [{ by: 'mu_zi', text: '看来 Ampere 的结论不是空穴来风。', to: 'he_yu' }] },
      { by: 'xiao_bei', text: '55% 的时长占比确实夸张，不过 39% 的整体下降更值得琢磨。' },
    ],
  },
  {
    key: 'g6', channel: 'games', board: 'Minecraft 建筑', author: 'he_yu', topic: 6,
    title: '身边有人因为 GTA 6 暂时不玩 Minecraft 了吗？',
    createdAt: '2026-12-19T07:15:00Z', views: 280, shares: 0, likes: 4,
    content: '昨天看到 GamesIndustry.biz 的报道，说 GTA 6 发售三周后仍占其玩家总游戏时长的 55%，而 Ampere Analysis 的分析称，GTA 6 在 11 月发售时从《Minecraft》抢走的玩家最多。作为一个 MC 老玩家，我第一反应是：好像还真是，服务器里几个常驻的朋友最近都请假了。\n\n不过冷静想想，MC 玩家本来就有很强的季节性和项目制，大家可能只是去玩 GTA 6 了，等新版本或新建筑灵感来了再回来。而且这是分析机构的估算，样本量、统计口径都没在 RSS 摘要里给出，我不敢把它当成定论。\n\n你们服里最近活跃度怎么样？有没有人已经回归 MC 了？',
    comments: [
      { by: 'mu_zi', text: '我们服里也有几个请假去玩 GTA 6 的，不过应该还会回来。' },
      { by: 'zhou_yuan', text: '大作来了大家集中玩一阵很正常，关键看一个月后。' },
    ],
  },
  {
    key: 'g7', channel: 'games', board: '综合讨论', author: 'xiao_bei', topic: 6,
    title: '一款大作吃掉大半游戏时长，对中小游戏是繁荣还是挤压',
    createdAt: '2026-12-21T13:40:00Z', views: 160, shares: 0, likes: 4,
    content: 'GamesIndustry.biz 12 月 18 日报道，GTA 6 发售三周后仍占其玩家总游戏时长的 55%，但整体游戏时长下降了 39%，竞品只收复了其中一小部分。同一天 Ampere Analysis 的结论是，GTA 6 从《Minecraft》抢走的玩家最多。\n\n我平时下棋多、玩主机游戏少，但这个数据还是让我有点感慨。一个超级大作把玩家的时间集中过去，平台和发行商当然高兴，可那些靠长线运营的小游戏，会不会在这几周里被挤得喘不过气？反过来想，大作也可能把更多人重新拉回游戏市场。\n\n你们觉得这种「赢家通吃」对中小游戏是繁荣还是挤压？',
    comments: [
      { by: 'zhou_yuan', text: '对中小游戏来说，那几周确实挺难熬的。' },
      { by: 'mu_zi', text: '但如果大作能把新玩家拉进来，长期看也不一定是坏事。' },
    ],
  },
  {
    key: 'g8', channel: 'games', board: '综合讨论', author: 'zhou_yuan', topic: 7,
    title: '光环要拍首部剧情长片、魔兽要拍剧集：游戏改编的下一站',
    createdAt: '2026-12-19T02:20:00Z', views: 410, shares: 0, likes: 5,
    content: 'Xbox 12 月 18 日在官方博客宣布扩大与 Skydance 的合作：《光环》将开发首部剧情长片，《魔兽》将开发电视剧集，剧集由 Kilter Films 的乔纳森·诺兰、丽莎·乔伊、雅典娜·威克姆担任执行制片人。GamesIndustry.biz 还提到，双方此前已合作推出两部《Minecraft》电影，首部《使命召唤》电影将于 2028 年上映。\n\n作为一个游戏策划，我对游戏改编一直又期待又害怕。期待的是世界观终于有足够的预算和篇幅展开，害怕的是游戏里「玩起来」的体验，搬到银幕上很容易变成流水线特效片。《光环》这次是首部剧情长片，《魔兽》则选择了剧集，方向不太一样。\n\n你们最期待哪一部？又最担心哪一部被改坏？',
    comments: [
      { by: 'he_yu', text: '我最期待《光环》，但也最担心它被拍成流水线大片。', replies: [{ by: 'zhou_yuan', text: '同担心，选角和剧本一个都不能塌。', to: 'he_yu' }] },
      { by: 'xiao_bei', text: '《魔兽》拍剧集我反而更看好，篇幅够才能慢慢讲。' },
    ],
  },
  {
    key: 'g9', channel: 'games', board: '综合讨论', author: 'he_yu', topic: 7,
    title: '魔兽拍剧集比拍电影更合适吗？我投剧集一票',
    createdAt: '2026-12-20T08:30:00Z', views: 220, shares: 0, likes: 4,
    content: '看到 Xbox 12 月 18 日的公告，说《魔兽》要开发电视剧集，由 Kilter Films 的乔纳森·诺兰、丽莎·乔伊、雅典娜·威克姆担任执行制片人；同一份公告里，《光环》要开发首部剧情长片。GamesIndustry.biz 还补充说，双方之前合作过两部《Minecraft》电影，首部《使命召唤》电影定在 2028 年上映。\n\n我投剧集一票。魔兽的故事线和人物太多，两个小时很容易变成「赶场」，剧集至少能慢慢铺。当然风险也明显：预算摊薄、节奏拖沓，游戏改编剧集翻车的例子并不少。\n\n你们更想看《魔兽》剧集还是《光环》电影？觉得哪部的改编难度更大？',
    comments: [
      { by: 'zhou_yuan', text: '投剧集一票加一，魔兽的人物太多了。' },
      { by: 'mu_zi', text: '我更想看光环电影，先看口碑再说。' },
    ],
  },
  {
    key: 'g10', channel: 'games', board: '综合讨论', author: 'mu_zi', topic: 7,
    title: '从两部 Minecraft 电影到使命召唤：Xbox 和 Skydance 的影视版图',
    createdAt: '2026-12-22T11:50:00Z', views: 130, shares: 0, likes: 3,
    content: '补了一下 Xbox 12 月 18 日的官方公告：Xbox 扩大与 Skydance 的合作，《光环》将开发首部剧情长片，《魔兽》将开发电视剧集，剧集由 Kilter Films 的乔纳森·诺兰、丽莎·乔伊、雅典娜·威克姆担任执行制片人。GamesIndustry.biz 12 月 19 日的报道还提到，双方此前已合作推出两部《Minecraft》电影，首部《使命召唤》电影将于 2028 年上映。\n\n把这些项目排在一起看，游戏 IP 影视化已经不是「试水」了，更像是在搭一条内容流水线。作为玩家，我一方面高兴喜欢的游戏有了新入口，一方面也担心制作方更在意 IP 的辨识度，而不是故事本身。\n\n如果让你来选，下一部最该被改编成影视的游戏是什么？',
    comments: [
      { by: 'xiao_bei', text: '下一部我最想看到的是……算了，说了也没人买版权。' },
      { by: 'he_yu', text: '流水线不一定全是坏事，至少产量稳定。' },
    ],
  },

  // ───────────────────────── music-film 8 ─────────────────────────
  {
    key: 'm1', channel: 'musicfilm', board: '影视', author: 'chen_mo', topic: 8, pinned: true,
    title: '哈利·波特剧集首播三天 4680 万：还原原著还是炒冷饭？',
    createdAt: '2026-12-29T01:05:00Z', views: 900, shares: 21, likes: 7,
    content: 'Variety 12 月 29 日报道，HBO 新版《哈利·波特》剧集首播三天全球观看人数达 4680 万，数据由 Nielsen 对 HBO 有线频道的测量与 Skydance 对 HBO Max 播放量的统计合并而来。Variety 称，这一成绩比《龙之家族》首播的 2880 万高 38.5%，原版《哈利·波特》系列电影在 HBO Max 的观看量也环比上升 110%。\n\n作为一个靠剪辑吃饭的人，我对重拍经典一直很谨慎。剧集的好处是有篇幅去还原原著的细节，坏处是观众心里早就有了无法替代的旧版形象。首播数据这么高，说明大家还是愿意给新版本一次机会，但热度不等于口碑。\n\n你们看了吗？更在意「还原原著」，还是觉得这只是在炒冷饭？',
    comments: [
      { by: 'tang_tang', text: '我看了，画面比想象中稳，但个别选角还在适应。', replies: [{ by: 'chen_mo', text: '适应期正常，旧版滤镜太强了。', to: 'tang_tang' }] },
      { by: 'a_qi', text: '首播数据这么高，说明大家还是愿意给机会的。', replies: [{ by: 'tang_tang', text: '是啊，热度先有了，口碑还得再等等。', to: 'a_qi' }] },
      { by: 'chen_mo', text: '我最担心的还是后面几集能不能稳住。' },
    ],
  },
  {
    key: 'm2', channel: 'musicfilm', board: '影视', author: 'tang_tang', topic: 8,
    title: '新版哈利·波特：选角和视觉，我最满意与最担心的地方',
    createdAt: '2026-12-29T02:25:00Z', views: 480, shares: 0, likes: 5,
    content: '早上刷到 Variety 的报道：HBO 新版《哈利·波特》剧集首播三天全球观看人数 4680 万，比《龙之家族》首播的 2880 万高 38.5%，原版系列电影在 HBO Max 的观看量也环比上升 110%。数据是把 HBO 有线频道的 Nielsen 测量和 HBO Max 播放量合并统计的。\n\n作为插画师，我看剧时忍不住会盯画面：色调、服装、场景里的道具，都会影响我对这个世界的第一印象。新版的视觉整体更沉一些，我还在适应；选角上，我既希望看到新演员演出自己的理解，又很难不拿他们和记忆里的旧版比较。\n\n你们最满意和最担心的分别是哪个角色？',
    comments: [
      { by: 'chen_mo', text: '选角我还在适应，但整体气质比预想中贴。' },
      { by: 'a_qi', text: '我最担心的是节奏，剧集篇幅长了容易拖。' },
    ],
  },
  {
    key: 'm3', channel: 'musicfilm', board: '影视', author: 'a_qi', topic: 8,
    title: '4680 万是把有线与流媒体合并统计，这个口径合理吗',
    createdAt: '2026-12-29T04:05:00Z', views: 260, shares: 0, likes: 4,
    content: '今天看到 Variety 的报道，HBO 新版《哈利·波特》剧集首播三天全球观看人数 4680 万。报道特别说明，这个数字是 Nielsen 对 HBO 有线频道的测量，加上 Skydance 对 HBO Max 播放量的统计合并而来的；Variety 还称它比《龙之家族》首播的 2880 万高 38.5%。\n\n我开咖啡店，平时对数字挺较真。把有线电视和流媒体合并统计，听起来能反映「全平台热度」，但两个渠道的观看时长、重复观看怎么算，报道里没有展开。作为观众，我只知道自己确实点开了第一集，但有没有被算进去，就不知道了。\n\n你们觉得这种合并口径合理吗？还是更希望看到分渠道的数据？',
    comments: [
      { by: 'chen_mo', text: '我更想看分渠道的数据，合并统计总感觉少了点信息。' },
      { by: 'tang_tang', text: '能理解片方想展示全平台热度，但确实该把口径说清楚。' },
    ],
  },
  {
    key: 'm4', channel: 'musicfilm', board: '音乐', author: 'chen_mo', topic: 9,
    title: '圣诞歌同时登顶 Hot 100 和 Billboard 200：老歌为什么年年翻红',
    createdAt: '2026-12-29T00:40:00Z', views: 640, shares: 10, likes: 6,
    content: 'Billboard 12 月 29 日报道，在标注日期为 2027 年 1 月 2 日的榜单上，圣诞音乐同时占据 Billboard 200 与 Hot 100 冠军，这是 1958-59 年冬季以来首次。Bing Crosby 的《Ultimate Christmas》首次登顶 Billboard 200，Mariah Carey 的《All I Want for Christmas Is You》则第 26 次总计周数登顶 Hot 100。\n\n每年十二月，这些歌就会从我的歌单角落里自动冒出来。它们的厉害之处在于，前奏一响，你就知道是哪一天、和谁一起、在什么温度里听过。新歌很难复制这种记忆，哪怕制作更精致。\n\n你每年圣诞一定会重听的是哪一首？有没有哪首老歌对你来说已经不只是「节日 BGM」？',
    comments: [
      { by: 'a_qi', text: '每年十二月我都会循环《All I Want for Christmas Is You》，已经成习惯了。', replies: [{ by: 'chen_mo', text: '26 次登顶，已经是一种年度仪式了。', to: 'a_qi' }] },
      { by: 'tang_tang', text: 'Bing Crosby 那张第一次拿 Billboard 200 冠军，还挺意外的。' },
    ],
  },
  {
    key: 'm5', channel: 'musicfilm', board: '音乐', author: 'tang_tang', topic: 9,
    title: 'Bing Crosby 首次登顶 Billboard 200：一张圣诞专辑的胜利',
    createdAt: '2026-12-29T03:05:00Z', views: 290, shares: 0, likes: 4,
    content: 'Billboard 12 月 29 日的报道里，最让我意外的是 Bing Crosby 的《Ultimate Christmas》首次登顶 Billboard 200。同一周，Mariah Carey 的《All I Want for Christmas Is You》第 26 次总计周数登顶 Hot 100，圣诞音乐包揽两大榜单冠军，是 1958-59 年冬季以来第一次。\n\n我对老歌的感情很复杂。一方面觉得它们温暖、耐听，像一张每年都会翻出来的旧贺卡；另一方面也会想，榜单前排总是这些熟悉的名字，新音乐人要在十二月被听见，是不是更难了？\n\n如果让你选，你希望圣诞榜单继续被经典占据，还是多给新歌一些位置？',
    comments: [
      { by: 'chen_mo', text: '新歌在十二月确实很难挤进来，但经典也是从新歌熬过来的。' },
      { by: 'a_qi', text: '我投经典一票，十二月听的就是那个熟悉的味道。' },
    ],
  },
  {
    key: 'm6', channel: 'musicfilm', board: '音乐', author: 'a_qi', topic: 9,
    title: 'Mariah Carey 第 26 次登顶 Hot 100：节日歌曲的榜单规则公平吗',
    createdAt: '2026-12-29T05:20:00Z', views: 210, shares: 0, likes: 4,
    content: '看到 Billboard 12 月 29 日的报道，Mariah Carey 的《All I Want for Christmas Is You》第 26 次总计周数登顶 Hot 100，Bing Crosby 的《Ultimate Christmas》也首次拿下 Billboard 200 冠军，圣诞音乐同时占据两大榜单第一，是 1958-59 年冬季以来的首次。\n\n我不排斥老歌霸榜，十二月听到这些旋律确实很应景。但也会好奇流媒体的计分方式：节日期间大家集中循环几首经典，和一首新歌靠全年稳定播放累积成绩，这两种「热」是一回事吗？榜单日期标到 2027 年 1 月 2 日，也让这个圣诞周显得格外长。\n\n你们觉得节日歌曲在榜单规则里该不该单独计算，还是就让它和所有歌一起竞争？',
    comments: [
      { by: 'tang_tang', text: '如果单独计算，那圣诞歌的排名可能会更夸张。' },
      { by: 'chen_mo', text: '我觉得一起竞争就好，规则别为了某几首歌改来改去。' },
    ],
  },
  {
    key: 'm7', channel: 'musicfilm', board: '影视', author: 'chen_mo', topic: 7,
    title: '乔纳森·诺兰参与《魔兽》剧集：游戏改编终于认真对待小荧屏了？',
    createdAt: '2026-12-19T12:40:00Z', views: 330, shares: 0, likes: 5,
    content: 'Xbox 12 月 18 日在官方博客宣布扩大与 Skydance 的合作：《光环》将开发首部剧情长片，《魔兽》将开发电视剧集，剧集由 Kilter Films 的乔纳森·诺兰、丽莎·乔伊、雅典娜·威克姆担任执行制片人。GamesIndustry.biz 12 月 19 日报道时还提到，双方此前合作推出过两部《Minecraft》电影，首部《使命召唤》电影将于 2028 年上映。\n\n我对《魔兽》拍剧集比拍电影更乐观。这个世界观人物多、历史长，电影时长不够用，剧集反而能慢慢讲。不过，执行制片人的名气不等于成片质量，关键还是剧本和选角。\n\n你们觉得游戏改编剧集最容易翻车在哪一步？是选角、剧本，还是节奏？',
    comments: [
      { by: 'tang_tang', text: '剧本和选角确实是关键，名气再大也救不了烂剧本。' },
      { by: 'a_qi', text: '我更在意造型，魔兽的视觉风格太容易翻车了。' },
    ],
  },
  {
    key: 'm8', channel: 'musicfilm', board: '综合讨论', author: 'tang_tang', topic: 7,
    title: '从《光环》长片到《魔兽》剧集：游戏 IP 影视化的选角难题',
    createdAt: '2026-12-21T10:15:00Z', views: 190, shares: 0, likes: 4,
    content: 'Xbox 12 月 18 日宣布扩大与 Skydance 的合作：《光环》将开发首部剧情长片，《魔兽》将开发电视剧集，由 Kilter Films 的乔纳森·诺兰、丽莎·乔伊、雅典娜·威克姆担任执行制片人。GamesIndustry.biz 还提到，首部《使命召唤》电影将于 2028 年上映。\n\n作为画画的人，我最关心的其实是选角和造型。游戏角色在玩家心里早就有了固定形象，演员一旦公布，弹幕里肯定有人欢喜有人愁。更重要的是，影视化不能只服务老玩家，还得让没玩过游戏的人看懂。\n\n如果让你参与选角，你心里有合适的人选吗？还是觉得游戏改编干脆用动画更合适？',
    comments: [
      { by: 'chen_mo', text: '动画其实是个好选择，至少不用担心演员和角色长得不像。' },
      { by: 'a_qi', text: '选角一公布肯定吵翻天，这也是改编的乐趣之一吧。' },
    ],
  },

  // ───────────────────────── life 8 ─────────────────────────
  {
    key: 'l1', channel: 'life', board: '咖啡与店', author: 'a_qi', topic: 10, pinned: true,
    title: 'M Stand 被方源资本收购：35 元一杯的精品咖啡你还愿意买单吗？',
    createdAt: '2026-12-29T00:35:00Z', views: 680, shares: 9, likes: 7,
    content: '今天早上看到 36氪的独家报道：方源资本收购精品咖啡品牌 M Stand，估值约 25 亿元，收购后持股 60%，易凯资本担任独家财务顾问。报道称 M Stand 2026 年营收约 20 亿元、净利润接近 2 亿元，目前在全国 46 座城市拥有 730 余家门店，约 73% 位于购物中心。\n\n作为一个咖啡师，我对这个品牌的感觉挺复杂。它把「一店一设计」做成了记忆点，一杯三十多块的咖啡里，有一部分买的是空间和审美。但这两年 9.9 元的价格战打得凶，精品咖啡的溢价还能撑多久，我一直很好奇。目前这是 36氪援引多个独立信源的报道，还没看到双方官方公告。\n\n如果 M Stand 以后价格或门店风格变了，你还会为 35 元一杯买单吗？',
    comments: [
      { by: 'xiaoman_lin', text: '会买，但如果涨到 40 块以上我可能就只偶尔去了。', replies: [{ by: 'a_qi', text: '同感，35 已经是我为空间买单的上限了。', to: 'xiaoman_lin' }] },
      { by: 'chen_mo', text: '希望被收购后别把「一店一设计」砍掉，那是它的灵魂。' },
      { by: 'tang_tang', text: '我觉得只要拍照好看、咖啡不差，还是会有很多人去。', replies: [{ by: 'chen_mo', text: '拍照好看能拉新，复购还得靠味道。', to: 'tang_tang' }] },
    ],
  },
  {
    key: 'l2', channel: 'life', board: '咖啡与店', author: 'xiaoman_lin', topic: 10,
    title: '估值约 25 亿、730 家店：M Stand 的账本比咖啡更有意思',
    createdAt: '2026-12-29T01:50:00Z', views: 350, shares: 0, likes: 5,
    content: '36氪 12 月 29 日独家报道，方源资本收购 M Stand，估值约 25 亿元，收购后持股 60%。报道里的几个数字很抓眼：2026 年营收约 20 亿元、净利润接近 2 亿元，全国 46 座城市 730 余家门店，约 73% 开在购物中心。\n\n我平时看消费项目，习惯先算账：营收 20 亿、净利接近 2 亿，说明它并不是靠「网红」两个字硬撑，至少单店模型和选址效率是有东西的。但这是 36氪援引多个独立信源的报道，交易双方还没发公告，估值和持股比例最终要以官方披露为准。\n\n在 9.9 元咖啡随处可见的当下，你觉得一家客单价三十多元的品牌，最该守住的是产品、空间，还是选址？',
    comments: [
      { by: 'a_qi', text: '单店模型能跑通，说明它不只是靠网红标签。' },
      { by: 'chen_mo', text: '等官方公告吧，现在这些数字还只是信源说法。' },
    ],
  },
  {
    key: 'l3', channel: 'life', board: '咖啡与店', author: 'chen_mo', topic: 10,
    title: '一店一设计被 PE 收购后还能保留吗？我有点担心 M Stand 变样',
    createdAt: '2026-12-29T03:20:00Z', views: 240, shares: 0, likes: 4,
    content: '看到 36氪 12 月 29 日的报道，方源资本收购 M Stand，估值约 25 亿元，收购后持股 60%。报道还提到它在全国 46 座城市有 730 余家门店，约 73% 位于购物中心，2026 年营收约 20 亿元、净利润接近 2 亿元。\n\n我去咖啡店，一半是为喝，一半是为坐。M Stand 吸引我的就是「一店一设计」：每个空间有自己的性格，不像流水线复制出来的。被 PE 收购之后，标准化和扩张通常会被放在更前面，这很正常，但我还是会担心，以后推门进去，看到的都是同一张脸。当然，这目前还是独家报道，交易双方没有官宣。\n\n你们觉得连锁品牌被资本收购后，个性和效率能兼得吗？',
    comments: [
      { by: 'a_qi', text: '标准化和个性确实很难兼得，但也不是完全没可能。' },
      { by: 'tang_tang', text: '如果每家店都长得一样，我可能就没那么想专门去了。' },
    ],
  },
  {
    key: 'l4', channel: 'life', board: '城市漫步', author: 'tang_tang', topic: 10,
    title: '73% 门店在购物中心：从空间设计看 M Stand 的网红店模式',
    createdAt: '2026-12-29T05:05:00Z', views: 180, shares: 0, likes: 4,
    content: '36氪 12 月 29 日报道方源资本收购 M Stand，估值约 25 亿元，收购后持股 60%。报道里有一组数字我看了很久：全国 46 座城市 730 余家门店，约 73% 位于购物中心；2026 年营收约 20 亿元，净利润接近 2 亿元。\n\n作为喜欢看展和逛店的人，我对「一店一设计」是有好感的。它把咖啡店做成了城市里的小型打卡点，让逛街多了一个停下来的理由。但我也忍不住想，当七成门店都在商场里，设计会不会慢慢变成一套可复制的模板？另外，报道援引的是多个独立信源，双方还没官宣，细节还要再等等。\n\n你所在的城市有让你印象深刻的 M Stand 门店吗？它是靠设计，还是靠咖啡留住你的？',
    comments: [
      { by: 'a_qi', text: '我所在城市的门店设计感挺强，但咖啡本身中规中矩。' },
      { by: 'xiaoman_lin', text: '73% 在商场，说明它吃的是逛街流量，选址能力很关键。' },
    ],
  },
  {
    key: 'l5', channel: 'life', board: '综合讨论', author: 'a_qi', topic: 11,
    title: '机器人给我做奶茶：优必选和茉莉奶白的旗舰店，你会去打卡吗',
    createdAt: '2026-12-28T09:30:00Z', views: 540, shares: 7, likes: 6,
    content: '今天看到 36氪的报道：12 月 28 日，优必选与茉莉奶白合作的具身智能机器人茶饮旗舰店正式开业，顾客可以在现场体验机器人迎宾、点单、表演、互动、制茶等服务。门店由 Walker C1、U1 Pro、Cruzr 1S、桌面机器人悟空及优海创新三台机械臂分工，分别负责导览主持、情感交互、迎宾引导、互动和标准化制茶。\n\n作为天天和咖啡机、磨豆机打交道的人，我的第一反应是：标准化制茶交给机械臂，出品稳定性可能真的比人手强。但茶饮不只是配方，摇杯的节奏、出杯时的一句提醒，也是体验的一部分。36氪说这是人形机器人从展台演示走向线下门店日常运营的一次尝试，「全球首家」的说法则来自报道/企业口径，还没经过第三方核实。\n\n你会为了看机器人做奶茶专门去打卡吗？',
    comments: [
      { by: 'tang_tang', text: '我会去！主要是想看看不同机器人挤在一家店里是什么画面。', replies: [{ by: 'a_qi', text: '画面感确实强，就是不知道现场会不会有点乱。', to: 'tang_tang' }] },
      { by: 'xiaoman_lin', text: '如果出杯稳定、排队更短，我会愿意多试几次。' },
    ],
  },
  {
    key: 'l6', channel: 'life', board: '综合讨论', author: 'xiaoman_lin', topic: 11,
    title: '机器人做奶茶是体验噱头，还是连锁茶饮的降本方案？',
    createdAt: '2026-12-28T13:50:00Z', views: 390, shares: 0, likes: 5,
    content: '12 月 28 日，优必选与茉莉奶白合作的具身智能机器人茶饮旗舰店正式开业。按 36氪的报道，门店里有 Walker C1、U1 Pro、Cruzr 1S、桌面机器人悟空，还有优海创新三台机械臂，分别承担导览主持、情感交互、迎宾引导、互动和标准化制茶；顾客可以现场体验机器人迎宾、点单、表演和制茶。\n\n从运营角度看，我更好奇「标准化制茶」能省下多少人力、出错率能降多少。如果只是把机器人摆在门口迎宾，那是体验噱头；如果它能稳定出杯、减少排队，那才是连锁茶饮真正愿意复制的东西。报道称这是人形机器人从展台演示走向门店日常运营的一次尝试，实际效果还要看后续数据。\n\n如果排队时间差不多，你会选机器人奶茶，还是店员手摇的？',
    comments: [
      { by: 'a_qi', text: '标准化制茶如果真能稳定出品，对连锁品牌吸引力很大。', replies: [{ by: 'xiaoman_lin', text: '是的，关键看长期数据和维护成本。', to: 'a_qi' }] },
      { by: 'chen_mo', text: '我还是会选店员手摇的，至少能问一句「少冰吗」。' },
    ],
  },
  {
    key: 'l7', channel: 'life', board: '咖啡与店', author: 'tang_tang', topic: 11,
    title: 'Walker C1、U1 Pro 和机械臂一起上班：这家店的现场感如何',
    createdAt: '2026-12-29T02:15:00Z', views: 220, shares: 0, likes: 4,
    content: '昨天 12 月 28 日，优必选与茉莉奶白合作的具身智能机器人茶饮旗舰店正式开业。今天翻 36氪的报道，脑子里一直在拼画面：Walker C1 负责导览主持，U1 Pro 做情感交互，Cruzr 1S 迎宾引导，桌面机器人悟空负责互动，优海创新的三台机械臂负责标准化制茶。\n\n作为插画师，我特别想看这些不同形态的机器人挤在一家奶茶店里是什么感觉：是科幻片里的未来感，还是稍微有点手忙脚乱？报道说顾客可以现场体验迎宾、点单、表演、互动、制茶等服务；「全球首家」是报道/企业口径，暂时没有第三方核实。我会为了这个画面去排一次队，但会不会回购，还得看那杯茶本身。\n\n如果家附近开了一家这样的店，你最想先体验哪个环节？',
    comments: [
      { by: 'a_qi', text: '我会为了看机器人排队，但回购还是看茶好不好喝。' },
      { by: 'xiaoman_lin', text: '最想先体验点单，看看它能不能听懂少糖去冰。' },
    ],
  },
  {
    key: 'l8', channel: 'life', board: '城市漫步', author: 'chen_mo', topic: 11,
    title: '愿意为机器人服务多排 10 分钟队吗？我更在意那杯茶的味道',
    createdAt: '2026-12-29T04:30:00Z', views: 150, shares: 0, likes: 4,
    content: '12 月 28 日，优必选与茉莉奶白合作的具身智能机器人茶饮旗舰店正式开业。按 36氪的报道，顾客可以在现场体验机器人迎宾、点单、表演、互动、制茶，门店由 Walker C1、U1 Pro、Cruzr 1S、桌面机器人悟空及优海创新三台机械臂分工，覆盖导览、交互、迎宾、互动和标准化制茶。\n\n我承认「机器人给我做奶茶」听起来很有吸引力，也愿意去开开眼。但排队这件事很诚实：如果要多等十分钟，我可能转身去买旁边那家普通奶茶。除非它能让我确定喝到一杯稳定、好喝的东西，否则新鲜感只够支撑一次打卡。报道称这是人形机器人走向门店日常运营的一次尝试，「全球首家」的说法未经第三方独立核实。\n\n你们愿意为机器人服务多排十分钟队吗？还是觉得人工更安心？',
    comments: [
      { by: 'tang_tang', text: '十分钟太久了，我可能只愿意多等五分钟。' },
      { by: 'a_qi', text: '如果机器人做的比我稳定，我不介意排队。' },
    ],
  },

  // ───────────────────────── sports 4 ─────────────────────────
  {
    key: 's0', channel: 'sports', board: '综合讨论', author: 'xiao_bei', topic: 0, pinned: true,
    title: '棋盘与赛场开张：坐下慢慢看，这里不只聊冠军',
    createdAt: '2026-12-29T00:10:00Z', views: 150, shares: 0, likes: 4,
    content: '这里是「棋盘与赛场」的第一条帖子，也算一份小小的入座指南。频道会聊国际象棋、棋类，也会聊各种赛场故事；无论你是每天做题的棋友，还是只知道规则、偶尔看比赛的路人，都欢迎坐下来。\n\n我平时下棋慢，看比赛倒是很起劲。最喜欢的是那种局面咬得很紧、一步走错就要付出代价的时刻，和输赢本身一样好看。最近雷挺婕夺冠的消息，也让我觉得应该有个地方好好聊聊这些事，而不是只在赛后热闹几分钟。\n\n你最近在关注哪场比赛？或者，你下棋时最享受的是哪一步？',
    comments: [
      { by: 'zhou_yuan', text: '来了来了，先占个座。以后有比赛这里聊。' },
      { by: 'tang_tang', text: '虽然我不太懂棋，但很期待看你们聊赛场故事。' },
    ],
  },
  {
    key: 's1', channel: 'sports', board: '国际象棋', author: 'xiao_bei', topic: 12,
    title: '雷挺婕女子快棋世界冠军：有人看国际象棋吗？',
    createdAt: '2026-12-29T00:50:00Z', views: 430, shares: 6, likes: 6,
    content: '中新网 12 月 29 日报道，当地时间 12 月 28 日在土耳其进行的 2026 国际棋联快棋和超快棋世锦赛女子组快棋赛第三日第 9-11 轮中，中国棋手雷挺婕接连战胜小穆兹丘克、扎格尼泽和领头羊拉诺，以 11 轮 8 胜 2 和 1 负积 9 分夺得女子快棋世界冠军，成为继居文君、谭中怡之后又一位夺得该桂冠的中国棋手。\n\n作为大学生棋迷，我早上看到这条消息时兴奋了一下，然后发现身边几乎没人讨论。国际象棋在国内不算热门项目，但 11 轮只输一盘、最后三轮连赢强手，这个冠军的含金量真的不低。\n\n你们是因为这次夺冠才知道雷挺婕，还是本来就在关注国际象棋？',
    comments: [
      { by: 'zhou_yuan', text: '我是看到夺冠才知道她的，11 轮只输一盘太稳了。', replies: [{ by: 'xiao_bei', text: '最后三轮连赢三位强手，含金量真的高。', to: 'zhou_yuan' }] },
      { by: 'tang_tang', text: '身边确实没人聊，但我觉得这个冠军值得一个热搜。' },
      { by: 'xiao_bei', text: '补充一下，她是继居文君、谭中怡之后又一位拿到这个冠军的中国棋手。', replies: [{ by: 'tang_tang', text: '原来已经是第三位了，中国女棋手真厉害。', to: 'xiao_bei' }] },
    ],
  },
  {
    key: 's2', channel: 'sports', board: '国际象棋', author: 'zhou_yuan', topic: 12,
    title: '11 轮 8 胜 2 和 1 负：雷挺婕夺冠路上连赢三位强手',
    createdAt: '2026-12-29T02:20:00Z', views: 210, shares: 0, likes: 5,
    content: '据中新网 12 月 29 日报道，雷挺婕在土耳其进行的 2026 国际棋联快棋和超快棋世锦赛女子组快棋赛中，第三日第 9-11 轮接连战胜小穆兹丘克、扎格尼泽和领头羊拉诺，最终以 11 轮 8 胜 2 和 1 负积 9 分夺冠，成为继居文君、谭中怡之后又一位夺得该桂冠的中国棋手。\n\n我不太懂棋，但作为一个做游戏的人，很能共情这种赛程压力：第 9 到 11 轮，最后一天，前面已经下了八轮，体能和注意力都在往下掉，偏偏对手一个比一个强。能在这种时候连赢三盘，心理素质可能比计算更关键。\n\n快棋赛制到底更考验心理还是计算？懂棋的朋友来聊聊。',
    comments: [
      { by: 'xiao_bei', text: '快棋到最后几轮，心理真的占很大比重。' },
      { by: 'tang_tang', text: '光看「第 9-11 轮连赢」这几个字，我都替她紧张。' },
    ],
  },
  {
    key: 's3', channel: 'sports', board: '综合体育', author: 'tang_tang', topic: 12,
    title: '冷门项目夺冠为什么没上热搜？为国际象棋鸣不平',
    createdAt: '2026-12-29T04:40:00Z', views: 260, shares: 0, likes: 5,
    content: '今天看到中新网的报道：当地时间 12 月 28 日，在土耳其进行的 2026 国际棋联快棋和超快棋世锦赛女子组快棋赛中，雷挺婕以 11 轮 8 胜 2 和 1 负积 9 分夺得冠军，成为继居文君、谭中怡之后又一位夺得该桂冠的中国棋手。她最后三轮接连战胜了小穆兹丘克、扎格尼泽和领头羊拉诺。\n\n我刷了一圈社交平台，感觉讨论度并不高，心里有点替她不平。国际象棋观赏门槛确实高，不能像球类那样一眼看懂，但「冷门」不该等于「不值得被看见」。当然，也可能只是我的信息茧房太厚。\n\n你们觉得国际象棋要怎样才更容易被更多人看见？是解说方式、赛事包装，还是学校里的普及？',
    comments: [
      { by: 'xiao_bei', text: '可能不是没上热搜，只是我们关注的信息流里没有。不过冷门项目确实需要更多曝光。', replies: [{ by: 'tang_tang', text: '希望这次夺冠能让更多人点进棋类内容看看。', to: 'xiao_bei' }] },
      { by: 'zhou_yuan', text: '我觉得解说方式挺关键的，门槛降下来才有人看。' },
    ],
  },
];

/** 热词：16 个，均能在帖子正文/标题中检索到；search_count 20–180，last_searched_at 在 12-28/29。 */
export const HOT_KEYWORDS = [
  { keyword: 'AI 法草案', searchCount: 176, lastSearchedAt: '2026-12-29T03:42:00Z' },
  { keyword: 'Claude 客户端', searchCount: 128, lastSearchedAt: '2026-12-29T02:55:00Z' },
  { keyword: 'Umber Finch', searchCount: 86, lastSearchedAt: '2026-12-29T03:18:00Z' },
  { keyword: '木马病毒', searchCount: 94, lastSearchedAt: '2026-12-29T01:28:00Z' },
  { keyword: 'AI 研究员', searchCount: 72, lastSearchedAt: '2026-12-29T02:30:00Z' },
  { keyword: 'VRChat', searchCount: 156, lastSearchedAt: '2026-12-29T00:46:00Z' },
  { keyword: 'GTA 6', searchCount: 118, lastSearchedAt: '2026-12-28T14:20:00Z' },
  { keyword: '哈利·波特', searchCount: 162, lastSearchedAt: '2026-12-29T05:02:00Z' },
  { keyword: '圣诞音乐', searchCount: 104, lastSearchedAt: '2026-12-29T04:35:00Z' },
  { keyword: 'M Stand', searchCount: 141, lastSearchedAt: '2026-12-29T03:18:00Z' },
  { keyword: '机器人奶茶', searchCount: 134, lastSearchedAt: '2026-12-29T02:08:00Z' },
  { keyword: '雷挺婕', searchCount: 109, lastSearchedAt: '2026-12-29T01:36:00Z' },
  { keyword: '光环', searchCount: 78, lastSearchedAt: '2026-12-28T20:15:00Z' },
  { keyword: '魔兽', searchCount: 82, lastSearchedAt: '2026-12-28T21:40:00Z' },
  { keyword: '精品咖啡', searchCount: 63, lastSearchedAt: '2026-12-29T04:50:00Z' },
  { keyword: '国际象棋', searchCount: 66, lastSearchedAt: '2026-12-29T00:58:00Z' },
];

/** 频道→用户关系（供脚本做完整性校验）。 */
export const CHANNEL_MEMBER_KEYS = Object.fromEntries(CHANNELS.map((c) => [c.key, c.members]));

/** 各频道帖子数目标。 */
export const CHANNEL_POST_TARGETS = { tech: 12, games: 10, musicfilm: 8, life: 8, sports: 4 };
