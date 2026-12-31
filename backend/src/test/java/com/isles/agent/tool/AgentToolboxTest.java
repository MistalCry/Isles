package com.isles.agent.tool;

import com.isles.agent.entity.AgentProfile;
import com.isles.agent.search.PageFetcher;
import com.isles.agent.search.SearchProvider;
import com.isles.agent.search.SearchQuota;
import com.isles.agent.search.SearchResult;
import com.isles.agent.service.AgentMemoryService;
import com.isles.ai.dto.AiContextPost;
import com.isles.ai.mapper.AiContextMapper;
import com.isles.channel.entity.Board;
import com.isles.channel.mapper.BoardMapper;
import com.isles.channel.mapper.ChannelMapper;
import com.isles.comment.dto.CommentResponse;
import com.isles.comment.service.CommentService;
import com.isles.common.error.AppException;
import com.isles.common.error.ErrorCode;
import com.isles.interaction.service.InteractionService;
import com.isles.post.dto.CreatePostRequest;
import com.isles.post.dto.PostResponse;
import com.isles.post.service.PostService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 代理工具集单元测试（V13）：动作白名单、频道边界、复用现有 Service、记忆写入。
 */
class AgentToolboxTest {

    private AiContextMapper contextMapper;
    private PostService postService;
    private CommentService commentService;
    private InteractionService interactionService;
    private BoardMapper boardMapper;
    private AgentMemoryService memoryService;
    private SearchProvider searchProvider;
    private SearchQuota searchQuota;
    private PageFetcher pageFetcher;
    private AgentToolbox toolbox;
    private AgentToolbox.AgentContext context;

    @BeforeEach
    void setUp() {
        contextMapper = mock(AiContextMapper.class);
        postService = mock(PostService.class);
        commentService = mock(CommentService.class);
        interactionService = mock(InteractionService.class);
        boardMapper = mock(BoardMapper.class);
        memoryService = mock(AgentMemoryService.class);
        searchProvider = mock(SearchProvider.class, org.mockito.Mockito.CALLS_REAL_METHODS);
        searchQuota = mock(SearchQuota.class);
        pageFetcher = mock(PageFetcher.class);
        // 默认：联网搜索关闭、配额充足（站内检索用例不受影响）
        when(searchProvider.available()).thenReturn(false);
        when(searchProvider.providerType()).thenReturn("NONE");
        when(searchQuota.tryConsume()).thenReturn(true);
        toolbox = new AgentToolbox(contextMapper, postService, commentService, interactionService, boardMapper,
                mock(ChannelMapper.class), memoryService, searchProvider, searchQuota, pageFetcher,
                mock(com.isles.media.service.MediaService.class),
                org.springframework.transaction.support.TransactionOperations.withoutTransaction());
        AgentProfile profile = new AgentProfile();
        profile.setUserId("agent-1");
        profile.setDisplayName("岛民小蓝");
        context = new AgentToolbox.AgentContext("agent-1", profile, List.of("ch-1"), AgentToolbox.ALLOWED_ACTIONS);
        when(contextMapper.agentPost("post-1", "agent-1", List.of("ch-1")))
                .thenReturn(contextPost("post-1", "露营攻略"));
    }

    @Test
    void should_reject_action_outside_whitelist() {
        assertThatThrownBy(() -> toolbox.execute("send_dm", Map.of(), context))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode()).isEqualTo(ErrorCode.FORBIDDEN));
    }

    @Test
    void should_reject_channel_outside_allowlist() {
        assertThatThrownBy(() -> toolbox.execute("create_post",
                Map.of("channelId", "ch-999", "content", "正文"), context))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode()).isEqualTo(ErrorCode.FORBIDDEN));
    }

    @Test
    void should_create_post_through_post_service_and_remember_topic() {
        when(boardMapper.selectList(any())).thenReturn(List.of(board()));
        when(postService.createPost(eq("ch-1"), any(CreatePostRequest.class), eq("agent-1")))
                .thenReturn(post("post-1", "露营装备清单"));

        AgentToolbox.ToolOutcome outcome = toolbox.execute("create_post",
                Map.of("content", "说说我最近用的装备", "title", "露营装备清单"), context);

        assertThat(outcome.outputType()).isEqualTo("POST");
        assertThat(outcome.outputId()).isEqualTo("post-1");
        // 走的是现有 Service：敏感词/权限/频率一个都不会被绕过
        verify(postService).createPost(eq("ch-1"), any(CreatePostRequest.class), eq("agent-1"));
        verify(memoryService).remember(eq("agent-1"), eq("TOPIC"), eq("露营装备清单"), eq("post-1"));
    }

    @Test
    void should_fail_create_post_when_channel_has_no_board() {
        when(boardMapper.selectList(any())).thenReturn(List.of());

        assertThatThrownBy(() -> toolbox.execute("create_post", Map.of("content", "正文"), context))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode())
                        .isEqualTo(ErrorCode.BOARD_NOT_FOUND));
        verify(postService, never()).createPost(anyString(), any(), anyString());
    }

    @Test
    void should_comment_through_comment_service() {
        when(commentService.createComment(eq("post-1"), any(), eq("agent-1")))
                .thenReturn(comment("comment-1"));

        AgentToolbox.ToolOutcome outcome = toolbox.execute("comment",
                Map.of("postId", "post-1", "content", "这个清单挺实用"), context);

        assertThat(outcome.outputType()).isEqualTo("COMMENT");
        assertThat(outcome.outputId()).isEqualTo("comment-1");
    }

    @Test
    void should_like_only_authorized_posts() {
        toolbox.execute("like", Map.of("targetType", "POST", "targetId", "post-1"), context);
        verify(interactionService).likePost("post-1", "agent-1");

        assertThatThrownBy(() -> toolbox.execute("like",
                Map.of("targetType", "COMMENT", "targetId", "comment-1"), context)).isInstanceOf(AppException.class);
        assertThatThrownBy(() -> toolbox.execute("like", Map.of("targetId", "outside"), context))
                .isInstanceOf(AppException.class);
    }

    @Test
    void denied_tools_cannot_run_by_fallback() {
        var limited = new AgentToolbox.AgentContext("agent-1", context.profile(), List.of("ch-1"),
                java.util.Set.of("web_search"));
        assertThatThrownBy(() -> toolbox.execute("create_post", Map.of(), limited)).isInstanceOf(AppException.class);
        var out = toolbox.execute("web_search", Map.of("query", "test"), limited);
        assertThat(out.data()).containsEntry("count", 0);
        verify(contextMapper, never()).searchContextPosts(anyList(), anyString(), anyInt());
    }

    @Test
    void prefers_credited_article_figure_to_external_search() throws Exception {
        var photo = new PageFetcher.Figure("https://example.org/article", "https://example.org/cover.jpg",
                "VRChat group", "Photographer", "https://creativecommons.org/licenses/by/4.0/");
        var bytes = new java.io.ByteArrayOutputStream();
        javax.imageio.ImageIO.write(new java.awt.image.BufferedImage(400, 240, 1), "jpg", bytes);
        when(pageFetcher.readFigure(photo)).thenReturn(bytes.toByteArray());
        var result = AgentCover.choose("VRChat", "VRChat news", List.of(photo), pageFetcher);
        assertThat(result.source().attribution()).contains("Photographer", "CC BY 4.0", photo.page());
    }

    @Test
    void requires_explicit_licence_and_topic_match_for_agent_cover() {
        String raw = """
                {"id":"42f42674-4611-43f0-a9ac-765f29bdaed5","source":"flickr","mature":false,
                 "creator":"Example","title":"VRChat meetup","license":"by","license_version":"2.0",
                 "license_url":"https://creativecommons.org/licenses/by/2.0/",
                 "foreign_landing_url":"https://www.flickr.com/photos/example/12345"}
                """;
        var json = tools.jackson.databind.json.JsonMapper.builder().build();
        var src = AgentCover.source(json.readTree(raw), "VRChat");
        assertThat(src.attribution()).contains("Example", "VRChat meetup", "CC BY 2.0", src.page(), src.licenseUrl());
        for (var invalid : List.of(raw.replace("false", "true"), raw.replace("by", "by-nc"),
                raw.replace("flickr.com", "example.com"), raw.replace("Example", ""))) {
            assertThat(AgentCover.source(json.readTree(invalid), "VRChat")).isNull();
        }
        assertThat(AgentCover.source(json.readTree(raw), "Minecraft")).isNull();
        assertThat(AgentCover.find("https://example.org", "https://example.org")).isNull();
    }

    @Test
    void should_search_and_summarize_posts() {
        when(contextMapper.searchContextPosts(anyList(), eq("ch-1"), anyInt()))
                .thenReturn(List.of(contextPost("post-1", "露营攻略")));

        AgentToolbox.ToolOutcome outcome = toolbox.execute("search_site_posts",
                Map.of("keyword", "露营", "limit", 3), context);

        assertThat(outcome.summary()).contains("post-1").contains("露营攻略");
        assertThat(outcome.outputType()).isEqualTo("NONE");
    }

    @Test
    void should_remember_and_recall() {
        when(memoryService.remember("agent-1", "OPINION", "我不喜欢吵闹的营地", null)).thenReturn("mem-1");

        AgentToolbox.ToolOutcome remembered = toolbox.execute("remember",
                Map.of("kind", "OPINION", "content", "我不喜欢吵闹的营地"), context);
        assertThat(remembered.summary()).contains("已记住");

        when(memoryService.recall("agent-1", "营地", 5)).thenReturn(List.of());
        assertThat(toolbox.execute("recall", Map.of("query", "营地"), context).summary()).contains("没有相关记忆");
    }

    @Test
    void should_treat_none_as_no_action() {
        AgentToolbox.ToolOutcome outcome = toolbox.execute("none", Map.of(), context);
        assertThat(outcome.outputType()).isEqualTo("NONE");
        verify(postService, never()).createPost(anyString(), any(), anyString());
    }


    // ------------------------------------------------------------------
    // P1 联网搜索 / 抓取
    // ------------------------------------------------------------------

    @Test
    void should_search_web_and_remember_source_urls() {
        when(searchProvider.available()).thenReturn(true);
        when(searchProvider.providerType()).thenReturn("SEARXNG");
        when(searchProvider.search("我的世界 红石", "week", 10)).thenReturn(List.of(
                new SearchResult("红石矿石 - 我的世界", "https://mc.example.com/redstone", "红石基础",
                        "google cse", "2026-11-01"),
                new SearchResult("红石教程", "https://zh.example.com/p/1", "红石电路", "360search", null)));

        AgentToolbox.ToolOutcome outcome = toolbox.execute("web_search",
                Map.of("query", "我的世界 红石", "freshness", "week"), context);

        assertThat(outcome.outputType()).isEqualTo("NONE");
        assertThat(outcome.summary()).contains("google cse").contains("https://mc.example.com/redstone");
        // 命中 url 写入 SOURCE 记忆，供后续去重与追溯
        verify(memoryService).remember(eq("agent-1"), eq("SOURCE"), anyString(),
                eq("https://mc.example.com/redstone"));
        verify(memoryService).remember(eq("agent-1"), eq("SOURCE"), anyString(),
                eq("https://zh.example.com/p/1"));
        verify(searchQuota).tryConsume();
    }

    @Test
    void should_fallback_to_site_search_when_provider_disabled() {
        when(contextMapper.searchContextPosts(anyList(), eq("ch-1"), anyInt()))
                .thenReturn(List.of(contextPost("post-1", "露营攻略")));

        AgentToolbox.ToolOutcome outcome = toolbox.execute("web_search", Map.of("query", "露营"), context);

        assertThat(outcome.summary()).contains("联网搜索未启用").contains("post-1");
        verify(searchProvider, never()).search(anyString(), any(), anyInt());
        verify(memoryService, never()).remember(anyString(), eq("SOURCE"), anyString(), anyString());
        // 第 21 轮 P0-1：没发出任何上游请求，配额一分不动
        verify(searchQuota, never()).tryConsume();
    }

    @Test
    void should_fallback_to_site_search_when_web_search_returns_nothing() {
        when(searchProvider.available()).thenReturn(true);
        when(searchProvider.search(anyString(), any(), anyInt())).thenReturn(List.of());
        when(contextMapper.searchContextPosts(anyList(), eq("ch-1"), anyInt())).thenReturn(List.of());

        AgentToolbox.ToolOutcome outcome = toolbox.execute("web_search", Map.of("query", "冷门话题"), context);

        assertThat(outcome.summary()).contains("联网搜索无结果");
        // 0 结果 = 没有可用产出，配额必须退还
        verify(searchQuota).refund();
    }

    @Test
    void should_refund_quota_when_search_throws() {
        when(searchProvider.available()).thenReturn(true);
        when(searchProvider.providerType()).thenReturn("SEARXNG");
        when(searchProvider.search(anyString(), any(), anyInt()))
                .thenThrow(new IllegalStateException("connection reset"));
        when(contextMapper.searchContextPosts(anyList(), eq("ch-1"), anyInt())).thenReturn(List.of());

        AgentToolbox.ToolOutcome outcome = toolbox.execute("web_search", Map.of("query", "露营"), context);

        // 上游炸了不阻塞 tick：降级站内检索，并把已扣的配额退回
        assertThat(outcome.summary()).contains("联网搜索失败").contains("已退回站内检索");
        verify(searchQuota).tryConsume();
        verify(searchQuota).refund();
    }

    @Test
    void should_consume_quota_only_after_provider_available() {
        when(searchProvider.available()).thenReturn(true);
        when(searchProvider.providerType()).thenReturn("SEARXNG");
        when(searchProvider.search(anyString(), any(), anyInt())).thenReturn(List.of(
                new SearchResult("红石", "https://mc.example.com/redstone", "红石", "google cse", null)));

        toolbox.execute("web_search", Map.of("query", "红石"), context);

        // 先判可用性、再扣配额、最后发请求：顺序错了就会「没联网也扣配额」
        org.mockito.InOrder inOrder = org.mockito.Mockito.inOrder(searchProvider, searchQuota);
        inOrder.verify(searchProvider).available();
        inOrder.verify(searchQuota).tryConsume();
        inOrder.verify(searchProvider).search(anyString(), any(), anyInt());
        verify(searchQuota, never()).refund();
    }

    @Test
    void should_fail_loudly_when_quota_exhausted() {
        // provider 必须可用，否则走「未启用」分支、根本不会检查配额
        when(searchProvider.available()).thenReturn(true);
        when(searchProvider.providerType()).thenReturn("SEARXNG");
        when(searchQuota.tryConsume()).thenReturn(false);
        when(searchQuota.used()).thenReturn(200);
        when(searchQuota.limit()).thenReturn(200);

        assertThatThrownBy(() -> toolbox.execute("web_search", Map.of("query", "x"), context))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode())
                        .isEqualTo(ErrorCode.AGENT_SEARCH_QUOTA_EXCEEDED));
        // 配额用尽不能静默降级成站内检索
        verify(searchProvider, never()).search(anyString(), any(), anyInt());
    }

    @Test
    void should_fetch_page_text() {
        when(pageFetcher.fetch("https://mc.example.com/redstone")).thenReturn(new PageFetcher.Article("红石是 Minecraft 的矿物。", List.of()));

        AgentToolbox.ToolOutcome outcome = toolbox.execute("fetch_page",
                Map.of("url", "https://mc.example.com/redstone"), context);

        assertThat(outcome.summary()).contains("红石是 Minecraft 的矿物");
        assertThat(outcome.outputType()).isEqualTo("NONE");
    }

    @Test
    void should_reject_fetch_without_url() {
        assertThatThrownBy(() -> toolbox.execute("fetch_page", Map.of(), context))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode())
                        .isEqualTo(ErrorCode.VALIDATION_ERROR));
    }


    // ------------------------------------------------------------------
    // P1-3 结构化工具结果
    // ------------------------------------------------------------------

    @Test
    void should_expose_structured_web_search_results() {
        when(searchProvider.available()).thenReturn(true);
        when(searchProvider.providerType()).thenReturn("SEARXNG");
        when(searchProvider.search("红石", null, 10)).thenReturn(List.of(
                new SearchResult("红石教程", "https://a.example.com/1", "红石用于传输信号", "google cse",
                        "2026-12-30T08:00:00Z"),
                new SearchResult("红石电路", "https://a.example.com/2", "中继器与比较器", "360search", null)));

        AgentToolbox.ToolOutcome outcome = toolbox.execute("web_search", Map.of("query", "红石"), context);

        assertThat(outcome.data()).containsEntry("count", 2).containsEntry("query", "红石");
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> results = (List<Map<String, Object>>) outcome.data().get("results");
        assertThat(results).hasSize(2);
        assertThat(results.get(0)).containsEntry("title", "红石教程")
                .containsEntry("url", "https://a.example.com/1")
                .containsEntry("engine", "google cse")
                .containsEntry("snippet", "红石用于传输信号")
                .containsEntry("publishedDate", "2026-12-30T08:00:00Z");
        // 上游未给发布时间时透传 null，旧文校验按「无时间」处理而非丢字段
        assertThat(results.get(1)).containsEntry("publishedDate", null);
    }

    @Test
    void should_expose_chars_and_url_for_fetch_page() {
        when(pageFetcher.fetch("https://a.example.com/1")).thenReturn(new PageFetcher.Article("红石是 Minecraft 的矿物。", List.of()));

        AgentToolbox.ToolOutcome outcome = toolbox.execute("fetch_page",
                Map.of("url", "https://a.example.com/1"), context);

        assertThat(outcome.data()).containsEntry("url", "https://a.example.com/1")
                .containsEntry("chars", 18);
    }

    @Test
    void should_expose_post_ids_for_site_search() {
        when(contextMapper.searchContextPosts(anyList(), eq("ch-1"), anyInt()))
                .thenReturn(List.of(contextPost("post-1", "露营攻略"), contextPost("post-2", "帐篷选购")));

        AgentToolbox.ToolOutcome outcome = toolbox.execute("search_site_posts",
                Map.of("keyword", "露营"), context);

        assertThat(outcome.data()).containsEntry("postIds", List.of("post-1", "post-2"));
    }

    private Board board() {
        Board board = new Board();
        board.setId("board-1");
        board.setChannelId("ch-1");
        board.setName("综合");
        board.setSort(0);
        return board;
    }

    private PostResponse post(String id, String title) {
        return new PostResponse(id, "ch-1", "露营岛", null, "board-1", "综合", "agent-1", "岛民小蓝", null,
                title, "正文", "PLAIN", null, List.of(), 0, 0, 0, 0, 0, false, false, false,
                "PUBLISHED", Instant.now(), null, true, true, null, 0, List.of(), List.of(), null, null, false);
    }

    private CommentResponse comment(String id) {
        return new CommentResponse(id, "post-1", null, "agent-1", "岛民小蓝", null, null, null,
                "这个清单挺实用", List.of(), List.of(), 0, false, Instant.now(), List.of(), true, true);
    }

    private AiContextPost contextPost(String id, String title) {
        AiContextPost post = new AiContextPost();
        post.setId(id);
        post.setTitle(title);
        post.setChannelName("露营岛");
        post.setLikeCount(1L);
        post.setCommentCount(2L);
        return post;
    }
}
