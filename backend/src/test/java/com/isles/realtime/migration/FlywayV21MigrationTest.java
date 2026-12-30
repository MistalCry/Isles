package com.isles.realtime.migration;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Flyway V21 静态校验：事件日志表、按用户游标索引与保留期清理索引。
 */
class FlywayV21MigrationTest {

    @Test
    void should_create_realtime_event_log_with_cursor_index() throws IOException {
        String sql = read("db/migration/V21__realtime_event_log.sql");

        assertThat(sql).contains("CREATE TABLE realtime_events");
        assertThat(sql).contains("seq        BIGINT      NOT NULL AUTO_INCREMENT");
        assertThat(sql).contains("UNIQUE KEY uk_realtime_events_user_event (user_id, event_id)");
        assertThat(sql).contains("KEY idx_realtime_events_user_seq (user_id, seq)");
        assertThat(sql).contains("KEY idx_realtime_events_created_at (created_at)");
        assertThat(sql).contains("fk_realtime_events_user");
        assertThat(sql).doesNotContain("DROP TABLE");
    }

    private String read(String classpathResource) throws IOException {
        try (InputStream input = getClass().getClassLoader().getResourceAsStream(classpathResource)) {
            assertThat(input).as("%s 应存在于 classpath", classpathResource).isNotNull();
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
