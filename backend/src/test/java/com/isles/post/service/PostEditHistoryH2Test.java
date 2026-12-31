package com.isles.post.service;

import com.isles.analytics.service.ChannelViewService;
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
import com.isles.platform.permission.PlatformAdminService;
import com.isles.platform.permission.PlatformRole;
import com.isles.platform.wordfilter.SensitiveWordService;
import com.isles.post.dto.PostEditHistoryResponse;
import com.isles.post.dto.UpdatePostRequest;
import com.isles.post.entity.Post;
import com.isles.post.entity.PostEditHistory;
import com.isles.post.mapper.PostEditHistoryMapper;
import com.isles.post.mapper.PostFollowUpReferenceMapper;
import com.isles.post.mapper.PostMapper;
import com.isles.post.mapper.PostMediaMapper;
import com.isles.post.mapper.PostReferenceMapper;
import com.isles.support.LocalMyBatisDb;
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
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 真实 PostService + PostEditHistoryService + MyBatis + H2：验证 V25 编辑历史快照
 * （作者编辑 / AI 回填写入、回滚不残留、查询权限、上限清理、迁移幂等与级联删除）。
 * post_edit_history 表直接由 V25 迁移 SQL 创建，顺带证明迁移在 H2 MySQL 模式可跑。
 */
class PostEditHistoryH2Test {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 1, 2, 12, 0);

    private LocalMyBatisDb db;
    private PostMapper postMapper;
    private PostEditHistoryMapper historyMapper;
    private AuditLogService auditLogService;
    private PostEditHistoryService historyService;
    private PostService postService;

    @BeforeEach
    void setUp() {
        db = new LocalMyBatisDb("posthistory", List.of(
                """
                CREATE TABLE users (
                  id VARCHAR(26) PRIMARY KEY, username VARCHAR(64), password_hash VARCHAR(100),
                  nickname VARCHAR(64), avatar_url VARCHAR(500), signature VARCHAR(200),
                  gender VARCHAR(16), region VARCHAR(64), status VARCHAR(16),
                  is_agent BOOLEAN DEFAULT FALSE, platform_role VARCHAR(16),
                  created_at TIMESTAMP(3), updated_at TIMESTAMP(3), deleted_at TIMESTAMP(3))
                """,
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
                """),
                PostMapper.class, PostReferenceMapper.class, PostFollowUpReferenceMapper.class,
                PostEditHistoryMapper.class, UserMapper.class);
        // V25 迁移建表（执行两次验证幂等）
        executeMigrationSql("db/migration/V25__post_edit_history.sql");
        executeMigrationSql("db/migration/V25__post_edit_history.sql");

        postMapper = db.mapper(PostMapper.class);
        historyMapper = db.mapper(PostEditHistoryMapper.class);
        UserMapper userMapper = db.mapper(UserMapper.class);

        insertUser("author-1", "author", "作者本人", false);
        insertUser("agent-1", "aiagent", "AI 代理", true);
        insertUser("admin-1", "admin", "管理员", false);
        insertUser("other-1", "other", "路人", false);

        ChannelMapper channelMapper = mock(ChannelMapper.class);
        BoardMapper boardMapper = mock(BoardMapper.class);
        PostMediaMapper postMediaMapper = mock(PostMediaMapper.class);
        CommentMapper commentMapper = mock(CommentMapper.class);
        InteractionService interactionService = mock(InteractionService.class);
        ChannelAccessService accessService = mock(ChannelAccessService.class);
        SensitiveWordService sensitiveWordService = mock(SensitiveWordService.class);
        auditLogService = mock(AuditLogService.class);
        PlatformAdminService platformAdminService = mock(PlatformAdminService.class);
        when(platformAdminService.resolveRole("admin-1")).thenReturn(PlatformRole.SUPER_ADMIN);
        when(platformAdminService.resolveRole(eq("other-1"))).thenReturn(null);
        when(platformAdminService.resolveRole(eq("author-1"))).thenReturn(null);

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

        when(accessService.requireVisibleChannel(eq("ch-1"), any())).thenReturn(channel);
        when(accessService.isPubliclyVisible(any())).thenReturn(true);
        when(channelMapper.selectBatchIds(anyCollection())).thenReturn(List.of(channel));
        when(boardMapper.selectBatchIds(anyCollection())).thenReturn(List.of(board));
        when(postMediaMapper.selectList(any())).thenReturn(List.of());
        when(commentMapper.selectTopLikedByPostIds(any())).thenReturn(List.of());
        when(interactionService.likedPostIds(any(), any())).thenReturn(Set.of());
        when(sensitiveWordService.inspect(anyString(), anyBoolean())).thenAnswer(invocation ->
                new SensitiveWordService.Inspection(invocation.getArgument(0), List.of(), "REVIEW"));

        PostReferenceService referenceService = new PostReferenceService(
                db.mapper(PostReferenceMapper.class), db.mapper(PostFollowUpReferenceMapper.class),
                postMapper, channelMapper, mock(ChannelMemberMapper.class), accessService);
        historyService = new PostEditHistoryService(historyMapper, postMapper, userMapper, platformAdminService);
        postService = new PostService(mock(RateLimitService.class), postMapper, postMediaMapper,
                commentMapper, channelMapper, boardMapper, userMapper, accessService, interactionService,
                mock(ChannelViewService.class), auditLogService, mock(MentionService.class),
                sensitiveWordService, referenceService, historyService,
                mock(com.isles.post.mapper.PostReviewRequestMapper.class));
    }

    @AfterEach
    void tearDown() {
        db.close();
    }

    @Test
    void author_edits_save_pre_edit_snapshots_listed_version_desc() {
        insertPost("post-1", "author-1", "原标题", "原文", 0);

        postService.updatePost("post-1",
                new UpdatePostRequest("新标题", "新正文", "PLAIN", null, null, null, 0), "author-1");
        postService.updatePost("post-1",
                new UpdatePostRequest("再改标题", null, null, null, null, null, 1), "author-1");

        List<PostEditHistoryResponse> history = historyService.listHistory("post-1", "author-1");
        assertThat(history).hasSize(2);
        // 倒序：version 1 的快照（第一次编辑后的状态）在前
        assertThat(history.get(0).version()).isEqualTo(1);
        assertThat(history.get(0).title()).isEqualTo("新标题");
        assertThat(history.get(0).content()).isEqualTo("新正文");
        assertThat(history.get(0).editType()).isEqualTo("AUTHOR");
        assertThat(history.get(0).editorName()).isEqualTo("作者本人");
        assertThat(history.get(0).createdAt()).isNotNull();
        assertThat(history.get(1).version()).isEqualTo(0);
        assertThat(history.get(1).title()).isEqualTo("原标题");
        assertThat(history.get(1).content()).isEqualTo("原文");
        assertThat(history.get(1).contentFormat()).isEqualTo("PLAIN");
    }

    @Test
    void ai_follow_up_append_saves_snapshot() {
        insertPost("root-1", "agent-1", "热点帖", "首帖原文", 0);
        insertPost("follow-1", "agent-1", "进展｜一", "进展正文", 0);

        assertThat(postService.appendFollowUpUpdate("root-1", "agent-1",
                "—— 进展（2026-01-02）——\n新进展", "follow-1", NOW)).isTrue();

        List<PostEditHistoryResponse> history = historyService.listHistory("root-1", "agent-1");
        assertThat(history).hasSize(1);
        assertThat(history.get(0).version()).isEqualTo(0);
        assertThat(history.get(0).editType()).isEqualTo("AI_FOLLOW_UP");
        assertThat(history.get(0).editorName()).isEqualTo("AI 代理");
        assertThat(history.get(0).content()).isEqualTo("首帖原文");
        assertThat(postMapper.selectById("root-1").getContent()).contains("新进展");
    }

    @Test
    void format_change_snapshot_keeps_old_format() {
        insertPost("post-1", "author-1", "标题", "纯文本原文", 0);

        postService.updatePost("post-1",
                new UpdatePostRequest(null, "<p>富文本新文</p>", "HTML", null, null, null, 0), "author-1");

        List<PostEditHistoryResponse> history = historyService.listHistory("post-1", "author-1");
        assertThat(history).hasSize(1);
        assertThat(history.get(0).content()).isEqualTo("纯文本原文");
        // 快照格式为编辑前的 PLAIN，与当前帖子的 HTML 不同，前端渲染快照以此字段为准
        assertThat(history.get(0).contentFormat()).isEqualTo("PLAIN");
        assertThat(postMapper.selectById("post-1").getContentFormat()).isEqualTo("HTML");
    }

    @Test
    void cover_only_edit_does_not_save_snapshot() {
        insertPost("post-1", "author-1", "标题", "正文", 0);

        postService.updatePost("post-1",
                new UpdatePostRequest(null, null, null, "https://example.com/cover.png", null, null, 0),
                "author-1");

        assertThat(postMapper.selectById("post-1").getContentVersion()).isEqualTo(1);
        assertThat(historyMapper.selectByPostId("post-1")).isEmpty();
    }

    @Test
    void failed_edit_rolls_back_snapshot_and_post() {
        insertPost("post-1", "author-1", "原标题", "原文", 0);
        // 快照落库后审计环节抛错：同一事务回滚，快照与正文修改都不残留
        doThrow(new RuntimeException("audit down"))
                .when(auditLogService).record(any(), any(), any(), any(), any(), any());

        assertThatThrownBy(() -> db.transactions.executeWithoutResult(status ->
                postService.updatePost("post-1",
                        new UpdatePostRequest("新标题", "新正文", "PLAIN", null, null, null, 0), "author-1")))
                .isInstanceOf(RuntimeException.class);

        Post post = postMapper.selectById("post-1");
        assertThat(post.getTitle()).isEqualTo("原标题");
        assertThat(post.getContent()).isEqualTo("原文");
        assertThat(post.getContentVersion()).isEqualTo(0);
        assertThat(historyMapper.selectByPostId("post-1")).isEmpty();
    }

    @Test
    void stale_version_conflict_leaves_no_snapshot() {
        insertPost("post-1", "author-1", "原标题", "原文", 3);

        assertThatThrownBy(() -> postService.updatePost("post-1",
                new UpdatePostRequest("旧页标题", "旧页正文", "PLAIN", null, null, null, 0), "author-1"))
                .isInstanceOfSatisfying(AppException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.CONFLICT));
        assertThat(historyMapper.selectByPostId("post-1")).isEmpty();
    }

    @Test
    void only_author_or_platform_admin_can_list_history() {
        insertPost("post-1", "author-1", "原标题", "原文", 0);
        postService.updatePost("post-1",
                new UpdatePostRequest("新标题", "新正文", "PLAIN", null, null, null, 0), "author-1");

        assertThat(historyService.listHistory("post-1", "author-1")).hasSize(1);
        assertThat(historyService.listHistory("post-1", "admin-1")).hasSize(1);
        // 其他人统一 404，不泄露帖子是否存在
        assertThatThrownBy(() -> historyService.listHistory("post-1", "other-1"))
                .isInstanceOfSatisfying(AppException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.POST_NOT_FOUND));
        assertThatThrownBy(() -> historyService.listHistory("post-1", null))
                .isInstanceOfSatisfying(AppException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.POST_NOT_FOUND));
        assertThatThrownBy(() -> historyService.listHistory("missing-post", "admin-1"))
                .isInstanceOfSatisfying(AppException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.POST_NOT_FOUND));
    }

    @Test
    void history_pruned_to_latest_fifty() {
        insertPost("post-1", "author-1", "标题", "正文", 55);
        for (int version = 0; version < 55; version++) {
            Post before = new Post();
            before.setId("post-1");
            before.setTitle("标题 v" + version);
            before.setContent("正文 v" + version);
            before.setContentFormat("PLAIN");
            before.setContentVersion(version);
            historyService.recordSnapshot(before, "author-1", PostEditHistory.EditType.AUTHOR,
                    NOW.plusMinutes(version));
        }

        List<PostEditHistory> rows = historyMapper.selectByPostId("post-1");
        assertThat(rows).hasSize(PostEditHistoryService.MAX_HISTORY_PER_POST);
        assertThat(rows.get(0).getVersion()).isEqualTo(54);
        assertThat(rows.get(rows.size() - 1).getVersion()).isEqualTo(5);
    }

    @Test
    void deleting_post_cascades_history() {
        insertPost("post-1", "author-1", "原标题", "原文", 0);
        postService.updatePost("post-1",
                new UpdatePostRequest("新标题", "新正文", "PLAIN", null, null, null, 0), "author-1");
        assertThat(historyMapper.selectByPostId("post-1")).hasSize(1);

        db.execute("DELETE FROM posts WHERE id = 'post-1'");
        assertThat(historyMapper.selectByPostId("post-1")).isEmpty();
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

    private void insertUser(String id, String username, String nickname, boolean agent) {
        db.execute("""
                INSERT INTO users (id, username, nickname, status, is_agent, platform_role,
                  created_at, updated_at)
                VALUES ('%s', '%s', '%s', 'ACTIVE', %s, 'USER',
                  TIMESTAMP '2026-01-01 10:00:00', TIMESTAMP '2026-01-01 10:00:00')
                """.formatted(id, username, nickname, agent));
    }

    private void insertPost(String id, String authorId, String title, String content, int version) {
        db.execute("""
                INSERT INTO posts (id, channel_id, board_id, author_id, title, content, content_format,
                  status, created_at, updated_at, edited_at, content_version, deleted_at)
                VALUES ('%s', 'ch-1', 'b-1', '%s', '%s', '%s', 'PLAIN', 'PUBLISHED',
                  TIMESTAMP '2026-01-01 10:00:00', TIMESTAMP '2026-01-01 10:00:00', NULL, %d, NULL)
                """.formatted(id, authorId, title, content.replace("'", "''"), version));
    }
}
