# 群岛接口、实时与故障回归

这里的 21 个 Node 脚本使用 HTTP、SSE、WebSocket 和部分 MySQL 断言。浏览器操作、真实媒体流和线上压测另行验收。最近一次结果见[质量审查](../../docs/16-质量审查与优化建议.md)。

## 环境与副作用

仅使用一次性本机环境。准备独立的 MySQL 8、后端、上传目录、测试超管和模型配置，避免连接开发库、共享环境、生产环境或计费服务。不要并行运行。脚本会创建用户和内容、修改全站配置、审批、封禁、解散频道、更新模型默认值或短暂改表名。退出时的清理不能代替丢弃测试库。

1. 后端使用测试库 `isles_review`，指定 `DB_URL`、`DB_USERNAME`、`DB_PASSWORD`、`UPLOAD_DIR`、`JWT_SECRET` 和 `AI_API_KEY_SECRET`。只监听回环地址，启用本地配置，关闭外部模型，不复用真实密钥。用 `PLATFORM_ADMIN_USERNAMES` 指定测试用户名并注册该账号。使用空库让 Flyway 迁移。测试需要可直接调用的 `mysql` 客户端。
2. 启动 `node tools/mock-openai/server.mjs 1235`。为搜索测试提供本机 SearXNG 或具备对应查询结果的兼容模拟端点。模拟端点只验证结构、路由、计费与降级。视觉回归要求起始时无默认视觉模型。助手回落测试在空库创建临时默认模型，已有默认模型时会调用它。
3. 主套件仅在隔离后端设置 `RATE_LIMIT_ENABLED=false`。启动参数加 `"--app.agent.tick-cron=-" "--app.ai.task-cron=0/4 * * * * *" "--app.apps.activity-reminder-cron=0/4 * * * * *"`。通知与定时任务检查至少留出两个扫描周期。
4. 在运行 Node 的终端显式设置 `ADMIN_USERNAME`、`ADMIN_PASSWORD`、`E2E_DB_USERNAME`、`E2E_DB_PASSWORD`，凭据通过本机环境注入。核对服务和数据库指向同一测试环境。下例为 PowerShell，端口按实际修改。

```powershell
$env:BASE_URL = 'http://127.0.0.1:8082/api/v1'
$env:MOCK_URL = 'http://127.0.0.1:1235'
$env:SEARX_URL = 'http://127.0.0.1:8888'
$env:MOCK_SEARCH = '1'
$env:E2E_DB_HOST = '127.0.0.1'
$env:E2E_DB_PORT = '3307'
$env:E2E_DB_NAME = 'isles_review'
$env:REMINDER_WAIT_MS = '10500'
$env:TICK_WAIT_MS = '11000'
```

直连数据库的脚本通过 [fixture.mjs](lib/fixture.mjs) 校验本机地址和库名后缀，禁止默认连开发库。账号及搜索专项限定 `isles_review`。这些检查无法确认后端自己的连接目标，运行前仍须核对。不要将管理员密码或数据库密码写进仓库或命令行参数。

## 执行次序

在仓库根目录执行 `node tools/e2e/<脚本名>.mjs`。按下表顺序逐个运行，检查退出码、失败、跳过与清理日志。

| 分组 | 脚本名 | 核对重点 |
| --- | --- | --- |
| 首先执行 | web-search-regression | 进程内搜索配额需初始为零。验证中英文样本、退还配额、降级及来源 |
| 账户与后台 | account-regression、admin-console-audit | 禁用、过期、权限、本人导出与注销、配置、举报处置及置顶 |
| 代理 | agent-model-interval-regression、agent-regression、agent-research-regression | 模型、间隔、产出、暂停、研究资料。最后一个可用 MOCK_SEARCH=1 自建样本 |
| AI | ai-search-regression、ai-task-dissolve、ai-tools-regression、ai-vision-regression | 搜索策略与预算、解散后停止任务、工具和视觉兜底 |
| 主流程 | api-e2e、apps-regression、assistant-model-regression | 注册至举报、应用、语音信令、活动提醒及助手回落 |
| 社区与媒体 | content-regression、feature-audit、media-regression、permissions-audit | 浏览去重、内容、互动、上传删除、权限及私密频道 |
| 消息与用户 | realtime-check、report-regression、user-ai-regression | STOMP 鉴权、私信、免打扰、通知、举报原因、个人内容和会话范围 |
| 最后执行 | wordfilter-failclosed | 临时重命名 sensitive_words，校验阻断、恢复和重新发布。中断后检查原表与备份表状态 |

部分断言按环境跳过。未配置模型时 api-e2e 省略 AI 流程。缺少 MySQL 客户端、搜索服务或转换工具会影响部分断言。负向回归应同时核对 HTTP 状态和业务码，数据库断言优先读结构化字段。

## 独立专项

- 登录限流用新进程打开 `RATE_LIMIT_ENABLED=true`，单独设置 `E2E_CHECK_RATE_LIMIT=1` 跑 api-e2e。该步骤刻意耗尽登录额度，之后需要新进程或等待窗口重置。
- 代理调度另启后端，改为 `"--app.agent.tick-cron=0/2 * * * * *"`，设置 `AGENT_TICK_MODE=1` 和 `AGENT_TICK_QUIET_MS=7000` 跑 agent-regression。候选选择有概率，记录是否实际选中。
- 缺少 ffmpeg 时的降级用 `--app.media.ffmpeg=/nonexistent/ffmpeg` 和 `E2E_FFMPEG_MODE=missing` 跑 media-regression。
- 统计与性能用一次性测试库（`isles_review` 或本地约定的 `my_social_channel_test`），关闭限流，单独设置 `ISLES_DISPOSABLE_PERF=1` 后运行 `node tools/dev/quality-perf.mjs`。脚本会注册、创建频道、对照频道主 ID、写入 1 万帖及统计样本、发起串行请求（含相关度/最新/零命中/深分页/频道内搜索），最后解散频道。历史行仍占用空间；同一测试库重复运行会累积历史行并放大相关度排序耗时，测完丢弃该实例。
