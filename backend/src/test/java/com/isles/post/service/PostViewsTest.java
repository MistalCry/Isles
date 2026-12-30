package com.isles.post.service;

import com.isles.post.entity.Post;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 展示浏览量下限口径：max(已记录浏览量, 去重评论参与人数, 有点赞或有分享时至少 1)。
 */
class PostViewsTest {

    private static Post post(long viewCount, long likeCount, long shareCount) {
        Post post = new Post();
        post.setId("p1");
        post.setViewCount(viewCount);
        post.setLikeCount(likeCount);
        post.setShareCount(shareCount);
        return post;
    }

    @Test
    void share_only_post_displays_at_least_one_view() {
        PostViews views = PostViews.of(post(0, 0, 3), Map.of());

        assertThat(views.recorded()).isZero();
        assertThat(views.displayed()).isEqualTo(1);
    }

    @Test
    void share_and_comments_use_comment_participant_floor() {
        PostViews views = PostViews.of(post(0, 0, 5), Map.of("p1", 4L));

        assertThat(views.displayed()).isEqualTo(4);
    }

    @Test
    void no_interaction_and_no_recorded_views_stays_zero() {
        PostViews views = PostViews.of(post(0, 0, 0), Map.of());

        assertThat(views.recorded()).isZero();
        assertThat(views.displayed()).isZero();
    }

    @Test
    void recorded_views_above_floor_are_kept() {
        PostViews views = PostViews.of(post(9, 2, 2), Map.of("p1", 4L));

        assertThat(views.displayed()).isEqualTo(9);
    }

    @Test
    void null_counts_are_treated_as_zero() {
        Post post = new Post();
        post.setId("p1");

        PostViews views = PostViews.of(post, Map.of());

        assertThat(views.recorded()).isZero();
        assertThat(views.displayed()).isZero();
    }
}
