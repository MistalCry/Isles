package com.isles.post.migration;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Flyway V23 迁移脚本静态校验：系统自动后续帖引用独立于人工引用，且不关联事件表。
 */
class FlywayV23MigrationTest {

    @Test
    void should_create_follow_up_reference_table_independent_from_events() throws IOException {
        String sql = read("db/migration/V23__post_follow_up_references.sql");

        assertThat(sql).contains("CREATE TABLE post_follow_up_references (");
        assertThat(sql).contains("PRIMARY KEY (id)");
        assertThat(sql).contains("UNIQUE KEY uk_post_follow_up_references_pair (post_id, referenced_post_id)");
        assertThat(sql).contains("KEY idx_post_follow_up_references_post (post_id, created_at)");
        assertThat(sql).contains("KEY idx_post_follow_up_references_referenced (referenced_post_id)");
        assertThat(sql).contains("CONSTRAINT fk_post_follow_up_references_post FOREIGN KEY (post_id) REFERENCES posts (id)");
        assertThat(sql).contains("CONSTRAINT fk_post_follow_up_references_referenced FOREIGN KEY "
                + "(referenced_post_id) REFERENCES posts (id)");
        assertThat(sql).contains("REFERENCES posts (id)");
        assertThat(sql).doesNotContain("REFERENCES agent_follow_events");
        assertThat(sql).doesNotContain("DROP COLUMN").doesNotContain("MODIFY COLUMN");
    }

    private String read(String classpathResource) throws IOException {
        try (InputStream input = getClass().getClassLoader().getResourceAsStream(classpathResource)) {
            assertThat(input).as("%s 应存在于 classpath", classpathResource).isNotNull();
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
