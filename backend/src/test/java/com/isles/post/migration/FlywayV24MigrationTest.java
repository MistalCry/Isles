package com.isles.post.migration;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Flyway V24 兼容回填静态校验：只迁移可由 agent_follow_post_updates 精确识别的 V22 自动引用。
 */
class FlywayV24MigrationTest {

    @Test
    void should_only_backfill_exactly_identifiable_v22_follow_up_references() throws IOException {
        String sql = read("db/migration/V24__backfill_v22_follow_up_references.sql");

        assertThat(sql).contains("INSERT IGNORE INTO post_follow_up_references");
        assertThat(sql).contains("FROM post_references r");
        assertThat(sql).contains("JOIN agent_follow_post_updates u");
        assertThat(sql).contains("u.target_post_id = r.post_id");
        assertThat(sql).contains("u.follow_post_id = r.referenced_post_id");
        assertThat(sql).contains("COALESCE(u.created_at, r.created_at)");
        assertThat(sql).contains("DELETE FROM post_references");
        assertThat(sql).contains("WHERE EXISTS");
        assertThat(sql).doesNotContain("CREATE TABLE").doesNotContain("ALTER TABLE")
                .doesNotContain("DROP TABLE").doesNotContain("TRUNCATE");
    }

    private String read(String classpathResource) throws IOException {
        try (InputStream input = getClass().getClassLoader().getResourceAsStream(classpathResource)) {
            assertThat(input).as("%s 应存在于 classpath", classpathResource).isNotNull();
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
