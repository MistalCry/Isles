package com.isles.post.migration;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Flyway V25 帖子编辑历史快照表静态校验：幂等建表、版本唯一键、帖子级联删除。
 * 实际建表可执行性由 PostEditHistoryH2Test 用 H2 执行本迁移验证。
 */
class FlywayV25MigrationTest {

    @Test
    void should_create_post_edit_history_idempotently() throws IOException {
        String sql = read("db/migration/V25__post_edit_history.sql");

        assertThat(sql).contains("CREATE TABLE IF NOT EXISTS post_edit_history");
        assertThat(sql).contains("post_id");
        assertThat(sql).contains("version");
        assertThat(sql).contains("editor_user_id");
        assertThat(sql).contains("edit_type");
        assertThat(sql).contains("AUTHOR / AI_FOLLOW_UP / ADMIN");
        assertThat(sql).contains("UNIQUE KEY uk_post_edit_history_post_version (post_id, version)");
        assertThat(sql).contains("REFERENCES posts (id)");
        assertThat(sql).contains("ON DELETE CASCADE");
        assertThat(sql).contains("REFERENCES users (id)");
        assertThat(sql).doesNotContain("DROP TABLE").doesNotContain("TRUNCATE")
                .doesNotContain("ALTER TABLE posts");
    }

    private String read(String classpathResource) throws IOException {
        try (InputStream input = getClass().getClassLoader().getResourceAsStream(classpathResource)) {
            assertThat(input).as("%s 应存在于 classpath", classpathResource).isNotNull();
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
