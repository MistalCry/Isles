# 群岛 Isles 设计系统（待确认）

> 版本：0.1.0  
> 状态：**已确认并落地（2026-12-30）**；Token 已写入 `frontend/src/styles/tokens.css`，P1 改版已完成。  
> 目标：只统一间距、圆角、阴影、按钮层级与空状态，并解决 P1 的加入按钮重复、导航高亮错误、空状态大面积留白、辅助小字对比度不足。  
> 约束：浅色底、深青绿主色、橙色点缀；无衬线中文字体；不做深色默认、不做紫色渐变、不做赛博朋克/霓虹风、不使用学院风衬线字体。

## 0. 工具结果与取舍

使用 `ui-ux-pro-max` 生成了方向与规范检索：

- 采用：**Minimalism & Swiss Style** 的克制层级、清晰网格、可见焦点、4.5:1 对比度要求、空状态必须有说明与行动、当前导航必须有明确激活态。
- 采用：**Chinese Simplified / Noto Sans SC** 作为中文无衬线参考；正文与标题统一无衬线。
- 弃用：生成器默认的玫红/蓝色板（`#E11D48`、`#FB7185`、`#2563EB`）与 `Inter / Playfair Display` 字体组合。原因：与现有品牌「深青绿 + 橙色」冲突，且 Playfair Display 属于衬线字体，违反本次约束。
- 弃用：检索到的深色社区、紫色社区配色。原因：本次明确不做深色默认与紫色方案。
- 动效：沿用克制的 150–250ms 状态过渡；不引入滚动叙事或 GSAP 依赖。

## 1. 品牌方向

- 浅色界面：页面底 `#f3f6f8`，卡片/侧栏 `#ffffff`，次级面 `#f7fafb`。
- 深青绿主色：`#14657a`，用于主按钮、激活导航、链接与关键图标。
- 橙色点缀：`#d9682f` 用于小面积强调（徽标、图标、装饰线、重点标记）；需要橙色文字或橙底白字按钮时使用更深的 `#b64a1c`，保证可读。
- 不使用大面积渐变、霓虹光晕、玻璃拟态或高饱和撞色。

## 2. 配色规范

### 2.1 基础与语义色

| Token | 色值 | 用途 | 对比度（相对背景） |
| --- | --- | --- | --- |
| `--isles-primary` | `#14657a` | 主按钮、激活导航、链接、焦点 | 白底 6.62:1；页面底 6.10:1；浅青底 5.80:1 |
| `--isles-primary-strong` | `#0f5062` | 主按钮 hover/active、强调标题 | 白底 8.96:1 |
| `--isles-primary-soft` | `#e6f2f5` | 激活导航底、轻量选中底 | 配 primary 文字 5.80:1 |
| `--isles-accent` | `#d9682f` | 橙色点缀、徽标、图标、装饰 | 白底 3.52:1，**不用于普通小字** |
| `--isles-accent-strong` | `#b64a1c` | 橙色文字、橙底白字按钮 | 白底 5.27:1；页面底 4.86:1；白字 5.27:1 |
| `--isles-accent-soft` | `#fdf0e8` | 橙色浅底、标签底 | 配 accent-strong 文字 |
| `--isles-bg` | `#f3f6f8` | 页面背景 | — |
| `--isles-surface` | `#ffffff` | 卡片、面板、输入框 | — |
| `--isles-surface-muted` | `#f7fafb` | 次级面板、代码底、输入区底 | — |
| `--isles-text` | `#1b2a33` | 标题、正文 | 白底约 14.5:1 |
| `--isles-text-secondary` | `#53656f` | 次要正文、说明 | 白底 6.07:1；页面底 5.59:1 |
| `--isles-text-muted` | `#596b75` | 辅助小字、占位符、时间、计数说明 | 白底 5.55:1；页面底 5.11:1；次级面 5.29:1；浅青底 4.86:1 |
| `--isles-text-inverse` | `#ffffff` | 深色底上的文字 | 配 primary 6.62:1；配 accent-strong 5.27:1 |
| `--isles-border` | `#e2eaee` | 分隔线、卡片描边 | 仅装饰 |
| `--isles-border-strong` | `#ccd9e0` | 输入框/次按钮描边、空状态虚线 | 仅装饰 |
| `--isles-success` | `#1c8a5b` | 成功填充、状态点 | 白底 4.34:1，小字改用 `--isles-success-text` |
| `--isles-success-text` | `#15734b` | 成功文字 | 白底 5.86:1；页面底 5.40:1 |
| `--isles-warning` | `#a8650f` | 警告填充、图标 | 白底 4.63:1 |
| `--isles-warning-text` | `#8a520b` | 警告文字 | 白底 6.38:1；页面底 5.88:1 |
| `--isles-danger` | `#bf3b3b` | 危险按钮、错误文字 | 白底 5.38:1；页面底 4.96:1 |
| `--isles-focus-ring` | `#14657a` | 键盘焦点轮廓 | 与背景 6.62:1 |

### 2.2 关键变化

1. **辅助小字对比度**：`--isles-text-muted` 从 `#7c8d97`（白底 3.43:1，页面底 3.16:1）调整为 `#596b75`（白底 5.55:1，页面底 5.11:1），达到 4.5:1。
2. **橙色可读性**：保留 `#d9682f` 作品牌点缀；新增 `--isles-accent-strong: #b64a1c` 供橙色文字和橙底按钮使用，避免白字对比度仅 3.52:1。
3. **语义色文字**：新增 `--isles-success-text`、`--isles-warning-text`，避免成功/警告小字在浅底上低于 4.5:1。
4. **不新增颜色**：不引入紫色、霓虹色或深色主题；深色遮罩沿用 `rgba(16, 32, 41, 0.56)`。

## 3. 字体与字号

### 3.1 字体

```css
--isles-font-family:
  'Noto Sans SC', 'PingFang SC', 'Microsoft YaHei', 'Source Han Sans SC',
  'HarmonyOS Sans SC', system-ui, -apple-system, 'Segoe UI', Roboto, Arial, sans-serif;
--isles-font-mono: 'JetBrains Mono', 'Cascadia Code', Consolas, 'Courier New', monospace;
```

- 正文、标题、按钮、表单、导航全部使用无衬线中文字体；不引入衬线字体。
- 不新增外链字体请求；优先使用系统已安装字体，`Noto Sans SC` 作为首选，Windows 无该字体时回退到微软雅黑。
- 代码、Markdown 代码块使用等宽字体，仅用于代码区域。

### 3.2 字号与行高

| Token | 字号 | 行高 | 用途 |
| --- | --- | --- | --- |
| `--isles-font-xs` | 12px | 1.4 | 时间、计数、辅助说明；不再使用 10/11px 正文 |
| `--isles-font-sm` | 13px | 1.5 | 辅助说明、表单提示、次级按钮 |
| `--isles-font-base` | 14px | 1.65 | 默认正文、导航、表单 |
| `--isles-font-md` | 16px | 1.5 | 卡片标题、区块标题 |
| `--isles-font-lg` | 18px | 1.4 | 页面内小节标题 |
| `--isles-font-xl` | 22px | 1.35 | 页面标题（移动端） |
| `--isles-font-display` | 28px | 1.25 | 页面标题（桌面端） |

字重只用 400 / 500 / 600 / 700；标题与激活态最多 600，避免全页粗体。数字计数建议使用 `font-variant-numeric: tabular-nums`。

## 4. 间距规范

以 4px 为基础网格，所有 margin / padding / gap 从以下阶梯取值：

| Token | 值 | 典型用途 |
| --- | --- | --- |
| `--isles-space-1` | 4px | 图标与文字、徽标内边距 |
| `--isles-space-2` | 8px | 紧凑元素间距、按钮组 |
| `--isles-space-3` | 12px | 表单行内间距、卡片内小分组 |
| `--isles-space-4` | 16px | 卡片内边距（紧凑）、移动端页面边距 |
| `--isles-space-5` | 20px | 卡片内边距（默认）、面板内边距 |
| `--isles-space-6` | 24px | 桌面页面边距、区块间距 |
| `--isles-space-8` | 32px | 大区块间距、空状态垂直内边距 |
| `--isles-space-10` | 40px | 页面级空状态（上限） |
| `--isles-space-12` | 48px | 页面首屏大间距 |
| `--isles-space-16` | 64px | 仅营销/落地页使用 |

布局约定：

- 页面边距：桌面 24px，移动端 16px。
- 区块间距：24px；卡片列表间距：16px；表单行间距：16px；按钮间距：8px 或 12px。
- 卡片内边距：默认 20px，紧凑 16px；侧栏面板 16px。
- 触控目标：主要按钮和移动端图标按钮最小 44×44px；桌面紧凑按钮视觉高度可 32–36px，但点击热区不小于 44px。

## 5. 圆角与阴影

### 5.1 圆角

| Token | 值 | 用途 |
| --- | --- | --- |
| `--isles-radius-sm` | 6px | 代码、标签、媒体缩略图、紧凑按钮 |
| `--isles-radius-md` | 10px | 按钮、输入框、下拉项、导航项 |
| `--isles-radius-lg` | 14px | 卡片、面板、弹窗 |
| `--isles-radius-pill` | 999px | 胶囊标签、状态徽标 |

### 5.2 阴影

| Token | 值 | 用途 |
| --- | --- | --- |
| `--isles-shadow-sm` | `0 1px 2px rgba(21, 44, 56, 0.06)` | 静态卡片、输入框聚焦前的轻层级 |
| `--isles-shadow-md` | `0 6px 18px rgba(21, 44, 56, 0.08)` | 下拉、Popover、悬浮面板 |
| `--isles-shadow-lg` | `0 18px 40px rgba(21, 44, 56, 0.14)` | 弹窗、抽屉、图片查看器 |

原则：能用 1px 边框表达层级时不用阴影；不在列表卡片上叠加多层阴影；不使用彩色发光阴影。

## 6. 按钮层级

| 层级 | 外观 | 用途 | 限制 |
| --- | --- | --- | --- |
| Primary | 深青绿底 `#14657a`，白字；hover `#0f5062` | 页面/面板内唯一主操作（发布、保存、登录、加入公开频道） | 每个视图区最多一个主按钮 |
| Secondary | 白底、`--isles-border-strong` 描边、`--isles-primary` 文字；hover 浅青底 | 次操作、取消、申请加入、筛选 | 可与 Primary 并排，但视觉弱于 Primary |
| Ghost / Text | 透明底、`--isles-text-secondary` 文字；hover `--isles-hover` | 卡片内轻操作、工具栏、更多菜单 | 不使用重描边 |
| Accent | 橙色 `#d9682f` 仅作点缀；文字/按钮使用 `#b64a1c` 底 + 白字 | 单个强调动作或徽标（如「精华」「AI 生成」） | 不与 Primary 争夺主操作；一个视图区最多一个橙色强调按钮 |
| Danger | `#bf3b3b` 底 + 白字，或危险文字按钮 | 删除、解散、注销 | 必须二次确认 |

尺寸：

- `sm`：高 32px，字号 13px，水平内边距 12px；用于卡片/推荐列表。
- `md`：高 36–40px，字号 14px，水平内边距 16px；默认。
- `lg`：高 44px，字号 15px，水平内边距 20px；移动端主操作、登录/注册。
- 状态：default / hover / active / focus-visible / disabled / loading；loading 时保留宽度并显示 spinner，不只变灰。

### 6.1 加入按钮统一

现状：`ChannelHeader.vue`、`ChannelView.vue`（两处）、`HotView.vue`、`UserCardPopover.vue` 各自实现加入/已加入/申请状态，导致文案、尺寸、状态不一致。设计系统约定统一为一个 `ChannelJoinButton`：

- 变体：`card`（推荐列表/卡片，`sm`，Primary 或 Secondary）、`header`（频道头部，`md`，Primary）、`inline`（频道介绍区/用户卡片，`md`，Secondary）。
- 状态：未加入 → Primary/Secondary「加入频道」；审批中 → Secondary loading/「申请中」；已加入 → success 文本标签或 Ghost「已加入」；未登录 → 点击后走登录引导。
- 私密/需审批频道使用 Secondary「申请加入」，不使用 Primary，避免误导为直接加入。
- 所有加入按钮保留统一的 `requireLogin`、防重复点击、成功后刷新频道/计数逻辑。

## 7. 导航激活态

规则：

- 当前页面只能有一个激活项；激活项使用 `--isles-primary-soft` 底、`--isles-primary` 文字与图标、600 字重，并在左侧加 3px 主色指示条（或等效的 2px 下划线），同时设置 `aria-current="page"`。
- 未激活项使用 `--isles-text-secondary`；hover 使用 `--isles-hover`；图标默认使用 `--isles-text-muted`（新色值 5.55:1）。
- 路由映射改为「路由 meta 的 `navKey`」而不是只比较 `route.name`：`/messages/:id` → 我的私信，`/channels/:id` → 我的频道/当前频道，`/my-posts` → 我的帖子，`/search` → 搜索，`/ai` → AI 对话，`/feed` → 频道动态，`/hot` → 热门讨论，`/notifications` → 通知。
- 同一时刻不允许两个入口同时高亮；切换路由、返回、深链进入时都按当前路由重新计算。
- 移动端抽屉复用同一套激活逻辑与视觉，不另写判断。

## 8. 空状态

所有空状态必须有「标题 + 说明 + 可选行动」，禁止只留大面积空白。

| 变体 | 内边距 | 图标/插画 | 标题 | 说明 | 用途 |
| --- | --- | --- | --- | --- | --- |
| `default` | 32px 24px | 40–48px | 16px / 600 | 13px，最大宽度 360px | 页面级空列表、搜索无结果 |
| `compact` | 20px 16px | 32–36px | 14px / 600 | 12–13px，最大宽度 280px | 卡片、右栏、会话列表、面板 |

- 页面级空状态最大宽度 440px，居中但不撑满整屏；不设置 `min-height: 60vh` 之类的大面积留白。
- 操作按钮与说明间距 12px；按钮层级遵循第 6 节（空状态通常用 Primary 或 Secondary，不用 Danger）。
- 移动端空状态内边距降为 24px 16px，图标缩小到 32–40px，文案不截断。

## 9. 响应式与无障碍

- 断点：移动端 ≤767px；平板 768–1023px；桌面 ≥1024px；宽屏参考 1440px。
- 375px：侧栏隐藏、使用顶部移动栏；页面边距 16px；按钮组可换行；长标题/长用户名 `overflow-wrap: anywhere`；不出现横向滚动；表格/代码块局部横向滚动。
- 1440px：侧栏 240px，内容最大宽度 1120px，页面边距 24px；不拉伸卡片到不可读宽度。
- 对比度：正文与辅助文字 ≥4.5:1；大字号 ≥3:1；状态不能只靠颜色区分。
- 焦点：所有可交互元素有 2px 主色轮廓 + 2px offset；不得移除 `:focus-visible`。
- 动效：150–250ms；尊重 `prefers-reduced-motion: reduce`。
- 图标：使用 Element Plus / SVG 图标，不用 emoji 充当图标。
- 每改完一页，必须在 375px 与 1440px 两个宽度自查：不遮挡、不溢出、当前导航高亮正确。

## 10. 本次改版范围（确认后执行）

只做 P1 统一，不做视觉大改版：

1. 更新 `frontend/src/styles/tokens.css`：辅助文字色、橙色可读色、语义文字色、间距/圆角/阴影/布局 token。
2. 新增共享 `ChannelJoinButton`，替换加入按钮重复实现。
3. 修正 `Sidebar.vue` 的激活路由映射与 `aria-current`，确保同一时刻只有一个高亮。
4. 调整 `EmptyState.vue` 的 default/compact 间距与图标尺寸，消除大面积空白。
5. 清理低于 4.5:1 的辅助小字用法（含 10/11px 文本、`--isles-text-muted` 旧值）。
6. 逐页做 375px / 1440px 自查并记录。

## 11. 待确认项

请确认以下四项后再改页面代码：

1. 配色：保留 `#14657a` 主色与 `#d9682f` 点缀；将辅助文字从 `#7c8d97` 改为 `#596b75`，新增橙色可读色 `#b64a1c`。
2. 字体：`Noto Sans SC / PingFang SC / Microsoft YaHei` 无衬线栈，不引入衬线字体。
3. 间距/圆角/阴影：4px 网格（4–64px）、圆角 6/10/14/999、阴影三档。
4. 范围：只做加入按钮统一、导航高亮修复、空状态留白与辅助文字对比度，不做整体视觉重做。

确认后按第 10 节执行；五个优化方向（私密附件 → 消息断线恢复 → 搜索性能 → AI 检索质量 → 多人语音）排在视觉改版之后。

## 12. 深色主题（2026-12-30 追加）

- 默认始终浅色；用户通过侧栏底部、移动端顶栏或登录/注册页右上角的主题按钮主动切换。偏好写入 `localStorage` 的 `isles.theme`（`light`/`dark`），不跟随系统 `prefers-color-scheme` 自动切换。
- 根节点同时写 `data-theme="light|dark"` 与 `class="dark"`；`public/theme-init.js` 在应用脚本前恢复偏好，避免深色用户看到浅色首屏闪烁。`color-scheme` 与 `meta[name=theme-color]` 同步切换。
- 深色底：页面 `#0b141a`、卡片 `#111f26`、次级面 `#16272f`、侧栏 `#0e1a21`；边框 `#22363f` / `#34505c`；正文 `#e6eef2`、次要 `#b6c7cf`、辅助 `#8fa5b0`（在以上底色上均 ≥5.9:1）。
- 深色主色改为可读的浅海青 `#5fb9cb`（文字/激活态），主按钮为浅青底 + 深色字 `#06181f`；橙色点缀 `#f09a66`；成功/警告/危险分别用 `#4ecb8c` / `#e6b45c` / `#f08a8a`，实心按钮统一深色字。新增 `--isles-accent-solid`、`--isles-danger-solid`、`--isles-danger-text`、`--isles-*-soft/border` 等语义 token，避免浅色底/白字在深色下失配。
- Element Plus 通过 `element-plus/theme-chalk/dark/css-vars.css` + `element.scss` 的 `html.dark:root` 覆盖主色浅色阶与遮罩；`--el-bg-color` 等继续引用 `--isles-*` 语义变量。新增界面必须使用 token，不直接写浅色十六进制。
