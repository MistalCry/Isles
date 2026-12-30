package com.isles.agent.migration;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Flyway V22 迁移脚本静态校验：帖子引用/编辑时间 + AI 事件跟进表。
 */
class FlywayV22MigrationTest {

    @Test
    void should_add_post_references_and_follow_up_tables() throws IOException {
        String sql = read("db/migration/V22__post_references_and_agent_followups.sql");

        assertThat(sql).contains("ALTER TABLE posts");
        assertThat(sql).contains("ADD COLUMN edited_at");
        assertThat(sql).contains("ADD COLUMN content_version INT NOT NULL DEFAULT 0");
        assertThat(sql).contains("ALTER TABLE agent_profiles");
        assertThat(sql).contains("ADD COLUMN timezone VARCHAR(64) NOT NULL DEFAULT 'UTC'");

        assertThat(sql).contains("CREATE TABLE post_references (");
        assertThat(sql).contains("CREATE TABLE agent_follow_events (");
        assertThat(sql).contains("CREATE TABLE agent_follow_sources (");
        assertThat(sql).contains("CREATE TABLE agent_follow_checks (");
        assertThat(sql).contains("CREATE TABLE agent_follow_event_posts (");
        assertThat(sql).contains("CREATE TABLE agent_follow_post_updates (");

        assertThat(sql).contains("UNIQUE KEY uk_post_references_pair (post_id, referenced_post_id)");
        assertThat(sql).contains("UNIQUE KEY uk_agent_follow_events_root (root_post_id)");
        assertThat(sql).contains("UNIQUE KEY uk_agent_follow_sources_event_url (event_id, url_hash)");
        assertThat(sql).contains("UNIQUE KEY uk_agent_follow_event_posts_post (post_id)");
        assertThat(sql).contains("UNIQUE KEY uk_agent_follow_post_updates_pair (target_post_id, follow_post_id)");
        assertThat(sql).contains("ON DELETE CASCADE");
        assertThat(sql).doesNotContain("DROP COLUMN").doesNotContain("MODIFY COLUMN");
    }

    private String read(String classpathResource) throws IOException {
        try (InputStream input = getClass().getClassLoader().getResourceAsStream(classpathResource)) {
            assertThat(input).as("%s 应存在于 classpath", classpathResource).isNotNull();
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
