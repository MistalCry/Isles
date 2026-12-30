package com.isles.ai.service;

import com.isles.ai.dto.AiContextPost;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class RetrievalRankerTest {

    @Test
    void chinese_question_without_spaces_expands_to_bigrams() {
        List<String> terms = RetrievalRanker.searchTerms("VRChat 安卓面部追踪功耗怎么样");

        assertThat(terms).contains("vrchat", "安卓", "面部", "追踪", "功耗");
        assertThat(terms).doesNotContain("怎么", "么样");
    }

    @Test
    void title_match_and_coverage_beat_popular_irrelevant_post() {
        AiContextPost popular = post("popular", "VRChat 跨年活动推荐", "活动 推荐 聚会", 5000, 200, 80);
        AiContextPost relevant = post("relevant", "VRChat 安卓面部追踪，省了硬件钱但费电？",
                "安卓 摄像头 面部追踪 功耗 发热 手机", 200, 10, 5);

        List<AiContextPost> ranked = RetrievalRanker.rank("VRChat 安卓面部追踪功耗",
                List.of(popular, relevant), 5);

        assertThat(ranked).extracting(AiContextPost::getId).containsExactly("relevant", "popular");
    }

    @Test
    void chinese_question_ranks_less_popular_specific_post_first() {
        AiContextPost machine = post("machine", "家用咖啡机推荐：从入门到进阶", "咖啡机 推荐 咖啡", 3000, 100, 30);
        AiContextPost study = post("study", "咖啡店适合自习吗？我去了 12 家店",
                "咖啡店 自习 环境 插座 噪音", 300, 20, 8);

        List<AiContextPost> ranked = RetrievalRanker.rank("咖啡店适合自习吗", List.of(machine, study), 5);

        assertThat(ranked.get(0).getId()).isEqualTo("study");
    }

    @Test
    void no_query_terms_preserves_sql_order() {
        AiContextPost first = post("first", "第一帖", "正文", 10, 2, 1);
        AiContextPost second = post("second", "第二帖", "正文", 9, 1, 0);

        List<AiContextPost> ranked = RetrievalRanker.rank("   ", List.of(first, second), 1);

        assertThat(ranked).extracting(AiContextPost::getId).containsExactly("first");
    }

    private AiContextPost post(String id, String title, String content, long views, long likes, long comments) {
        AiContextPost post = new AiContextPost();
        post.setId(id);
        post.setTitle(title);
        post.setContent(content);
        post.setViewCount(views);
        post.setLikeCount(likes);
        post.setCommentCount(comments);
        post.setCreatedAt(LocalDateTime.now());
        return post;
    }
}
