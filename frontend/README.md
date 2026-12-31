# 群岛 Isles · 前端

群岛（Isles）社交频道平台的 Web 前端。接口契约见
[`docs/05-API设计.md`](../docs/05-API设计.md)。

## 技术栈

| 项 | 选型 |
| --- | --- |
| 框架 | Vue 3.5 + TypeScript 5.9 + Vite 7 |
| 路由 / 状态 | Vue Router 4 / Pinia 3 |
| UI | Element Plus 2（按需引入）+ 设计令牌（`styles/tokens.css`，浅色 / 深色双主题） |
| 请求 | Axios（统一错误信封、JWT 拦截器、401 单飞刷新） |
| 实时 | `@stomp/stompjs`（私信 / 通知 / 语音房信令） |
| 内容安全 | marked + DOMPurify（Markdown 渲染净化，原始 HTML 转义、链接白名单） |
| 国际化 | vue-i18n，简体中文 / English，文案源 `tools/i18n/catalog.json` 生成 |

## 开发命令

```bash
pnpm install       # Node >= 20.19
pnpm dev           # 开发服务器 http://127.0.0.1:5173，代理 /api、/uploads、/ws 到后端 8080
pnpm build         # vue-tsc 类型检查 + 生产构建
pnpm type-check    # 仅类型检查
pnpm test          # Vitest（2026-12-31：74 个 spec 文件、403 个用例全过）
pnpm lint          # ESLint
```

后端换端口时用 `VITE_API_TARGET=http://127.0.0.1:8082 pnpm dev`。
后端未启动时页面不白屏：各数据视图有加载骨架 / 空状态 / 错误重试三态。

## 页面与路由

| 路由 | 页面 |
| --- | --- |
| `/feed`、`/hot` | 频道动态、热门讨论（统一无限滚动 + 加载更多兜底） |
| `/ai` | AI 对话（流式、深度思考尾随三行、来源默认三条可展开、引用标题链接） |
| `/channels/:id` | 频道页（板块、置顶、帖子流、加入、应用卡片） |
| `/channels/:id/voice-room`、`/channels/:id/apps/:appId` | 语音房、频道应用 |
| `/posts/:id` | 帖子详情（正文 / 媒体 / 引用卡片 / 编辑历史 / 评论） |
| `/search` | 搜索（综合 / 频道 / 帖子，计数与关键词高亮） |
| `/my-channels`、`/my-posts` | 我的频道（搜索 / 排序）；我的帖子（搜索 / 状态筛选 / 排序 / 分页） |
| `/messages`、`/notifications`、`/friends` | 私信、通知中心、好友 |
| `/manage/:channelId/*` | 频道管理中心（成员 / 板块 / 内容 / 数据 / 举报 / 助手设置等） |
| `/admin/*` | 平台后台（总览 / 平台设置分组导航与搜索 / 用户与频道治理 / AI 模型与代理 / 审计） |
| `/login`、`/register`、`/invites/:token` | 登录 / 注册 / 邀请接受 |

## 约定

- 颜色一律走 `--isles-*` 设计令牌，浅色与深色主题同等适配，不写死浅色值。
- 文案走 i18n key：改 `tools/i18n/catalog.json` 后运行
  `python tools/i18n/i18n_tool.py gen` 生成语言包，不要直接改生成的 `zh-CN.ts` / `en-US.ts`；
  文案守卫测试会校验 key 对齐、引用存在与无硬编码中文。
- 列表统一规范：信息流无限滚动 + 按钮兜底，加载失败保留已加载内容并提供重试；
  管理与检索类列表用分页。
