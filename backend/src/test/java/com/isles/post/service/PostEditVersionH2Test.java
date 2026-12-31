package com.isles.post.service;

import com.isles.analytics.service.ChannelViewService;
import com.isles.agent.follow.entity.AgentFollowPostUpdate;
import com.isles.agent.follow.mapper.AgentFollowPostUpdateMapper;
import com.isles.channel.audit.AuditLogService;
import com.isles.channel.entity.Board;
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
import com.isles.post.dto.PostResponse;
import com.isles.post.dto.UpdatePostRequest;
import com.isles.post.entity.Post;
import com.isles.post.entity.PostFollowUpReference;
import com.isles.post.entity.PostReference;
import com.isles.post.mapper.PostFollowUpReferenceMapper;
import com.isles.post.mapper.PostMapper;
import com.isles.post.mapper.PostMediaMapper;
import com.isles.post.mapper.PostReferenceMapper;
import com.isles.support.LocalMyBatisDb;
import com.isles.user.entity.User;
import com.isles.user.mapper.UserMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Set;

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
 * 真实 PostService + MyBatis + H2 隔离库：验证跨标签陈旧编辑 409、人工/自动引用分离。
 */
class PostEditVersionH2Test {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 1, 2, 12, 0);

    private LocalMyBatisDb db;
    private PostMapper postMapper;
    private PostReferenceMapper referenceMapper;
    private PostFollowUpReferenceMapper followUpReferenceMapper;
    private AgentFollowPostUpdateMapper followPostUpdateMapper;
    private ChannelAccessService accessService;
    private PostService postService;

    @BeforeEach
    void setUp() {
        db = new LocalMyBatisDb("postedit", List.of(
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
                CREATE TABLE comments (
                  id VARCHAR(26) PRIMARY KEY, post_id VARCHAR(26), author_id VARCHAR(26),
                  status VARCHAR(16), deleted_at TIMESTAMP(3))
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
                """,
                """
                CREATE TABLE agent_follow_events (
                  id VARCHAR(26) PRIMARY KEY)
                """,
                """
                CREATE TABLE agent_follow_post_updates (
                  id VARCHAR(26) PRIMARY KEY, event_id VARCHAR(26) NOT NULL,
                  target_post_id VARCHAR(26) NOT NULL, follow_post_id VARCHAR(26) NOT NULL,
                  kind VARCHAR(16), summary VARCHAR(500), created_at TIMESTAMP(3),
                  UNIQUE (target_post_id, follow_post_id),
                  FOREIGN KEY (event_id) REFERENCES agent_follow_events (id) ON DELETE CASCADE)
                """), PostMapper.class, PostReferenceMapper.class, PostFollowUpReferenceMapper.class,
                AgentFollowPostUpdateMapper.class);
        postMapper = db.mapper(PostMapper.class);
        referenceMapper = db.mapper(PostReferenceMapper.class);
        followUpReferenceMapper = db.mapper(PostFollowUpReferenceMapper.class);
        followPostUpdateMapper = db.mapper(AgentFollowPostUpdateMapper.class);

        ChannelMapper channelMapper = mock(ChannelMapper.class);
        BoardMapper boardMapper = mock(BoardMapper.class);
        UserMapper userMapper = mock(UserMapper.class);
        PostMediaMapper postMediaMapper = mock(PostMediaMapper.class);
        CommentMapper commentMapper = mock(CommentMapper.class);
        InteractionService interactionService = mock(InteractionService.class);
        accessService = mock(ChannelAccessService.class);
        SensitiveWordService sensitiveWordService = mock(SensitiveWordService.class);

        Channel channel = new Channel();
        channel.setId("ch-1");
        channel.setName("测试频道");
        channel.setType(Channel.Type.PUBLIC.name());
        channel.setVisibility(Channel.Visibility.PUBLIC_VISIBLE.name());
        channel.setStatus(Channel.Status.ACTIVE.name());
        Board board = new Board();
        board.setId("b-1");
        board.setChannelId("ch-1");
        board.setName("综合");
        User author = new User();
        author.setId("agent-1");
        author.setNickname("测试代理");

        when(accessService.requireVisibleChannel(eq("ch-1"), any())).thenReturn(channel);
        when(accessService.isPubliclyVisible(any())).thenReturn(true);
        when(channelMapper.selectBatchIds(anyCollection())).thenReturn(List.of(channel));
        when(boardMapper.selectBatchIds(anyCollection())).thenReturn(List.of(board));
        when(userMapper.selectBatchIds(anyCollection())).thenReturn(List.of(author));
        when(postMediaMapper.selectList(any())).thenReturn(List.of());
        when(commentMapper.selectTopLikedByPostIds(any())).thenReturn(List.of());
        when(interactionService.likedPostIds(any(), any())).thenReturn(Set.of());
        when(sensitiveWordService.inspect(anyString(), anyBoolean())).thenAnswer(invocation ->
                new SensitiveWordService.Inspection(invocation.getArgument(0), List.of(), "REVIEW"));

        PostReferenceService referenceService = new PostReferenceService(referenceMapper, followUpReferenceMapper,
                postMapper, channelMapper, mock(ChannelMemberMapper.class), accessService);
        postService = new PostService(mock(RateLimitService.class), postMapper, postMediaMapper,
                commentMapper, channelMapper, boardMapper, userMapper, accessService, interactionService,
                mock(ChannelViewService.class), mock(AuditLogService.class), mock(MentionService.class),
                sensitiveWordService, referenceService, mock(PostEditHistoryService.class),
                mock(com.isles.post.mapper.PostReviewRequestMapper.class));
    }

    @AfterEach
    void tearDown() {
        db.close();
    }

    @Test
    void ai_append_then_stale_tab_save_returns_conflict_and_preserves_ai_progress() {
        insertPost("root-1", "原标题", "原文", 0);
        insertPost("follow-1", "进展｜一", "进展正文", 0);

        assertThat(postService.appendFollowUpUpdate("root-1", "agent-1",
                "—— 进展（2026-01-02）——\n新进展", "follow-1", NOW)).isTrue();
        Post afterAi = postMapper.selectById("root-1");
        assertThat(afterAi.getContentVersion()).isEqualTo(1);
        String aiContent = afterAi.getContent();
        assertThat(aiContent).contains("原文").contains("新进展");

        // 人工在 AI 追加前打开的旧页（版本 0）保存：必须 409，不得覆盖 AI 进展
        assertThatThrownBy(() -> postService.updatePost("root-1",
                new UpdatePostRequest("旧标题", "旧页覆盖", "PLAIN", null, null, List.of(), 0), "agent-1"))
                .isInstanceOfSatisfying(AppException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.CONFLICT));

        Post current = postMapper.selectById("root-1");
        assertThat(current.getContent()).isEqualTo(aiContent).doesNotContain("旧页覆盖");
        assertThat(current.getContentVersion()).isEqualTo(1);
        assertThat(followUpReferenceMapper.selectByPostId("root-1")).hasSize(1);
        assertThat(referenceMapper.selectByPostId("root-1")).isEmpty();
    }

    @Test
    void ordinary_edit_changes_manual_refs_only_and_keeps_follow_up_refs() {
        insertPost("root-1", "原标题", "原文", 2);
        for (String id : List.of("m1", "m2", "f1", "f2")) {
            insertPost(id, "引用帖 " + id, "引用正文", 0);
        }
        insertManual("manual-1", "root-1", "m1", 0);
        insertManual("manual-2", "root-1", "m2", 1);
        insertFollowUp("follow-ref-1", "root-1", "f1", NOW.minusDays(1));
        insertFollowUp("follow-ref-2", "root-1", "f2", NOW);

        PostResponse response = postService.updatePost("root-1",
                new UpdatePostRequest("新标题", "新正文", "PLAIN", null, null, List.of("m1"), 2), "agent-1");

        assertThat(response.contentVersion()).isEqualTo(3);
        assertThat(response.references()).extracting(PostReferenceResponse::id).containsExactly("m1");
        assertThat(response.followUpReferences()).extracting(PostReferenceResponse::id)
                .containsExactly("f2", "f1");
        assertThat(referenceMapper.selectByPostId("root-1")).hasSize(1);
        assertThat(followUpReferenceMapper.selectByPostId("root-1")).hasSize(2);

        // 普通编辑省略 referencePostIds：人工引用保留，系统自动后续帖引用继续不受影响
        PostResponse again = postService.updatePost("root-1",
                new UpdatePostRequest("再改标题", null, null, null, null, null, 3), "agent-1");
        assertThat(again.contentVersion()).isEqualTo(4);
        assertThat(again.references()).extracting(PostReferenceResponse::id).containsExactly("m1");
        assertThat(again.followUpReferences()).extracting(PostReferenceResponse::id)
                .containsExactly("f2", "f1");
    }

    @Test
    void ten_manual_and_eleven_progress_refs_survive_event_expiry_and_load_in_batch() {
        insertPost("root-1", "长线事件", "原文", 0);
        for (int i = 1; i <= 10; i++) {
            insertPost("mref-" + i, "人工引用 " + i, "人工摘要", 0);
            insertManual("manual-" + i, "root-1", "mref-" + i, i - 1);
        }
        db.execute("INSERT INTO agent_follow_events (id) VALUES ('event-1')");

        for (int i = 1; i <= 11; i++) {
            insertPost("follow-" + i, "进展｜" + i, "第 " + i + " 次进展正文", 0);
            boolean edited = postService.appendFollowUpUpdate("root-1", "agent-1",
                    "—— 进展（2026-01-" + String.format("%02d", 10 + i) + "）——\n第 " + i + " 次进展",
                    "follow-" + i, NOW.plusDays(i));
            assertThat(edited).as("第 %d 次回填", i).isTrue();
            AgentFollowPostUpdate update = new AgentFollowPostUpdate();
            update.setId("update-" + i);
            update.setEventId("event-1");
            update.setTargetPostId("root-1");
            update.setFollowPostId("follow-" + i);
            update.setKind("PROGRESS");
            update.setSummary("第 " + i + " 次进展");
            update.setCreatedAt(NOW.plusDays(i));
            followPostUpdateMapper.insert(update);
        }

        Post root = postMapper.selectById("root-1");
        assertThat(root.getContentVersion()).isEqualTo(11);
        assertThat(root.getContent()).startsWith("原文");
        for (int i = 1; i <= 11; i++) {
            assertThat(root.getContent()).contains("第 " + i + " 次进展");
        }
        assertThat(referenceMapper.selectByPostId("root-1")).hasSize(10);
        assertThat(followUpReferenceMapper.selectByPostId("root-1")).hasSize(11);
        assertThat(followPostUpdateMapper.selectByPair("root-1", "follow-11")).isNotNull();

        PostReferenceService.ReferenceBundle before = postService.referenceBundleFor(List.of("root-1"), "reader-1");
        assertThat(before.manual().get("root-1")).hasSize(10);
        assertThat(before.followUp().get("root-1")).hasSize(11);
        assertThat(before.followUp().get("root-1").get(0).id()).isEqualTo("follow-11");

        // 事件到期删除：回填子表随事件级联删除，自动后续帖引用与正文历次进展仍保留
        db.execute("DELETE FROM agent_follow_events WHERE id = 'event-1'");
        assertThat(followPostUpdateMapper.selectByPair("root-1", "follow-11")).isNull();
        assertThat(referenceMapper.selectByPostId("root-1")).hasSize(10);
        assertThat(followUpReferenceMapper.selectByPostId("root-1")).hasSize(11);
        Post retained = postMapper.selectById("root-1");
        assertThat(retained.getContent()).isEqualTo(root.getContent());
        PostReferenceService.ReferenceBundle after = postService.referenceBundleFor(List.of("root-1"), "reader-1");
        assertThat(after.manual().get("root-1")).hasSize(10);
        assertThat(after.followUp().get("root-1")).hasSize(11);
        assertThat(after.followUp().get("root-1").get(0).id()).isEqualTo("follow-11");
    }

    @Test
    void v24_migration_moves_only_exactly_identified_v22_auto_refs_and_is_idempotent() {
        insertPost("root-1", "旧帖", "原文", 0);
        for (String id : List.of("m1", "auto-1", "orphan-1")) {
            insertPost(id, "引用 " + id, "引用正文", 0);
        }
        insertManual("manual-1", "root-1", "m1", 0);
        insertManual("legacy-auto-1", "root-1", "auto-1", 1);
        // 无法被 agent_follow_post_updates 识别的历史行（例如事件已过期或人工引用）：不得猜测迁移
        insertManual("legacy-orphan-1", "root-1", "orphan-1", 2);
        db.execute("INSERT INTO agent_follow_events (id) VALUES ('event-1')");
        AgentFollowPostUpdate update = new AgentFollowPostUpdate();
        update.setId("update-1");
        update.setEventId("event-1");
        update.setTargetPostId("root-1");
        update.setFollowPostId("auto-1");
        update.setKind("PROGRESS");
        update.setSummary("进展");
        update.setCreatedAt(NOW.plusHours(2));
        followPostUpdateMapper.insert(update);

        executeMigrationSql("db/migration/V24__backfill_v22_follow_up_references.sql");

        List<PostFollowUpReference> followUps = followUpReferenceMapper.selectByPostId("root-1");
        assertThat(followUps).hasSize(1);
        assertThat(followUps.get(0).getId()).isEqualTo("legacy-auto-1");
        assertThat(followUps.get(0).getReferencedPostId()).isEqualTo("auto-1");
        assertThat(followUps.get(0).getCreatedAt()).isEqualTo(NOW.plusHours(2));
        assertThat(referenceMapper.selectByPostId("root-1"))
                .extracting(PostReference::getReferencedPostId)
                .containsExactly("m1", "orphan-1");

        // 重复执行迁移不产生重复数据
        executeMigrationSql("db/migration/V24__backfill_v22_follow_up_references.sql");
        assertThat(followUpReferenceMapper.selectByPostId("root-1")).hasSize(1);
        assertThat(referenceMapper.selectByPostId("root-1")).hasSize(2);
    }

    private void executeMigrationSql(String classpathResource) {
        String sql;
        try (InputStream input = getClass().getClassLoader().getResourceAsStream(classpathResource)) {
            assertThat(input).as("%s 应存在于 classpath", classpathResource).isNotNull();
            sql = new String(input.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException ex) {
            throw new AssertionError(ex);
        }
        StringBuilder withoutComments = new StringBuilder();
        for (String line : sql.split("\\R")) {
            if (!line.trim().startsWith("--")) {
                withoutComments.append(line).append('\n');
            }
        }
        for (String statement : withoutComments.toString().split(";")) {
            String trimmed = statement.trim();
            if (trimmed.isEmpty() || trimmed.toUpperCase(Locale.ROOT).startsWith("SET NAMES")) {
                continue;
            }
            db.execute(trimmed);
        }
    }

    private void insertPost(String id, String title, String content, int version) {
        db.execute("""
                INSERT INTO posts (id, channel_id, board_id, author_id, title, content, content_format,
                  status, created_at, updated_at, edited_at, content_version, deleted_at)
                VALUES ('%s', 'ch-1', 'b-1', 'agent-1', '%s', '%s', 'PLAIN', 'PUBLISHED',
                  TIMESTAMP '2026-01-01 10:00:00', TIMESTAMP '2026-01-01 10:00:00', NULL, %d, NULL)
                """.formatted(id, title, content.replace("'", "''"), version));
    }

    private void insertManual(String id, String postId, String referencedPostId, int sort) {
        PostReference reference = new PostReference();
        reference.setId(id);
        reference.setPostId(postId);
        reference.setReferencedPostId(referencedPostId);
        reference.setSort(sort);
        reference.setCreatedAt(NOW);
        referenceMapper.insert(reference);
    }

    private void insertFollowUp(String id, String postId, String referencedPostId, LocalDateTime createdAt) {
        PostFollowUpReference reference = new PostFollowUpReference();
        reference.setId(id);
        reference.setPostId(postId);
        reference.setReferencedPostId(referencedPostId);
        reference.setCreatedAt(createdAt);
        followUpReferenceMapper.insert(reference);
    }
}
