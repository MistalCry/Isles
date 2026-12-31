# 群岛（Isles）后端

社交频道平台后端（模块化单体，package-by-feature）。接口契约见
[`docs/05-API设计.md`](../docs/05-API设计.md) 与 `src/main/resources/openapi/isles-api.yaml`
（由 OpenApiCoverageTest 对照控制器校验），表结构见
[`docs/06-数据库设计.md`](../docs/06-数据库设计.md)，安全规则见
[`docs/07-安全与合规.md`](../docs/07-安全与合规.md)。

## 技术栈

| 项 | 选型 |
| --- | --- |
| 语言 / 运行时 | Java 17（`JAVA_HOME` 指向 JDK 17） |
| 框架 | Spring Boot 4.1.2（Web / Security / Validation / WebSocket / Actuator） |
| 数据访问 | MyBatis-Plus 3.5.18（`mybatis-plus-spring-boot4-starter`）+ MySQL 8 |
| 迁移 | Flyway，`db/migration/` 下 V1–V25，启动时自动执行 |
| 认证 | Spring Security + Nimbus JWT（HS256，access token + HttpOnly refresh cookie 轮换撤销） |
| 富文本净化 | Jsoup 服务端白名单 |
| 实时 | STOMP over WebSocket（私信 / 通知 / 语音房信令） |
| 构建 | Maven 3.9+，单模块 |

## 模块划分（`src/main/java/com/isles/`）

| 包 | 职责 |
| --- | --- |
| `common` / `config` | 统一错误信封、分页游标、ULID、限流、安全与静态资源配置 |
| `auth` / `user` / `social` | 注册登录刷新登出、个人资料与用户卡片、好友与拉黑 |
| `channel` / `manage` | 频道、成员、身份组与权限点、板块、邀请审批；频道管理中心 |
| `post` / `comment` / `interaction` | 发帖（长文 / 引用 / 编辑历史）、评论楼中楼、点赞浏览分享 |
| `feed` / `search` | 已加入频道动态与热门、搜索（热词 / 联想 / 计数 / 排序） |
| `dm` / `notification` / `realtime` | 私信、通知、STOMP 推送与断线补拉 |
| `media` | 本地上传、类型与大小校验、缩略图与视频封面（ffmpeg 可选，缺失时降级） |
| `ai` | AI 对话（流式 / 深度思考 / 工具调用 / 来源引用统一发号）、频道助手、模型配置 |
| `agent` | AI 用户代理：人设 / 记忆 / 两阶段研究 / 热点事件跟进（7 / 14 天、双源印证、重试退避） |
| `platform` / `admin` / `analytics` | 运行时平台配置、平台角色与审计、治理（举报 / 处罚 / 敏感词 / 公告）、趋势统计 |
| `apps` | 频道应用、语音房（WebRTC 信令）、频道活动报名 |

## 构建与测试

```powershell
# 工作目录：backend/
mvn -B test                    # 全量测试（2026-12-31：673 个用例全过）
mvn -B -DskipTests package     # 打包 target/isles-backend-0.1.0-SNAPSHOT.jar
mvn spring-boot:run            # 本地运行（默认端口 8080，Flyway 自动迁移）
```

测试以 JUnit 5 + Mockito 单元测试为主，另含 Flyway 迁移校验、Mapper SQL 冒烟与
OpenAPI 契约覆盖测试；不依赖真实 MySQL 即可跑单元部分。仓库未接入覆盖率工具，
不宣称覆盖率数字。

## 本地运行前置

1. JDK 17，`JAVA_HOME` 指向 JDK 17。
2. MySQL 8.0：建空库 `my_social_channel`（utf8mb4），建议专用账号并授权该库。
3. 环境变量参考 [`.env.example`](.env.example)，至少 `DB_USERNAME`、`DB_PASSWORD`、
   `JWT_SECRET`（≥32 字节）；生产另需 `AI_API_KEY_SECRET`，缺失时 prod profile 拒绝启动。
4. 启动后健康检查：`GET /actuator/health`。

Windows 下也可用仓库根目录 `isles.bat start`（本地）或 `isles.bat public`
（后端 8081 + 前端生产预览 4173 + Cloudflare Tunnel + SearXNG），见根目录 README。
