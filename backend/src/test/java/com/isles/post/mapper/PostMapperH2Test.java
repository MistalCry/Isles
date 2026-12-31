package com.isles.post.mapper;

import com.isles.post.entity.Post;
import com.isles.support.LocalMyBatisDb;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class PostMapperH2Test {

    @Test
    void update_author_content_clears_nullable_fields_and_enforces_optimistic_version() {
        try (LocalMyBatisDb db = new LocalMyBatisDb("postmapper", List.of(
                """
                CREATE TABLE posts (
                  id VARCHAR(26) PRIMARY KEY, channel_id VARCHAR(26), board_id VARCHAR(26),
                  author_id VARCHAR(26), title VARCHAR(200), content VARCHAR(200000),
                  content_format VARCHAR(16), cover_url VARCHAR(500),
                  view_count BIGINT DEFAULT 0, like_count BIGINT DEFAULT 0,
                  comment_count BIGINT DEFAULT 0, share_count BIGINT DEFAULT 0,
                  is_pinned BOOLEAN DEFAULT FALSE, is_essence BOOLEAN DEFAULT FALSE,
                  is_ai_generated BOOLEAN DEFAULT FALSE, pinned_at TIMESTAMP(3),
                  status VARCHAR(16), created_at TIMESTAMP(3), updated_at TIMESTAMP(3),
                  edited_at TIMESTAMP(3), content_version INT DEFAULT 0,
                  moderation_reason VARCHAR(500), hidden_at TIMESTAMP(3), deleted_at TIMESTAMP(3))
                """), PostMapper.class)) {
            PostMapper mapper = db.mapper(PostMapper.class);
            db.execute("""
                    INSERT INTO posts (id, channel_id, board_id, author_id, title, content, content_format,
                      cover_url, status, created_at, updated_at, content_version)
                    VALUES ('p1', 'ch-1', 'b-1', 'u1', '旧标题', '旧正文', 'PLAIN', '/old.png',
                      'PUBLISHED', TIMESTAMP '2026-01-01 10:00:00', TIMESTAMP '2026-01-01 10:00:00', 0)
                    """);

            Post post = mapper.selectById("p1");
            post.setTitle(null);
            post.setCoverUrl(null);
            post.setContent("新正文");
            post.setEditedAt(LocalDateTime.of(2026, 1, 2, 12, 0));
            post.setUpdatedAt(LocalDateTime.of(2026, 1, 2, 12, 0));
            post.setContentVersion(0);

            assertThat(mapper.updateAuthorContent(post)).isEqualTo(1);

            Post updated = mapper.selectById("p1");
            assertThat(updated.getTitle()).isNull();
            assertThat(updated.getCoverUrl()).isNull();
            assertThat(updated.getContent()).isEqualTo("新正文");
            assertThat(updated.getEditedAt()).isEqualTo(LocalDateTime.of(2026, 1, 2, 12, 0));
            assertThat(updated.getContentVersion()).isEqualTo(1);

            // 用旧版本号更新必须 0 行，防止覆盖并发编辑
            post.setContent("并发覆盖");
            assertThat(mapper.updateAuthorContent(post)).isZero();
            assertThat(mapper.selectById("p1").getContent()).isEqualTo("新正文");
        }
    }
}
