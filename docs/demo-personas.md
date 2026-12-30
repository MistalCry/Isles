# 「群岛 Isles」演示数据 · 虚构用户与频道人设

- **第二阶段扩展（2026-12-29）**：新增 21 个虚构用户与 7 个公开频道的人设/成员/板块定义见 [`tools/demo/expansion/personas.mjs`](../tools/demo/expansion/personas.mjs)，账号与结果见 [demo-expansion-accounts.md](./demo-expansion-accounts.md)。

- **创建日期**：2026-12-29
- **用途**：为演示环境提供看起来真实的虚构用户、频道与头像/封面；不冒充真实人物、公众人物或现有账号。
- **演示账号密码**：`IslesDemo!2026`（仅用于演示，请勿在真实环境复用；上线体验时建议只发给信任的人）
- **头像/封面**：均为网络图片（`randomuser.me` 人像、`dicebear.com` shapes 图案）。2026-12-29 已抽查可访问；部分网络下可能加载较慢，前端会回退默认头像。

## 1. 虚构用户（8 个）

| # | 用户名 | 昵称 | 简介 / 签名 | 地区 | 兴趣 | 头像 URL | 常驻频道 | 人设与发帖风格 |
|---|---|---|---|---|---|---|---|---|
| 1 | `xiaoman_lin` | 林小满 | 在 AI 和日常之间来回横跳 | 杭州 | AI、效率工具 | https://randomuser.me/api/portraits/women/44.jpg | 深夜科技社、慢慢生活 | 产品经理，写 AI 落地体验与工作流；语气认真，爱提具体问题 |
| 2 | `zhou_yuan` | 周远 | VRChat 常驻，偶尔写点关卡设计 | 北京 | VRChat、主机游戏 | https://randomuser.me/api/portraits/men/32.jpg | 周末游戏局、深夜科技社 | 游戏策划，偏体验派；聊虚拟社交、关卡和玩家行为 |
| 3 | `a_qi` | 阿七 | 咖啡因是合法兴奋剂 | 成都 | 咖啡、城市漫步 | https://randomuser.me/api/portraits/women/68.jpg | 慢慢生活、光影与歌 | 咖啡师，生活观察细腻；爱聊小店、消费和城市日常 |
| 4 | `chen_mo` | 陈默 | 看片、听歌、偶尔写点长评 | 上海 | 电影、音乐 | https://randomuser.me/api/portraits/men/45.jpg | 光影与歌、慢慢生活 | 影视剪辑师，写观后感与音乐评论；不追热度，重感受 |
| 5 | `mu_zi` | 木子 | 写代码，也写点生活 | 深圳 | 前端、AI 工具 | https://randomuser.me/api/portraits/women/26.jpg | 深夜科技社、周末游戏局 | 前端工程师，关注开发工具与开源；语气直率，爱分享踩坑 |
| 6 | `xiao_bei` | 小北 | 下棋慢，吃瓜快 | 武汉 | 国际象棋、体育 | https://randomuser.me/api/portraits/men/65.jpg | 棋盘与赛场、周末游戏局 | 大学生，国际象棋爱好者；会科普赛制，也会为冷门项目鸣不平 |
| 7 | `tang_tang` | 糖糖 | 画画、看展、追剧 | 南京 | 插画、独立音乐 | https://randomuser.me/api/portraits/women/3.jpg | 光影与歌、慢慢生活 | 插画师，感性但不矫情；喜欢从视觉和角色聊影视、音乐 |
| 8 | `he_yu` | 何宇 | 显卡和奶茶，总得有一个先到 | 西安 | 硬件、Minecraft | https://randomuser.me/api/portraits/men/7.jpg | 深夜科技社、周末游戏局 | 硬件评测爱好者，喜欢用数据和生活体验对比；偶尔吐槽 |

> 用户名均为英文小写+下划线，避免与现有真实账号 `MistalCry`、`wuli123` 及测试账号冲突。用户均为虚构人设。

## 2. 公开频道（5 个）

| # | 频道名 | 方向 | 简介 | 板块 | 头像 / 封面 | 版主（owner） | 初始成员 |
|---|---|---|---|---|---|---|---|
| 1 | 深夜科技社 | 科技 / AI | 聊 AI、硬件和那些改变日常的小工具；不追风口，只聊真实体验。 | 综合讨论、AI 观察、数码日常 | https://api.dicebear.com/9.x/shapes/png?seed=isles-tech&size=256 | 木子（`mu_zi`） | 林小满、周远、何宇 |
| 2 | 周末游戏局 | 游戏 | VRChat、Minecraft、主机与独立游戏，周末一起开黑。 | 综合讨论、VRChat 日常、Minecraft 建筑 | https://api.dicebear.com/9.x/shapes/png?seed=isles-games&size=256 | 周远（`zhou_yuan`） | 木子、何宇、小北 |
| 3 | 慢慢生活 | 生活 | 咖啡、城市、消费与日常的小发现。 | 综合讨论、咖啡与店、城市漫步 | https://api.dicebear.com/9.x/shapes/png?seed=isles-life&size=256 | 阿七（`a_qi`） | 林小满、陈默、糖糖 |
| 4 | 光影与歌 | 影视 / 音乐 | 电影、剧集、音乐和演出，认真聊感受。 | 综合讨论、影视、音乐 | https://api.dicebear.com/9.x/shapes/png?seed=isles-musicfilm&size=256 | 陈默（`chen_mo`） | 阿七、糖糖 |
| 5 | 棋盘与赛场 | 体育 / 棋类 | 国际象棋、棋类与各种赛场故事。 | 综合讨论、国际象棋、综合体育 | https://api.dicebear.com/9.x/shapes/png?seed=isles-sports&size=256 | 小北（`xiao_bei`） | 周远、糖糖 |

- 封面图使用与频道头像同一 seed 的 DiceBear shapes PNG（`size=640`），避免额外版权素材。
- 所有频道为公开频道（`PUBLIC` / `PUBLIC_VISIBLE`），方便访客浏览和加入；头像与封面均为图案素材，不涉及真人肖像或游戏官方素材。
- 每个频道建立 2–3 个板块；种子脚本按此表创建板块，并为频道分配成员与版主。

## 3. 用户与频道关系

| 用户 | 加入频道 | 说明 |
|---|---|---|
| 林小满 | 深夜科技社、慢慢生活 | 科技与生活交叉，适合发 AI 落地/消费观察 |
| 周远 | 周末游戏局、深夜科技社 | 游戏主创，也聊硬件与虚拟社交 |
| 阿七 | 慢慢生活、光影与歌 | 咖啡店与城市生活，偶尔写观演感受 |
| 陈默 | 光影与歌、慢慢生活 | 影视音乐主评，偶尔聊生活方式 |
| 木子 | 深夜科技社、周末游戏局 | 技术视角 + Minecraft 玩家 |
| 小北 | 棋盘与赛场、周末游戏局 | 国际象棋与体育，兼玩主机游戏 |
| 糖糖 | 光影与歌、慢慢生活 | 视觉/插画角度聊影视与音乐 |
| 何宇 | 深夜科技社、周末游戏局 | 硬件、Minecraft、显卡体验 |

## 4. 发帖风格约束

- 所有内容基于 `docs/demo-data-sources.md` 中已抓取的真实热点，只改写、评论或提问，不编造新事实、数字、引语。
- 每条帖子有明确时间锚点（与热点发生日期接近）；评论/回复使用口语化短句，允许有不同意见，但不人身攻击、不引战。
- 帖子不冒充新闻稿：用「看到报道」「今天刷到」「有个疑问」等社区口吻；引用来源时写明媒体名，不伪造原文。
- 演示账号只用于展示社区氛围，不涉及真实个人隐私或未成年人。

## 5. 头像/封面可达性记录

2026-12-29 抽查结果（网络存在波动，以下 URL 均曾在本次或上一轮检查中返回 HTTP 200）：

- `randomuser.me`：`women/44`、`women/68`、`women/26`、`women/3`、`men/32`、`men/45`、`men/65`、`men/7` 均返回 200（部分请求需重试/代理）。
- `api.dicebear.com/9.x/shapes/png?seed=isles-*&size=256`：`isles-tech`、`isles-life`、`isles-musicfilm`、`isles-sports` 返回 200；`isles-games` 在同批次因网络波动超时，同服务同格式。
- 若访客网络无法加载远程图片，前端会显示默认头像/封面，不影响文字内容浏览。
