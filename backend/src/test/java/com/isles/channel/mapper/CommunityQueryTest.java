package com.isles.channel.mapper;

import com.isles.post.mapper.PostMapper;
import com.isles.search.mapper.SearchLogMapper;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.scripting.xmltags.XMLLanguageDriver;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** 通过 MyBatis 展开实际查询，检查条件选择与分页、总数的一致性。 */
class CommunityQueryTest {

    @Test
    void joined_channels_include_muted_members_and_all_search_sorts_match_channel_number() {
        assertThat(query(ChannelMapper.class, "selectJoinedChannels", Map.of()))
                .contains("m.status IN ('ACTIVE', 'MUTED')");
        for (String name : List.of("searchVisible", "searchVisibleByMembers", "searchVisibleByActive",
                "searchVisibleByRelevance")) {
            assertThat(query(ChannelMapper.class, name, Map.of()))
                    .contains("channel_no", "visibility = 'PUBLIC_VISIBLE'", "status = 'ACTIVE'", "deleted_at IS NULL");
        }
    }

    @Test
    void channel_summary_counts_only_published_undeleted_posts_and_includes_pins() {
        for (String name : List.of("countVisiblePosts", "selectJoinedChannels", "searchVisible",
                "searchVisibleByMembers", "searchVisibleByActive", "searchVisibleByRelevance",
                "selectRecommendationCandidates")) {
            String sql = query(ChannelMapper.class, name, Map.of());
            assertThat(sql).as(name)
                    .contains("COUNT(*) FROM posts p", "p.status = 'PUBLISHED'", "p.deleted_at IS NULL")
                    .doesNotContain("c.post_count", "is_pinned");
            if (!name.equals("countVisiblePosts")) {
                assertThat(sql).contains("c.id) AS post_count");
            }
        }
        assertThat(query(ChannelMapper.class, "selectJoinedChannelIds", Map.of())).doesNotContain("FROM posts");
    }

    @Test
    void comment_participants_are_unique_and_visible_per_post() {
        assertThat(query(PostMapper.class, "countCommentParticipants", Map.of("postIds", List.of("a", "b"))))
                .contains("COUNT(DISTINCT author_id)", "status = 'PUBLISHED'", "deleted_at IS NULL", "GROUP BY post_id")
                .doesNotContain("channel_view_logs", "UPDATE");
    }

    @Test
    void membership_flows_use_actual_events_and_only_missing_daily_snapshots() {
        for (String name : List.of("countMembersJoinedBetween", "selectNewMemberTrend")) {
            assertThat(query(ChannelStatsMapper.class, name, Map.of()))
                    .contains("'channel.create'", "'member.join'", "target_type = 'INVITE'", "INTERVAL 8 HOUR",
                            "UNION ALL", "NOT EXISTS", "a.user_id = m.user_id", "a.stat_date = DATE")
                    .doesNotContain("status IN ('ACTIVE'");
        }
        assertThat(query(ChannelStatsMapper.class, "countMembersLeftBetween", Map.of()))
                .contains("target_id AS user_id", "'member.leave'", "'member.remove'", "NOT EXISTS");
    }

    @Test
    void channel_unique_visitors_and_post_views_use_separate_events() {
        assertThat(query(ChannelViewLogMapper.class, "countViews", Map.of())).contains("post_id IS NOT NULL");
        assertThat(query(ChannelViewLogMapper.class, "countDistinctViewers", Map.of()))
                .contains("COUNT(DISTINCT user_id)", "post_id IS NULL");
    }

    @Test
    void hotwords_and_fallback_suggestions_must_use_only_recent_global_queries() {
        for (String name : List.of("selectPopularKeywords", "selectKeywordCounts")) {
            assertThat(query(SearchLogMapper.class, name, Map.of()))
                    .contains("scope = 'GLOBAL'", "created_at >= ?");
        }
    }

    @Test
    void my_posts_and_reports_use_current_channel_visibility() {
        for (String name : List.of("selectUserPosts", "countUserPosts")) {
            assertVisibility(query(PostMapper.class, name, Map.of("authorId", "user")));
        }
        assertVisibility(query(ReportMapper.class, "selectPage", Map.of("reporterId", "user")));
    }

    @Test
    void my_posts_include_hidden_for_author_and_support_filters_and_sorts() {
        // 无状态过滤：作者可见已发布 + 已下架，已删除永不返回
        for (String name : List.of("selectUserPosts", "countUserPosts")) {
            assertThat(query(PostMapper.class, name, Map.of("authorId", "user")))
                    .as(name)
                    .contains("author_id = ?", "status IN ('PUBLISHED', 'HIDDEN')", "deleted_at IS NULL")
                    .doesNotContain("'DELETED'");
        }
        // 状态 + 关键词过滤在列表与计数一致
        Map<String, ?> filtered = Map.of("authorId", "user", "status", "HIDDEN", "keyword", "%x%");
        for (String name : List.of("selectUserPosts", "countUserPosts")) {
            assertThat(query(PostMapper.class, name, filtered))
                    .as(name)
                    .contains("status = ?", "title LIKE ?", "content LIKE ?")
                    .doesNotContain("AND status IN ('PUBLISHED'");
        }
        // 排序白名单展开为固定 ORDER BY
        assertThat(query(PostMapper.class, "selectUserPosts", Map.of("authorId", "user", "sort", "oldest")))
                .contains("ORDER BY created_at ASC");
        assertThat(query(PostMapper.class, "selectUserPosts", Map.of("authorId", "user", "sort", "views")))
                .contains("ORDER BY view_count DESC");
        assertThat(query(PostMapper.class, "selectUserPosts", Map.of("authorId", "user", "sort", "comments")))
                .contains("ORDER BY comment_count DESC");
        assertThat(query(PostMapper.class, "selectUserPosts", Map.of("authorId", "user")))
                .contains("ORDER BY created_at DESC");
    }

    @Test
    void scoped_reports_filter_both_targets_in_every_page_and_count_query() {
        for (String name : List.of("selectPage", "selectPageOffset", "countPage")) {
            assertThat(query(ReportMapper.class, name, Map.of("boardId", "b", "channelId", "c")))
                    .contains("p.board_id = ?", "reports.target_type = 'POST'", "reports.target_type = 'COMMENT'",
                            "cm.post_id", "AND channel_id = ?");
            assertThat(query(ReportMapper.class, name, Map.of("channelId", "c"))).doesNotContain("p.board_id");
        }
    }

    private void assertVisibility(String sql) {
        assertThat(sql).contains("c.status = 'ACTIVE'", "c.deleted_at IS NULL", "c.type = 'PUBLIC'",
                "c.visibility = 'PUBLIC_VISIBLE'", "m.user_id = ?", "m.status IN ('ACTIVE', 'MUTED')");
    }

    private String query(Class<?> mapper, String name, Map<String, ?> params) {
        var method = Arrays.stream(mapper.getDeclaredMethods())
                .filter(m -> m.getName().equals(name) && m.isAnnotationPresent(Select.class))
                .findFirst().orElseThrow();
        String sql = String.join(" ", method.getAnnotation(Select.class).value()).trim();
        return new XMLLanguageDriver().createSqlSource(new Configuration(), sql, Map.class)
                .getBoundSql(params).getSql();
    }
}
