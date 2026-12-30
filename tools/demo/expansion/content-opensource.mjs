/**
 * 第二阶段扩展内容：opensource（开源与效率）频道 10 条帖子。
 *
 * 事实来源：tools/demo/expansion/research-brief.md 第七章（7.1–7.10），
 * 以及 CONTENT-ASSIGNMENT.md §7 的最终 topic / 作者 / 板块 / 时间约束。
 * 所有帖子均为虚构用户（personas.mjs 的 opensource 成员）的第一人称讨论，
 * 不冒充真实人物；数字、人名、日期与口径严格按简报转述，未添加简报之外的细节。
 *
 * 口径提醒（写作时已遵守）：
 * - deepin 27 是前瞻/路线图，不是已交付版本；
 * - Droidmony、PocketNT 为开发者/项目自述经 IT之家转述，未独立验证；PocketNT 是用户模式 NT 内核，不是完整 Windows；
 * - DeepSeek V4.1 Flash 改进版于 12 月 14 日发布，训练同时使用英伟达与华为芯片；「中芯 Q3 开工率 97%」是全厂数据，
 *   「2027 年超 200 万颗」是路透报道的华为目标；
 * - DeepSeek 12 月第 10 次故障为 IT之家统计口径，原因未公布；
 * - AI 就业研究不要读成确定因果；Anthropic 回应为公司官方说法。
 */
export const POSTS = [
  // ───────────────────────── deepin-27-agent-os（置顶话题，2 条） ─────────────────────────
  {
    key: 'os1', channel: 'opensource', board: '开源项目', author: 'dev_yan', topic: 'deepin-27-agent-os', pinned: true,
    title: 'deepin 27 前瞻 Agent OS：文件改动先列清单再落盘，这套权限设计能落地吗？',
    createdAt: '2026-12-29T08:24:00Z', views: 760, shares: 15, likes: 6,
    content: 'IT之家 12 月 29 日报道，deepin 12 月 28 日放出 deepin 27 前瞻：要做一套叫 Agent OS 的安全底座，让各种 Agent 拿到系统能力，同时权限可追踪、可撤销。注意这是前瞻，不是已经能装上的版本。\n\n我做过几年桌面端，最感兴趣的是「控制面与执行面分离」：控制面管身份、授权、调度和审计，不直接动文件；执行面在沙箱里跑，把证据写进任务账本。Agent 改文件先进隔离层，完成后生成变更清单等人确认，像极了 review 代码。\n\n记忆分事件、摘要、偏好、派生四层，默认只存本机，审计用哈希链。第三方 Agent 要靠 Skill 和 MCP 接入，ChatGPT、Claude、WorkBuddy、QwenWork 这些只是「未来可在授权后使用」的规划，五大 SIG 和三阶段还在纸面上。\n\n如果 deepin 27 真按这个交付，你愿意把日常桌面交给 Agent 吗？最想先让它接手什么？',
    comments: [
      { by: 'geek_qi', text: '双空间隔离这点最戳我，之前让 Agent 收拾下载目录，它顺手把我改过的配置也动了。', replies: [{ by: 'dev_yan', text: '所以变更清单得能展开到文件级别，别只给一句「已优化」。', to: 'geek_qi' }] },
      { by: 'world_lin', text: '四层记忆只存本机我挺喜欢，就是不知道换个桌面环境还认不认。' },
      { by: 'ai_observer', text: '先别急着夸，前瞻到真正交付中间能砍掉多少东西，才是看点。' },
    ],
  },
  {
    key: 'os2', channel: 'opensource', board: 'AI 与工作', author: 'world_lin', topic: 'deepin-27-agent-os', pinned: false,
    title: '敢把系统权限交给 Agent 吗？我更在意变更清单会不会变成无脑点确认',
    createdAt: '2026-12-29T08:38:00Z', views: 430, shares: 6, likes: 5,
    content: '上午看到 deepin 27 前瞻 Agent OS 的报道（IT之家 12 月 29 日，deepin 12 月 28 日发布前瞻），我第一反应是既心动又警惕。我平时用 AI 整理素材、写点小脚本，最怕的不是它慢，而是它自作主张改了我桌面上的东西，还找不到是哪一步改的。\n\n这个前瞻里说，用户桌面和「智行空间」隔离，Agent 改文件先放隔离层，任务完成后生成变更清单，用户确认才写入真实环境；主动预办默认只读预演，高风险操作没人响应就自动拒绝。听着像给 Agent 套了个审批流，但一次任务改几十个文件时，清单会不会长到没人看，最后变成无脑点确认？\n\n还有第三方接入这件事。deepin 说不跟现有 Agent 竞争，要做统一基础设施，可 ChatGPT、Claude 这些厂商凭什么把自己的手脚交给别人的系统管？\n\n你们敢把系统权限交给 Agent 吗？最担心它动到什么？',
    comments: [
      { by: 'indie_mao', text: '变更清单如果一次几十个文件，我大概率看都不看就点确认了。', replies: [{ by: 'world_lin', text: '对，清单再长也得让人看得懂，不然就是走个形式。', to: 'indie_mao' }] },
      { by: 'dev_yan', text: '第三方 Agent 买不买账，最后看的是用户量，不是接口写得多漂亮。' },
      { by: 'xiaoman_lin', text: '只读预演这个我喜欢，先把要改什么列出来，心里有底。' },
    ],
  },

  // ───────────────────────── deepseek-v41-ascend（2 条） ─────────────────────────
  {
    key: 'os3', channel: 'opensource', board: 'AI 与工作', author: 'ai_observer', topic: 'deepseek-v41-ascend', pinned: false,
    title: 'DeepSeek 训练环节用上华为芯片：从推理走到训练，这一步分量有多重？',
    createdAt: '2026-12-29T07:06:00Z', views: 680, shares: 12, likes: 6,
    content: '早上刷到 IT之家 12 月 29 日编译的日经中文网报道：DeepSeek 12 月 14 日发布的 V4.1 Flash 改进版，训练环节同时用了英伟达和华为芯片，此前华为芯片主要只用于推理。DeepSeek 未直接置评，这是日经的转述。\n\n我平时爱抠口径：徐直军 12 月 11 日说 2026 年昇腾出货已破 100 万颗，计划五年翻十倍；路透说的「2027 年超 200 万颗」是明年目标，不是今年。IDC 数据显示 2026 年上半年华为在中国数据中心 AI 芯片份额 28%，英伟达 34%；中芯国际 Q3 开工率 97% 是全厂数据，不是昇腾专用。\n\nDeepSeek 12 月 1 日还公开了用昇腾提升推理效率的软件，月之暗面、稀宇科技也在推理侧和华为合作。推理是把模型跑起来，训练才是从头养大它，意义大得多，但具体分工和效率，报道没展开。\n\n从推理走到训练，你觉得最难的是软件生态、互联，还是良率？',
    comments: [
      { by: 'mu_zi', text: '我每天用 API，最直观的还是延迟和价格，卡是谁家的真感觉不出来。', replies: [{ by: 'ai_observer', text: '所以报道才说要等更多细节，训练侧到底怎么分工还没讲。', to: 'mu_zi' }] },
      { by: 'he_yu', text: '97% 是整厂开工率这个提醒太重要了，很多转述都直接写成昇腾专用。', replies: [{ by: 'ai_observer', text: '对，口径一混，数字就变成另一层意思了。', to: 'he_yu' }] },
      { by: 'dev_yan', text: '训练能混用两种芯片，软件栈的适配工作量恐怕才是大头。' },
    ],
  },
  {
    key: 'os4', channel: 'opensource', board: '开发工具', author: 'mu_zi', topic: 'deepseek-v41-ascend', pinned: false,
    title: '每天调 DeepSeek API 写代码，它训练用哪家芯片我为什么在意',
    createdAt: '2026-12-29T07:18:00Z', views: 360, shares: 3, likes: 4,
    content: '早上通勤时看到日经的报道（IT之家 12 月 29 日编译）：DeepSeek 12 月 14 日发布的 V4.1 Flash 改进版，训练环节同时用了英伟达和华为芯片。作为每天调 API 写代码的人，我对昇腾最直接的记忆，是 DeepSeek 12 月 1 日公开的那套推理优化软件。\n\n我平时用 DeepSeek 做代码补全和批处理脚本，说实话分不出后端跑在哪张卡上。但训练不一样：推理可以慢慢适配，训练要整跑一遍，某个算子不合适，代价比推理大得多。报道说此前华为芯片主要用于推理，这次是训练环节同时用两家，我觉得信号意义大于我们用户马上能感知的变化。\n\n至于开工率、出货目标那些数字，口径各不相同，我就不硬凑在一起算了。\n\n也在用 DeepSeek 写代码的朋友，V4.1 Flash 改进版你们试了吗，体感有变化吗？',
    comments: [
      { by: 'dev_yan', text: '同为写代码的，我更关心工具链和文档跟不跟得上，别让开发者自己踩坑。', replies: [{ by: 'mu_zi', text: '是的，文档和报错信息不友好，踩坑成本全在下游。', to: 'dev_yan' }] },
      { by: 'he_yu', text: '推理适配还能慢慢磨，训练要重跑，试错成本完全是另一个量级。' },
      { by: 'ai_observer', text: 'V4.1 Flash 改进版不是全新旗舰，体感变化可能没那么大，别期待过高。' },
    ],
  },

  // ───────────────────────── deepseek-outage-dec29（1 条） ─────────────────────────
  {
    key: 'os5', channel: 'opensource', board: '综合讨论', author: 'he_yu', topic: 'deepseek-outage-dec29', pinned: false,
    title: 'DeepSeek 一下午两次性能下降：据 IT之家统计，12 月已十次故障',
    createdAt: '2026-12-29T09:12:00Z', views: 540, shares: 8, likes: 5,
    content: '下午正用 DeepSeek 的 API 跑批量脚本，结果卡住不动，我还以为是自家网络抽风。刷到 IT之家 12 月 29 日的报道才知道，状态页显示北京时间 15:25 到 15:59 网页和 API 性能下降约 34 分钟；刚恢复不久，16:41 又出问题，到 17:09 才解决，约 28 分钟。受影响的有 V4 Pro API、V4.1 Flash API 和对话服务。\n\n报道里说，按 IT之家统计，这是 DeepSeek 12 月第十次较严重的故障，此前故障时长都低于 15 分钟。注意这是媒体口径，状态页只标了「已解决」，原因、受影响用户范围、请求失败比例都没公布。\n\n我平时折腾硬件，总觉得状态页变绿就没事了，可一个月十次、还专挑下午干活的时候，实在很难当偶然。\n\n你们会给常用模型配个备用 API 吗？还是干脆把关键任务拆开，不押在一家？',
    comments: [
      { by: 'dev_yan', text: '下午我也卡了一会儿，还以为是公司网络，结果同事说 API 也出问题了。', replies: [{ by: 'he_yu', text: '哈哈，同款怀疑人生，第一反应永远是先怪自己网线。', to: 'dev_yan' }] },
      { by: 'xiaoman_lin', text: '我们产品接的就是 V4.1 Flash API，这种半小时的抖动对客服场景挺要命。', replies: [{ by: 'he_yu', text: '所以我现在只敢把非关键任务放上去，关键的还是得多留一手。', to: 'xiaoman_lin' }] },
      { by: 'ai_observer', text: '状态页只写已解决不写原因，这种透明程度确实不太够。' },
    ],
  },

  // ───────────────────────── droidmony-harmonyos-android（2 条） ─────────────────────────
  {
    key: 'os6', channel: 'opensource', board: '开源项目', author: 'geek_qi', topic: 'droidmony-harmonyos-android', pinned: false,
    title: '在安卓里以应用形式跑 HarmonyOS 7？Droidmony 这个开源项目有点意思',
    createdAt: '2026-12-29T09:20:00Z', views: 610, shares: 11, likes: 6,
    content: '作为一个看见系统更新就想点的人，今天在 IT之家刷到 Droidmony 时还是愣了一下：开发者 OpenHarmony810 开源了这个项目，让 Android 手机直接以应用形式运行 HarmonyOS 7。按开发者自己的说法，几乎以原生速度运行，不用刷机、不用 Root，也不用虚拟机。\n\n报道提到它支持 120Hz 高刷和 GPU 加速，能手动装 HAP 应用，目前只适用于骁龙平台，还能让设备「变身」Pura 70 Pro+ 或 MateBook Pro。不过这些是开发者自述，经 IT之家转述，未经独立验证，稳定性和兼容性都是未知数。\n\n我玩过几年刷机，看到「在安卓上套一个鸿蒙」，第一反应不是能不能跑，而是授权和法务风险怎么算，以及这种方案对相机、传感器这些硬件的调用能到什么程度。\n\n如果真能当备用机的第二系统玩，我大概会找台旧骁龙试试。你们觉得这是炫技，还是有真实需求？',
    comments: [
      { by: 'indie_mao', text: '「几乎原生速度」这五个字我先打个折，兼容层的东西上手才知道。', replies: [{ by: 'geek_qi', text: '对，所以我想找台旧骁龙自己试试，光看描述不算数。', to: 'indie_mao' }] },
      { by: 'dev_yan', text: '授权和法务风险没人提，这点比性能更值得追问。' },
      { by: 'mu_zi', text: '能装 HAP 是我没想到的，等于把应用生态也带进来了？' },
    ],
  },
  {
    key: 'os7', channel: 'opensource', board: '开发工具', author: 'indie_mao', topic: 'droidmony-harmonyos-android', pinned: false,
    title: '兼容层的老问题：Droidmony 说几乎原生速度，可边界在哪',
    createdAt: '2026-12-29T09:28:00Z', views: 300, shares: 2, likes: 4,
    content: '下午看到 Droidmony 的消息（IT之家 12 月 29 日报道）：在 Android 上以应用形式运行 HarmonyOS 7，不用刷机、Root 或虚拟机，支持 120Hz 和 GPU 加速，还能装 HAP，目前只限骁龙设备。先说清楚，这些是开发者自述，未经独立验证。\n\n我一个人做游戏，对「兼容层」三个字特别敏感：Wine、Proton 这类项目走了很多年才把一部分场景跑顺；兼容层的边界往往比宣传窄，输入、音频、图形、外设，总有一环让你回到原系统。开发者称「几乎原生速度」，可「几乎」是多少、游戏这种重图形负载行不行，报道没提。\n\n还有两个问题：HarmonyOS 7 的授权允不允许这么用，法律风险谁担；这东西是给开发者做测试，还是给普通人当日常系统？如果是后者，稳定性不够就是灾难。\n\n要是我有台闲置的骁龙备用机，大概会装来玩两天，主力机肯定不动。你们会试吗？',
    comments: [
      { by: 'geek_qi', text: '我就是那个会拿备用机试的人，装坏了也不心疼。', replies: [{ by: 'indie_mao', text: '等你试完发个帖，我最想知道游戏能不能跑起来。', to: 'geek_qi' }] },
      { by: 'world_lin', text: '如果只是拿来演示或者做测试，我觉得挺香的，日常用还早。' },
      { by: 'dev_yan', text: '授权问题不解决，这类项目很难从极客玩具变成正经工具。' },
    ],
  },

  // ───────────────────────── pocketnt-0-2-9（1 条） ─────────────────────────
  {
    key: 'os8', channel: 'opensource', board: '开源项目', author: 'geek_qi', topic: 'pocketnt-0-2-9', pinned: false,
    title: '手机免 root 跑未修改的 Windows 程序：PocketNT 0.2.9 更新了',
    createdAt: '2026-12-29T07:52:00Z', views: 590, shares: 10, likes: 5,
    content: '下午刷到 IT之家 12 月 29 日报道，开源项目 PocketNT 更新到 0.2.9：免 root、无虚拟机，把未经修改的 Windows 程序和微软自家 DLL 加载进普通 Android 进程里跑。它不是完整 Windows，而是「用户模式 NT 内核」。\n\nARM64 程序直接在手机 CPU 上跑，系统调用由 PocketNT 接管；x64 和 32 位 x86 借 Windows 11 for Arm 的 Prism 转换器。图形靠 Vulkan 在手机 GPU 上跑 Direct3D 11，能跑 Edge、VS Code、LibreOffice 等，GitHub 上已有 1.9K Star。\n\n0.2.9 补了不少体验：开始菜单松手后能继续滑、新增「最近添加」；桌面占用少约 30 MB；游戏能自定义屏幕按键，还能拿到 512 MB 到 1 GB 显存。\n\n兼容性和稳定性都是项目方口径，没独立验证。你最想在手机上跑哪个 Windows 程序？',
    comments: [
      { by: 'he_yu', text: '跑 VS Code 和 Edge 确实有点东西，但 1 GB 显存能开几个网页啊。', replies: [{ by: 'geek_qi', text: '所以别当主力机用，通勤路上改两行代码、看看文档还行。', to: 'he_yu' }] },
      { by: 'indie_mao', text: '我最想跑的是老游戏，不知道 Vulkan 转 D3D11 的兼容性怎么样。' },
      { by: 'mu_zi', text: '用户模式 NT 内核这个说法挺准确，至少不是拿模拟器糊弄人。' },
    ],
  },

  // ───────────────────────── ai-jobs-entry-level（1 条） ─────────────────────────
  {
    key: 'os9', channel: 'opensource', board: 'AI 与工作', author: 'ai_observer', topic: 'ai-jobs-entry-level', pinned: false,
    title: 'WSJ 说初级程序员招聘显著减少，资深更稳：入行窗口还开着吗？',
    createdAt: '2026-12-29T07:26:00Z', views: 480, shares: 7, likes: 5,
    content: '午休时把 IT之家 12 月 29 日编译的《华尔街日报》12 月 28 日文章读了两遍。MIT 经济学家 Lindsey Raymond 与微软研究院的 Eleanor Dillon 分析了一批科技公司推出 AI 工具后的招聘变化：初级程序员招聘显著减少，高级程序员保持稳定，更偏爱经验丰富、学历高的人。\n\n我觉得重点不是「AI 抢工作」，而是边界：报道没给样本和方法，正文用的是「显著减少」而非「暴跌」，也证明不了是 AI 直接导致。文章还提到，基础设施工程师这类低编程强度岗位基本没受冲击，关键看 AI 接手了哪部分活。\n\n另一组数字挺反差：截至 11 月，美国建筑业今年新增就业约 10 万个，非住宅建筑企业和承包商新增 11.1 万个岗位；前 10 个月数据中心建设支出同比增长 53%。一边是初级技术岗收缩，一边是工地缺人。\n\n如果你现在带新人，还会建议从初级程序员入行吗？你觉得 AI 接手了你工作里的哪块？',
    comments: [
      { by: 'xiaoman_lin', text: '我在小团队带过实习生，AI 确实把写样板代码那部分吃掉了，但需求梳理反而更缺人。', replies: [{ by: 'ai_observer', text: '对，文章里「看 AI 接手了哪部分」这句我觉得是关键。', to: 'xiaoman_lin' }] },
      { by: 'mu_zi', text: '看完有点焦虑，但转念一想，我们公司招人难也是真的，来应聘的初级越来越少。', replies: [{ by: 'ai_observer', text: '样本和方法没披露，先别把一篇报道当成定论。', to: 'mu_zi' }] },
      { by: 'he_yu', text: '数据中心那边缺人是实打实的，我同学在工地做机电，今年项目排得满满的。' },
    ],
  },

  // ───────────────────────── anthropic-claude-desktop-test（1 条） ─────────────────────────
  {
    key: 'os10', channel: 'opensource', board: 'AI 与工作', author: 'xiaoman_lin', topic: 'anthropic-claude-desktop-test', pinned: false,
    title: 'Claude Desktop 测试有后续了：Anthropic 说已关闭并开始删数据',
    createdAt: '2026-12-29T09:50:00Z', views: 700, shares: 13, likes: 6,
    content: '之前频道里聊过的 Claude Desktop 设备扫描，今天等到了 Anthropic 的回应（IT之家 12 月 29 日报道）。Anthropic 称，这项反欺诈测试在 12 月 15 日到 27 日运行，现已关闭并开始删数据。\n\n几个口径：测试只覆盖使用 Claude Desktop 的不到 10% 个人账号（Free、Pro、Max、Ultra），Team、Enterprise 不受影响；Anthropic 说没读聊天或文档，但承认测试代码访问范围超出实际所需，可能触及更广数据。\n\n采集项包括设备标识、硬件、系统版本、磁盘加密、杀毒、网络类型、地区、时区、语言，以及是否被远程访问或由企业、学校管理；部分标识符哈希后发送。iOS、Android 端也有类似代码，现已关闭；桌面稳定版 20.3155.2 已移除。\n\n反欺诈我能理解，但「访问范围超出所需」这句承认分量不轻。你查过客户端版本了吗？',
    comments: [
      { by: 'zhou_yuan', text: '我先把客户端更到最新了，虽然我用的不是 Claude Desktop，图个安心。', replies: [{ by: 'xiaoman_lin', text: '哈哈，不是桌面版也查一下版本号，移动端之前也有类似代码。', to: 'zhou_yuan' }] },
      { by: 'dev_yan', text: '「代码访问范围超出测试所需」这句承认挺关键的，等于说能力边界比实际用到的更宽。', replies: [{ by: 'xiaoman_lin', text: '是的，能做什么和实际做了什么，是两回事。', to: 'dev_yan' }] },
      { by: 'geek_qi', text: '稳定版 20.3155.2 已经移除了，我看了眼自己的版本，松了口气。' },
    ],
  },
];
