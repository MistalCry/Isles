package com.isles.review;

import com.isles.agent.follow.FollowUpSourcePolicy;
import com.isles.agent.service.AgentActiveHours;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 独立审查补充测试（V22）：只读断言迁移快照、活跃窗口排期与证据策略边界。
 *
 * <p>不连接真实数据库/服务，不修改产品代码。
 */
class IndependentV22ContractReviewTest {

    @Test
    void next_daily_check_respects_window_boundaries_and_cross_midnight() {
        // 活跃窗口起点整点：不能立刻再排一次，必须排到下一个本地日同一窗口
        assertThat(AgentActiveHours.nextDailyCheck("[[20,24]]", "Asia/Shanghai",
                LocalDateTime.of(2026, 1, 1, 12, 0)))
                .isEqualTo(LocalDateTime.of(2026, 1, 2, 12, 0));
        // 进入窗口 1 秒后同理
        assertThat(AgentActiveHours.nextDailyCheck("[[20,24]]", "Asia/Shanghai",
                LocalDateTime.of(2026, 1, 1, 12, 0, 1)))
                .isEqualTo(LocalDateTime.of(2026, 1, 2, 12, 0));
        // 跨午夜窗口 [[22,2]]：23:00 处于窗口内，下一次应为次日 22:00
        assertThat(AgentActiveHours.nextDailyCheck("[[22,2]]", "UTC",
                LocalDateTime.of(2026, 1, 1, 23, 0)))
                .isEqualTo(LocalDateTime.of(2026, 1, 2, 22, 0));
        // 窗口外：取同一天最近的窗口起点
        assertThat(AgentActiveHours.nextDailyCheck("[[20,24]]", "UTC",
                LocalDateTime.of(2026, 1, 1, 8, 0)))
                .isEqualTo(LocalDateTime.of(2026, 1, 1, 20, 0));
        // 未配置活跃时段（全天）：下一天本地零点
        assertThat(AgentActiveHours.nextDailyCheck(null, "Asia/Shanghai",
                LocalDateTime.of(2026, 1, 1, 12, 0)))
                .isEqualTo(LocalDateTime.of(2026, 1, 1, 16, 0));
    }

    @Test
    void schema_snapshot_contains_v22_tables_and_agent_timezone() throws IOException {
        String schema = readSchema();
        assertThat(tableBlock(schema, "agent_profiles")).contains("`timezone`");
        for (String table : List.of("post_references", "agent_follow_events", "agent_follow_sources",
                "agent_follow_checks", "agent_follow_event_posts", "agent_follow_post_updates")) {
            assertThat(schema).as("schema.sql 应包含 V22 表 %s", table)
                    .contains("CREATE TABLE `" + table + "`");
        }
    }

    @Test
    void schema_snapshot_posts_table_matches_v22_migration() throws IOException {
        String schema = readSchema();
        assertThat(tableBlock(schema, "posts"))
                .as("schema.sql 的 posts 表必须包含 V22 新增列 edited_at / content_version")
                .contains("`edited_at`")
                .contains("`content_version`");
        assertThat(tableBlock(schema, "ai_conversations"))
                .as("V22 的 posts 新增列不应出现在 ai_conversations")
                .doesNotContain("`edited_at`")
                .doesNotContain("`content_version`");
    }

    @Test
    void sanitize_topic_strips_id_mention_tokens() {
        String topic = FollowUpSourcePolicy.sanitizeTopic(
                "@[01ABCDEFGHJKLMNPQRSTVWXYZ0:小明] 新版本 发布 https://example.com/a @alice");
        assertThat(topic)
                .as("检索词不得保留站内 ID 化 @ 提及或链接")
                .doesNotContain("@[")
                .doesNotContain("01ABCDEFGHJKLMNPQRSTVWXYZ0")
                .doesNotContain("https://")
                .doesNotContain("@alice")
                .contains("新版本")
                .contains("发布");
    }

    @Test
    void evidence_url_policy_rejects_loopback_and_any_local_literals() {
        assertThat(FollowUpSourcePolicy.normalizeUrl("http://[::1]/admin"))
                .as("IPv6 回环地址")
                .isNull();
        assertThat(FollowUpSourcePolicy.normalizeUrl("http://0.0.0.0/admin"))
                .as("任意本地地址 0.0.0.0")
                .isNull();
        assertThat(FollowUpSourcePolicy.normalizeUrl("http://[::ffff:127.0.0.1]/admin"))
                .as("IPv4 映射的 IPv6 回环地址")
                .isNull();
        assertThat(FollowUpSourcePolicy.normalizeUrl("http://2130706433/admin"))
                .as("十进制形式回环地址")
                .isNull();
    }

    private String readSchema() throws IOException {
        Path candidate = Path.of("..", "database", "schema.sql");
        if (!Files.exists(candidate)) {
            candidate = Path.of("database", "schema.sql");
        }
        assertThat(candidate).as("database/schema.sql 应存在").exists();
        return Files.readString(candidate, StandardCharsets.UTF_8);
    }

    private String tableBlock(String schema, String table) {
        Pattern pattern = Pattern.compile(
                "CREATE TABLE `" + Pattern.quote(table) + "` \\((.*?)\\n\\)\\s*ENGINE", Pattern.DOTALL);
        Matcher matcher = pattern.matcher(schema);
        assertThat(matcher.find()).as("schema.sql 应包含表 %s", table).isTrue();
        return matcher.group(1);
    }
}
