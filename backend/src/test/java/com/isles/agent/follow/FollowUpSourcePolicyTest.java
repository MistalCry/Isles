package com.isles.agent.follow;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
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

    @Test
    void registrable_domain_groups_subdomains_and_second_level_suffixes() {
        assertThat(FollowUpSourcePolicy.registrableDomain("https://news.official.example.com/a"))
                .isEqualTo("example.com");
        assertThat(FollowUpSourcePolicy.registrableDomain("https://www.example.com.cn/a"))
                .isEqualTo("example.com.cn");
        assertThat(FollowUpSourcePolicy.registrableDomain("https://news.example.co.uk/a"))
                .isEqualTo("example.co.uk");
        assertThat(FollowUpSourcePolicy.independentDomainCount(List.of(
                new FollowUpSourcePolicy.Candidate("https://official.example.com/a", "标题", "摘要", "", ""),
                new FollowUpSourcePolicy.Candidate("https://news.example.com/b", "标题", "摘要", "", ""))))
                .isEqualTo(1);
        assertThat(FollowUpSourcePolicy.independentDomainCount(List.of(
                new FollowUpSourcePolicy.Candidate("https://official.example.com/a", "标题", "摘要", "", ""),
                new FollowUpSourcePolicy.Candidate("https://press.example.org/b", "标题", "摘要", "", ""))))
                .isEqualTo(2);
    }

    @Test
    void stale_evidence_requires_parseable_time_before_root_post() {
        LocalDateTime root = LocalDateTime.of(2026, 1, 1, 20, 0);
        assertThat(FollowUpSourcePolicy.isStaleEvidence(candidate("2025-12-31T10:00:00Z"), root)).isTrue();
        assertThat(FollowUpSourcePolicy.isStaleEvidence(candidate("2026-01-02T09:00:00+08:00"), root)).isFalse();
        // 仅日期精度：首帖同日不算旧文，前一日算旧文
        assertThat(FollowUpSourcePolicy.isStaleEvidence(candidate("2026-01-01"), root)).isFalse();
        assertThat(FollowUpSourcePolicy.isStaleEvidence(candidate("2025-12-31"), root)).isTrue();
        // 无时间/无法解析不因此拒绝
        assertThat(FollowUpSourcePolicy.isStaleEvidence(candidate(null), root)).isFalse();
        assertThat(FollowUpSourcePolicy.isStaleEvidence(candidate("未知"), root)).isFalse();
    }

    private FollowUpSourcePolicy.Candidate candidate(String publishedDate) {
        return new FollowUpSourcePolicy.Candidate("https://official.example.com/a", "标题", "摘要", "", "",
                publishedDate);
    }
}
