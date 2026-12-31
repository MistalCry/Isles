package com.isles.review;

import com.isles.analytics.service.ChannelViewService;
import com.isles.channel.audit.AuditLogService;
import com.isles.channel.entity.Channel;
import com.isles.channel.mapper.BoardMapper;
import com.isles.channel.mapper.ChannelMapper;
import com.isles.channel.mapper.ChannelMemberMapper;
import com.isles.channel.service.ChannelAccessService;
import com.isles.channel.service.MentionService;
import com.isles.comment.mapper.CommentMapper;
import com.isles.common.error.AppException;
import com.isles.common.error.ErrorCode;
import com.isles.common.ratelimit.RateLimitService;
import com.isles.interaction.service.InteractionService;
import com.isles.platform.wordfilter.SensitiveWordService;
import com.isles.post.dto.PostReferenceResponse;
import com.isles.post.entity.Post;
import com.isles.post.entity.PostFollowUpReference;
import com.isles.post.entity.PostReference;
import com.isles.post.mapper.PostFollowUpReferenceMapper;
import com.isles.post.mapper.PostMapper;
import com.isles.post.mapper.PostMediaMapper;
import com.isles.post.mapper.PostReferenceMapper;
import com.isles.post.service.PostReferenceService;
import com.isles.post.service.PostService;
import com.isles.support.LocalMyBatisDb;
import com.isles.user.mapper.UserMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 独立审查补充测试（V22）：真实 {@link PostService} + MyBatis + H2 隔离库验证旧帖回填。
 *
 * <p>与既有实现测试的区别：这里不使用 Mock 的 PostService/PostMapper，
 * 实际执行 {@code SELECT ... FOR UPDATE}、正文追加、HTML 净化、引用写入与乐观版本更新。
 */
class IndependentPostBackfillH2Test {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 1, 2, 12, 0);

    private LocalMyBatisDb db;
    private PostMapper postMapper;
    private PostReferenceMapper referenceMapper;
    private PostFollowUpReferenceMapper followUpReferenceMapper;
    private PostReferenceService referenceService;
    private ChannelMapper channelMapper;
    private ChannelMemberMapper channelMemberMapper;
    private ChannelAccessService accessService;
    private SensitiveWordService sensitiveWordService;
    private PostService postService;

    @BeforeEach
    void setUp() {
        db = new LocalMyBatisDb("reviewbackfill", List.of(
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
                """,
                """
                CREATE TABLE post_references (
                  id VARCHAR(26) PRIMARY KEY, post_id VARCHAR(26) NOT NULL,
                  referenced_post_id VARCHAR(26) NOT NULL, sort INT NOT NULL DEFAULT 0,
                  created_at TIMESTAMP(3))
                """,
                """
                CREATE TABLE post_follow_up_references (
                  id VARCHAR(26) PRIMARY KEY, post_id VARCHAR(26) NOT NULL,
                  referenced_post_id VARCHAR(26) NOT NULL, created_at TIMESTAMP(3) NOT NULL)
                """), PostMapper.class, PostReferenceMapper.class, PostFollowUpReferenceMapper.class);
        postMapper = db.mapper(PostMapper.class);
        referenceMapper = db.mapper(PostReferenceMapper.class);
        followUpReferenceMapper = db.mapper(PostFollowUpReferenceMapper.class);

        ChannelAccessService channelAccess = mock(ChannelAccessService.class);
        accessService = channelAccess;
        when(channelAccess.requireVisibleChannel(eq("ch-1"), any())).thenReturn(channel("ch-1"));

        sensitiveWordService = mock(SensitiveWordService.class);
        when(sensitiveWordService.inspect(anyString(), anyBoolean())).thenAnswer(invocation ->
                new SensitiveWordService.Inspection(invocation.getArgument(0), List.of(), "REVIEW"));

        channelMapper = mock(ChannelMapper.class);
        channelMemberMapper = mock(ChannelMemberMapper.class);
        referenceService = new PostReferenceService(referenceMapper, followUpReferenceMapper, postMapper,
                channelMapper, channelMemberMapper, channelAccess);
        postService = new PostService(mock(RateLimitService.class), postMapper, mock(PostMediaMapper.class),
                mock(CommentMapper.class), channelMapper, mock(BoardMapper.class),
                mock(UserMapper.class), channelAccess, mock(InteractionService.class),
                mock(ChannelViewService.class), mock(AuditLogService.class), mock(MentionService.class),
                sensitiveWordService, referenceService, mock(com.isles.post.service.PostEditHistoryService.class),
                mock(com.isles.post.mapper.PostReviewRequestMapper.class));
    }

    @AfterEach
    void tearDown() {
        db.close();
    }

    @Test
    void plain_backfill_preserves_original_and_human_edit_and_references_follow_up() {
        insertPost("root-1", "agent-1", "原标题", "原文第一段\n人工编辑补充", "PLAIN", 3, null, "PUBLISHED");
        insertPost("follow-1", "agent-1", "进展｜新版本开测", "新进展正文", "PLAIN", 0, null, "PUBLISHED");

        String block = "—— 进展（2026-01-02）——\n第一阶段测试开放\n后续帖：《进展｜新版本开测》";
        boolean edited = postService.appendFollowUpUpdate("root-1", "agent-1", block, "follow-1", NOW);

        assertThat(edited).isTrue();
        Post updated = postMapper.selectById("root-1");
        assertThat(updated.getContent())
                .startsWith("原文第一段\n人工编辑补充")
                .contains(block);
        assertThat(updated.getTitle()).isEqualTo("原标题");
        assertThat(updated.getContentVersion()).isEqualTo(4);
        assertThat(updated.getEditedAt()).isEqualTo(NOW);

        List<PostFollowUpReference> refs = followUpReferenceMapper.selectByPostId("root-1");
        assertThat(refs).hasSize(1);
        assertThat(refs.get(0).getReferencedPostId()).isEqualTo("follow-1");
        assertThat(referenceMapper.selectByPostId("root-1")).isEmpty();
    }

    @Test
    void html_backfill_keeps_original_and_escapes_untrusted_block() {
        insertPost("root-html", "agent-1", "HTML 帖", "<p>原文</p><p>人工编辑补充</p>", "HTML", 0, null,
                "PUBLISHED");
        insertPost("follow-2", "agent-1", "进展｜HTML", "新进展正文", "PLAIN", 0, null, "PUBLISHED");

        String block = "—— 进展（2026-01-02）——\n<script>alert(1)</script>\n后续帖：《进展｜HTML》";
        boolean edited = postService.appendFollowUpUpdate("root-html", "agent-1", block, "follow-2", NOW);

        assertThat(edited).isTrue();
        Post updated = postMapper.selectById("root-html");
        assertThat(updated.getContent())
                .contains("原文")
                .contains("人工编辑补充")
                .contains("<hr>")
                .doesNotContain("<script")
                .contains("&lt;script&gt;");
        assertThat(updated.getContentVersion()).isEqualTo(1);
        assertThat(updated.getEditedAt()).isEqualTo(NOW);
        assertThat(followUpReferenceMapper.selectByPostId("root-html"))
                .extracting(PostFollowUpReference::getReferencedPostId)
                .containsExactly("follow-2");
    }

    @Test
    void backfill_skips_other_author_deleted_hidden_and_self_targets() {
        insertPost("root-1", "agent-1", "首帖", "原文", "PLAIN", 2, null, "PUBLISHED");
        insertPost("other", "user-2", "别人的帖子", "原文", "PLAIN", 2, null, "PUBLISHED");
        insertPost("deleted", "agent-1", "已删帖", "原文", "PLAIN", 2, NOW.minusDays(1), "PUBLISHED");
        insertPost("hidden", "agent-1", "已下架帖", "原文", "PLAIN", 2, null, "HIDDEN");
        insertPost("follow-3", "agent-1", "进展｜X", "新进展", "PLAIN", 0, null, "PUBLISHED");

        assertThat(postService.appendFollowUpUpdate("other", "agent-1", "进展块", "follow-3", NOW)).isFalse();
        assertThat(postService.appendFollowUpUpdate("deleted", "agent-1", "进展块", "follow-3", NOW)).isFalse();
        assertThat(postService.appendFollowUpUpdate("hidden", "agent-1", "进展块", "follow-3", NOW)).isFalse();
        assertThat(postService.appendFollowUpUpdate("root-1", "agent-1", "进展块", "root-1", NOW)).isFalse();

        for (String id : List.of("root-1", "other", "deleted", "hidden")) {
            Post post = postMapper.selectById(id);
            assertThat(post.getContent()).as(id).isEqualTo(id.equals("other") ? "原文" : "原文");
            assertThat(post.getEditedAt()).as(id).isNull();
            assertThat(post.getContentVersion()).as(id).isEqualTo(2);
            assertThat(referenceMapper.selectByPostId(id)).as(id).isEmpty();
            assertThat(followUpReferenceMapper.selectByPostId(id)).as(id).isEmpty();
        }
    }

    @Test
    void backfill_requires_current_posting_permission_and_leaves_post_untouched() {
        insertPost("root-1", "agent-1", "首帖", "原文", "PLAIN", 1, null, "PUBLISHED");
        insertPost("follow-4", "agent-1", "进展｜Y", "新进展", "PLAIN", 0, null, "PUBLISHED");
        when(accessService.requireInteractionPermission(eq("ch-1"), eq("agent-1"), anyString()))
                .thenThrow(new AppException(ErrorCode.FORBIDDEN));

        assertThatThrownBy(() -> postService.appendFollowUpUpdate("root-1", "agent-1", "进展块", "follow-4", NOW))
                .isInstanceOf(AppException.class);

        Post unchanged = postMapper.selectById("root-1");
        assertThat(unchanged.getContent()).isEqualTo("原文");
        assertThat(unchanged.getContentVersion()).isEqualTo(1);
        assertThat(unchanged.getEditedAt()).isNull();
        assertThat(referenceMapper.selectByPostId("root-1")).isEmpty();
        assertThat(followUpReferenceMapper.selectByPostId("root-1")).isEmpty();
    }

    @Test
    void eleven_follow_ups_exceed_reference_cap_without_rollback_or_overwrite_and_reader_sees_latest() {
        insertPost("root-1", "agent-1", "长线事件", "原文", "PLAIN", 0, null, "PUBLISHED");
        List<String> followIds = new java.util.ArrayList<>();
        for (int i = 1; i <= 11; i++) {
            String followId = "follow-" + i;
            followIds.add(followId);
            insertPost(followId, "agent-1", "进展｜" + i, "第 " + i + " 次进展正文", "PLAIN", 0, null,
                    "PUBLISHED");
            boolean edited = postService.appendFollowUpUpdate("root-1", "agent-1",
                    "—— 进展（2026-01-" + (10 + i) + "）——\n第 " + i + " 次进展\n后续帖：《进展｜" + i + "》",
                    followId, NOW.plusDays(i));
            assertThat(edited).as("第 %d 次回填", i).isTrue();
        }

        Post root = postMapper.selectById("root-1");
        assertThat(root.getContentVersion()).isEqualTo(11);
        assertThat(root.getEditedAt()).isEqualTo(NOW.plusDays(11));
        for (int i = 1; i <= 11; i++) {
            assertThat(root.getContent()).contains("第 " + i + " 次进展");
        }

        List<PostFollowUpReference> refs = followUpReferenceMapper.selectByPostId("root-1");
        assertThat(refs).hasSize(11);
        // 系统自动后续帖引用独立于人工引用、按时间倒序，不受 10 条人工引用上限影响
        List<String> expectedDesc = new java.util.ArrayList<>(followIds);
        java.util.Collections.reverse(expectedDesc);
        assertThat(refs).extracting(PostFollowUpReference::getReferencedPostId)
                .containsExactlyElementsOf(expectedDesc);
        assertThat(referenceMapper.selectByPostId("root-1")).isEmpty();

        // 读者侧：loadAllForPosts 返回时间倒序的 followUpReferences，最新跟进帖排第一
        when(channelMapper.selectBatchIds(anyCollection())).thenReturn(List.of(channel("ch-1")));
        when(accessService.isPubliclyVisible(any())).thenReturn(true);
        when(channelMemberMapper.selectList(any())).thenReturn(List.of());
        PostReferenceService.ReferenceBundle loaded = referenceService.loadAllForPosts(
                List.of("root-1"), "reader-1");
        assertThat(loaded.manual()).isEmpty();
        assertThat(loaded.followUp().get("root-1")).hasSize(11);
        assertThat(loaded.followUp().get("root-1").get(0).id()).isEqualTo("follow-11");
        assertThat(loaded.followUp().get("root-1")).allMatch(PostReferenceResponse::available);

        // 作者若把超限的完整引用列表原样提交（例如脚本/旧客户端），会被 10 条上限拒绝
        assertThatThrownBy(() -> referenceService.replaceIfPresent("root-1", followIds, "agent-1", NOW))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode()).isEqualTo(ErrorCode.VALIDATION_ERROR));
    }

    private void insertPost(String id, String authorId, String title, String content, String format,
                            int version, LocalDateTime deletedAt, String status) {
        String deleted = deletedAt == null ? "NULL" : "TIMESTAMP '" + deletedAt.toString().replace('T', ' ') + "'";
        db.execute("""
                INSERT INTO posts (id, channel_id, board_id, author_id, title, content, content_format,
                  status, created_at, updated_at, edited_at, content_version, deleted_at)
                VALUES ('%s', 'ch-1', 'b-1', '%s', '%s', '%s', '%s', '%s',
                  TIMESTAMP '2026-01-01 10:00:00', TIMESTAMP '2026-01-01 10:00:00', NULL, %d, %s)
                """.formatted(id, authorId, title, content.replace("'", "''"), format, status, version, deleted));
    }

    private Channel channel(String id) {
        Channel channel = new Channel();
        channel.setId(id);
        channel.setType(Channel.Type.PUBLIC.name());
        channel.setVisibility(Channel.Visibility.PUBLIC_VISIBLE.name());
        channel.setStatus(Channel.Status.ACTIVE.name());
        return channel;
    }
}
