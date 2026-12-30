package com.isles.post.mapper;

import com.isles.post.entity.PostReference;
import com.isles.support.LocalMyBatisDb;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class PostReferenceMapperH2Test {

    @Test
    void selects_references_by_page_post_ids_in_sort_order_without_recursion() {
        try (LocalMyBatisDb db = new LocalMyBatisDb("postref", List.of(
                """
                CREATE TABLE post_references (
                  id VARCHAR(26) PRIMARY KEY, post_id VARCHAR(26) NOT NULL,
                  referenced_post_id VARCHAR(26) NOT NULL, sort INT NOT NULL DEFAULT 0,
                  created_at TIMESTAMP(3))
                """), PostReferenceMapper.class)) {
            PostReferenceMapper mapper = db.mapper(PostReferenceMapper.class);
            insert(mapper, "r1", "p1", "b", 1);
            insert(mapper, "r2", "p1", "a", 0);
            insert(mapper, "r3", "p2", "c", 0);

            List<PostReference> rows = mapper.selectByPostIds(List.of("p1", "p2"));

            assertThat(rows).extracting(PostReference::getId).containsExactly("r2", "r1", "r3");
            assertThat(mapper.selectByPostId("p1")).extracting(PostReference::getReferencedPostId)
                    .containsExactly("a", "b");
        }
    }

    private void insert(PostReferenceMapper mapper, String id, String postId, String referencedId, int sort) {
        PostReference reference = new PostReference();
        reference.setId(id);
        reference.setPostId(postId);
        reference.setReferencedPostId(referencedId);
        reference.setSort(sort);
        reference.setCreatedAt(LocalDateTime.now());
        mapper.insert(reference);
    }
}
