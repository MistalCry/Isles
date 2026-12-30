package com.isles.common.migration;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * database/schema.sql 与 database/README.md 快照同步校验（不连接数据库）。
 */
class DatabaseSnapshotSyncTest {

    @Test
    void schema_and_readme_match_current_migration_version_and_table_count() throws IOException {
        String schema = read("schema.sql");
        String readme = read("README.md");

        assertThat(schema).contains("V1–V24").contains("57 张");
        assertThat(schema).contains("CREATE TABLE `post_follow_up_references`");
        String followUpTable = tableBlock(schema, "post_follow_up_references");
        assertThat(followUpTable)
                .contains("UNIQUE KEY `uk_post_follow_up_references_pair` (`post_id`,`referenced_post_id`)")
                .contains("KEY `idx_post_follow_up_references_post` (`post_id`,`created_at`)")
                .contains("KEY `idx_post_follow_up_references_referenced` (`referenced_post_id`)")
                .contains("CONSTRAINT `fk_post_follow_up_references_post` FOREIGN KEY (`post_id`) "
                        + "REFERENCES `posts` (`id`) ON DELETE CASCADE ON UPDATE RESTRICT")
                .contains("CONSTRAINT `fk_post_follow_up_references_referenced` FOREIGN KEY "
                        + "(`referenced_post_id`) REFERENCES `posts` (`id`) ON DELETE CASCADE ON UPDATE RESTRICT");
        assertThat(tableBlock(schema, "posts")).contains("`edited_at`").contains("`content_version`");
        assertThat(tableBlock(schema, "ai_conversations"))
                .doesNotContain("`edited_at`").doesNotContain("`content_version`");

        assertThat(readme).contains("V1–V24").contains("57 张");
        assertThat(readme).contains("V1..V24");
        assertThat(readme).contains("从 V25 起");
    }

    private String read(String fileName) throws IOException {
        Path candidate = Path.of("..", "database", fileName);
        if (!Files.exists(candidate)) {
            candidate = Path.of("database", fileName);
        }
        assertThat(candidate).as("database/%s 应存在", fileName).exists();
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
