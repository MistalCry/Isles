package com.isles.agent.follow;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class FollowUpSourcePolicyTest {

    @Test
    void normalizes_public_urls_and_rejects_private_or_invalid() {
        assertThat(FollowUpSourcePolicy.normalizeUrl("HTTPS://Official.Example.com:443/news/1#top"))
                .isEqualTo("https://official.example.com/news/1");
        assertThat(FollowUpSourcePolicy.normalizeUrl("http://official.example.com/a?x=1"))
                .isEqualTo("http://official.example.com/a?x=1");
        assertThat(FollowUpSourcePolicy.normalizeUrl("http://127.0.0.1/admin")).isNull();
        assertThat(FollowUpSourcePolicy.normalizeUrl("http://localhost/x")).isNull();
        assertThat(FollowUpSourcePolicy.normalizeUrl("http://192.168.1.2/x")).isNull();
        assertThat(FollowUpSourcePolicy.normalizeUrl("file:///etc/passwd")).isNull();
        assertThat(FollowUpSourcePolicy.normalizeUrl("https://user:pass@example.com/x")).isNull();
        assertThat(FollowUpSourcePolicy.normalizeUrl("http://[::1]/admin")).isNull();
        assertThat(FollowUpSourcePolicy.normalizeUrl("http://0.0.0.0/admin")).isNull();
        assertThat(FollowUpSourcePolicy.normalizeUrl("http://[::ffff:127.0.0.1]/admin")).isNull();
        assertThat(FollowUpSourcePolicy.normalizeUrl("http://[fe80::1]/admin")).isNull();
        assertThat(FollowUpSourcePolicy.normalizeUrl("http://[fc00::1]/admin")).isNull();
        assertThat(FollowUpSourcePolicy.normalizeUrl("http://[2001:db8::1]/admin")).isNull();
        assertThat(FollowUpSourcePolicy.normalizeUrl("http://[64:ff9b::7f00:1]/admin")).isNull();
        assertThat(FollowUpSourcePolicy.normalizeUrl("http://2130706433/admin")).isNull();
        assertThat(FollowUpSourcePolicy.normalizeUrl("http://0x7f000001/admin")).isNull();
        assertThat(FollowUpSourcePolicy.normalizeUrl("http://127.1/admin")).isNull();
        assertThat(FollowUpSourcePolicy.normalizeUrl("http://0177.0.0.1/admin")).isNull();
        assertThat(FollowUpSourcePolicy.normalizeUrl("http://169.254.169.254/latest/meta-data")).isNull();
        assertThat(FollowUpSourcePolicy.normalizeUrl("http://100.64.0.1/x")).isNull();
    }

    @Test
    void rejects_social_platforms_and_rumor_markers() {
        assertThat(FollowUpSourcePolicy.isReliable("https://weibo.com/123", "消息", "正文")).isFalse();
        assertThat(FollowUpSourcePolicy.isReliable("https://news.example.com/a", "网传某公司将发布",
                "据说消息人士透露")).isFalse();
        assertThat(FollowUpSourcePolicy.isReliable("https://news.example.com/a", "官方公告",
                "正式发布新版本")).isTrue();
    }

    @Test
    void only_conclusive_sources_support_terminal_outcome() {
        assertThat(FollowUpSourcePolicy.isConclusive("官方公告", "正式发布 2.0", "")).isTrue();
        assertThat(FollowUpSourcePolicy.isConclusive("官方公告", "已完成全部迁移", "")).isTrue();
        assertThat(FollowUpSourcePolicy.isConclusive("官方公告", "计划下月发布 2.0", "")).isFalse();
        assertThat(FollowUpSourcePolicy.isConclusive("官方公告", "即将推出，正在测试中", "")).isFalse();
        assertThat(FollowUpSourcePolicy.isConclusive("传闻", "网传已完成", "")).isFalse();
    }

    @Test
    void sanitizes_search_topic_and_fingerprints_are_stable() {
        String topic = FollowUpSourcePolicy.sanitizeTopic("@某人 https://x.com/a 新版本 发布\t详情");
        assertThat(topic).doesNotContain("@某人").doesNotContain("https://").contains("新版本 发布 详情");
        String withMention = FollowUpSourcePolicy.sanitizeTopic(
                "@[01ABCDEFGHJKLMNPQRSTVWXYZ0:小明] 新版本 @alice 发布");
        assertThat(withMention)
                .doesNotContain("@[").doesNotContain("01ABCDEFGHJKLMNPQRSTVWXYZ0")
                .doesNotContain("小明").doesNotContain("@alice")
                .contains("新版本").contains("发布");
        String first = FollowUpSourcePolicy.fingerprint("PROGRESS", "内容", List.of("https://b.example/2",
                "https://a.example/1"));
        String second = FollowUpSourcePolicy.fingerprint("PROGRESS", "内容", List.of("https://a.example/1",
                "https://b.example/2"));
        assertThat(first).isEqualTo(second).hasSize(64);
        assertThat(FollowUpSourcePolicy.fingerprint("TERMINAL", "内容", List.of("https://a.example/1")))
                .isNotEqualTo(first);
    }
}
