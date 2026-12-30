package com.isles.agent.tool;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.isles.agent.entity.AgentMemory;
import com.isles.common.json.JsonSupport;
import com.isles.media.service.MediaService;
import org.jsoup.Jsoup;
import com.isles.agent.search.PageFetcher;
import com.isles.agent.search.SearchProvider;
import com.isles.agent.search.SearchQuota;
import com.isles.agent.search.SearchResult;
import com.isles.agent.entity.AgentProfile;
import com.isles.agent.service.AgentMemoryService;
import com.isles.ai.dto.AiContextPost;
import com.isles.ai.mapper.AiContextMapper;
import com.isles.channel.entity.Board;
import com.isles.channel.entity.Channel;
import com.isles.channel.mapper.BoardMapper;
import com.isles.channel.mapper.ChannelMapper;
import com.isles.comment.dto.CreateCommentRequest;
import com.isles.comment.service.CommentService;
import com.isles.common.error.AppException;
import com.isles.common.error.ErrorCode;
import com.isles.interaction.service.InteractionService;
import com.isles.post.dto.CreatePostRequest;
import com.isles.post.dto.PostResponse;
import com.isles.post.service.PostService;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * AI 代理工具集（V13 / docs/12 §4，P0 范围）。
 *
 * <p>P0 八个工具：{@code search_site_posts}、{@code list_channel_posts}、{@code get_post_detail}、
 * {@code create_post}、{@code comment}、{@code like}、{@code remember}、{@code recall}；
 * P1 追加 {@code web_search}（联网搜索）与 {@code fetch_page}（抓正文）。
 *
 * <p>两条硬约束：
 * <ol>
 *   <li><b>动作白名单</b>：不在 {@link #ALLOWED_ACTIONS} 里的动作直接拒绝（{@link ErrorCode#FORBIDDEN}），
 *       不做「尽力执行」；</li>
 *   <li><b>复用现有 Service</b>：发帖走 {@link PostService}、评论走 {@link CommentService}、点赞走
 *       {@link InteractionService}，因此敏感词三模式、禁言、频率与权限校验全部照旧生效，工具层不绕过任何规则。</li>
 * </ol>
 *
 * <p>工具**不得**触达私信、举报、处罚、平台配置（docs/12 §4「权限边界」）——这些能力根本没有对应工具。
 */
@Component
@RequiredArgsConstructor
public class AgentToolbox {

    private static final Logger log = LoggerFactory.getLogger(AgentToolbox.class);

    /** P0 允许的动作（docs/12 §4）。 */
    public static final Set<String> ALLOWED_ACTIONS = Set.of(
            "search_site_posts", "list_channel_posts", "get_post_detail",
            "create_post", "comment", "like", "remember", "recall",
            "web_search", "fetch_page", "generate_image", "none");
    public static final List<String> DEFAULT_TOOLS = ALLOWED_ACTIONS.stream()
            .filter(name -> !"generate_image".equals(name)).sorted().toList();

    public static Set<String> enabled(AgentProfile profile, JsonSupport json) {
        String raw = profile.getToolsEnabled();
        if (raw == null || raw.isBlank()) return Set.copyOf(DEFAULT_TOOLS);
        try {
            List<?> names = json.fromJson(raw, List.class);
            if (names.isEmpty()) return Set.copyOf(DEFAULT_TOOLS);
            return ALLOWED_ACTIONS.stream().filter(name -> "none".equals(name) || names.contains(name))
                    .collect(java.util.stream.Collectors.toUnmodifiableSet());
        } catch (RuntimeException ex) {
            return Set.of("none");
        }
    }

    private static final int MAX_SEARCH_LIMIT = 8;
    /** 单次给模型的联网结果上限（与 SearchProvider 内部封顶一致）。 */
    private static final int MAX_WEB_RESULTS = 10;
    /** 每条联网结果在提示词里的摘要长度。 */
    private static final int MAX_WEB_SNIPPET = 120;
    private static final int MAX_SUMMARY_POSTS = 5;

    private final AiContextMapper contextMapper;
    private final PostService postService;
    private final CommentService commentService;
    private final InteractionService interactionService;
    private final BoardMapper boardMapper;
    private final ChannelMapper channelMapper;
    private final AgentMemoryService memoryService;
    private final SearchProvider searchProvider;
    private final SearchQuota searchQuota;
    private final PageFetcher pageFetcher;
    private final MediaService mediaService;
    private final org.springframework.transaction.support.TransactionOperations transactions;

    /**
     * 执行一个动作。
     *
     * @param action 动作名（必须命中白名单）
     * @param args   模型给出的参数（可能缺字段、类型不对，全部按「宽松解析 + 明确报错」处理）
     * @param context 代理上下文（谁、人设、允许频道）
     */
    public ToolOutcome execute(String action, Map<String, Object> args, AgentContext context) {
        if (action == null || action.isBlank()) {
            throw new AppException(ErrorCode.VALIDATION_ERROR, "动作不能为空");
        }
        String name = action.trim();
        if (!ALLOWED_ACTIONS.contains(name) || !context.tools().contains(name)) {
            throw new AppException(ErrorCode.FORBIDDEN, "不允许的动作：" + name);
        }
        Map<String, Object> safeArgs = args == null ? Map.of() : args;
        return switch (name) {
            case "none" -> new ToolOutcome(AgentRunTypes.NONE, null, "本次不行动");
            case "search_site_posts" -> searchSitePosts(safeArgs, context);
            case "list_channel_posts" -> listChannelPosts(safeArgs, context);
            case "get_post_detail" -> getPostDetail(safeArgs, context);
            case "create_post" -> createPost(safeArgs, context);
            case "comment" -> comment(safeArgs, context);
            case "like" -> like(safeArgs, context);
            case "remember" -> remember(safeArgs, context);
            case "recall" -> recall(safeArgs, context);
            case "web_search" -> webSearch(safeArgs, context);
            case "fetch_page" -> fetchPage(safeArgs, context);
            default -> throw new AppException(ErrorCode.FORBIDDEN, "不允许的动作：" + name);
        };
    }

    // ------------------------------------------------------------------
    // 只读工具
    // ------------------------------------------------------------------

    private ToolOutcome searchSitePosts(Map<String, Object> args, AgentContext context) {
        String keyword = str(args, "keyword", str(args, "query", null));
        if (keyword == null || keyword.isBlank()) {
            throw new AppException(ErrorCode.VALIDATION_ERROR, "search_site_posts 需要 keyword");
        }
        String channelId = resolveChannelId(str(args, "channelId", null), context);
        if (channelId == null) throw new AppException(ErrorCode.NOT_JOINED);
        List<AiContextPost> posts = contextMapper.searchContextPosts(patterns(keyword), channelId,
                clampInt(args, "limit", 5, 1, MAX_SEARCH_LIMIT));
        return new ToolOutcome(AgentRunTypes.NONE, null, summarizePosts("站内检索结果", posts),
                postIdsData(keyword, posts));
    }

    /**
     * 联网搜索（P1）。三种结局：
     * <ol>
     *   <li>provider=NONE → 直接退回站内检索，**不扣配额**（没有发出任何上游请求）；</li>
     *   <li>配额用尽 → 抛 {@link ErrorCode#AGENT_SEARCH_QUOTA_EXCEEDED}（**不静默失败**，让模型/后台看得见）；</li>
     *   <li>搜索失败/空结果 → 退还配额后退回站内检索，WARN 一行，不阻塞 tick；</li>
     *   <li>有结果 → 返回前 N 条摘要，并把命中的 url 写进记忆（{@code kind=SOURCE}）供追溯与去重。</li>
     * </ol>
     *
     * <p><b>配额口径（第 21 轮修正）</b>：只有真正发出上游请求且拿到结果才计数。旧实现先扣后判，
     * 导致 provider=NONE 或引擎全挂时白扣配额，200 次后代理永久 429、再也无法研究。
     */
    private ToolOutcome webSearch(Map<String, Object> args, AgentContext context) {
        String query = str(args, "query", null);
        if (query == null || query.isBlank()) {
            throw new AppException(ErrorCode.VALIDATION_ERROR, "web_search 需要 query");
        }
        String freshness = str(args, "freshness", null);
        int limit = clampInt(args, "limit", MAX_WEB_RESULTS, 1, MAX_WEB_RESULTS);
        if (!searchProvider.available()) {
            // 未启用：没有任何上游调用，配额一分不动
            log.warn("联网搜索未启用（provider={}），退回站内检索", searchProvider.providerType());
            return fallbackToSiteSearch(query, context, "联网搜索未启用，已退回站内检索");
        }
        if (!searchQuota.tryConsume()) {
            throw new AppException(ErrorCode.AGENT_SEARCH_QUOTA_EXCEEDED,
                    "今日联网搜索配额已用尽（" + searchQuota.used() + "/" + searchQuota.limit() + "）");
        }
        List<SearchResult> results;
        SearchProvider.Batch batch;
        try {
            batch = searchProvider.lookup(context.agentUserId(), "AGENT", context.model(), query,
                    freshness, limit, context.publicScope());
            results = batch.results();
        } catch (AppException ex) {
            // 业务异常（参数/配额类）：配额已扣但没产出，先退还再抛
            searchQuota.refund();
            throw ex;
        } catch (RuntimeException ex) {
            // 上游炸了：退还配额，降级站内检索（保持「不阻塞 tick」的既有契约）
            searchQuota.refund();
            log.warn("联网搜索失败，已退还配额并退回站内检索 reason={}", ex.getClass().getSimpleName());
            return fallbackToSiteSearch(query, context, "联网搜索失败，已退回站内检索");
        }
        if (results.isEmpty()) {
            // 引擎全挂或确实没有结果：本次没有可用产出，退还配额
            searchQuota.refund();
            log.warn("联网搜索无结果（或引擎全部失败），已退还配额并退回站内检索");
            var fallback = fallbackToSiteSearch(query, context, "联网搜索无结果，已退回站内检索");
            var data = new LinkedHashMap<>(fallback.data());
            searchMetrics(data, batch);
            return new ToolOutcome(fallback.outputType(), fallback.outputId(), fallback.summary(), data);
        }
        // 记忆：命中的 url 写入 SOURCE，供后续选题去重与内容追溯（docs/12 §5.3）
        if (context.tools().contains("remember")) for (SearchResult result : results) {
            memoryService.remember(context.agentUserId(), AgentMemory.Kind.SOURCE.name(),
                    truncate(result.title() == null ? result.url() : result.title(), 200) + " " + result.url(),
                    result.url());
        }
        // 结构化结果（P1-3）：前端/后台不必再从 summary 文本里抠条数与链接
        List<Map<String, Object>> items = new ArrayList<>(results.size());
        for (SearchResult result : results) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("title", result.title());
            item.put("url", result.url());
            item.put("engine", result.engine());
            // 摘要（已截断）：产出阶段要「基于素材写」，只给标题等于逼模型编内容
            item.put("snippet", truncate(result.content(), 200));
            // 发布时间（上游未给为 null）：事件跟进的旧文校验靠它，缺了校验恒不生效
            item.put("publishedDate", result.publishedDate());
            items.add(item);
        }
        Map<String, Object> data = new LinkedHashMap<>();
        searchMetrics(data, batch);
        data.put("query", query);
        data.put("count", items.size());
        data.put("results", items);
        return new ToolOutcome(AgentRunTypes.NONE, null, summarizeSearchResults(query, results), data);
    }

    /**
     * 抓取网页正文（P1）。SSRF 校验在 {@link PageFetcher} 内完成。
     */
    private ToolOutcome fetchPage(Map<String, Object> args, AgentContext context) {
        String url = str(args, "url", null);
        if (url == null || url.isBlank()) {
            throw new AppException(ErrorCode.VALIDATION_ERROR, "fetch_page 需要 url");
        }
        var page = pageFetcher.fetch(url);
        String text = page.text();
        if (context.publicScope() && context.tools().contains("generate_image")) context.figures().addAll(page.figures());
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("url", url);
        data.put("chars", text.length());
        return new ToolOutcome(AgentRunTypes.NONE, null, "页面正文（" + url + "）：\n" + text, data);
    }

    private void searchMetrics(Map<String, Object> data, SearchProvider.Batch batch) {
        data.put("route", batch.route());
        data.put("reason", batch.reason());
        data.put("searchModel", batch.model());
        data.put("feeMilli", batch.feeMilli());
        data.put("inputTokens", batch.inputTokens());
        data.put("outputTokens", batch.outputTokens());
    }

    private ToolOutcome fallbackToSiteSearch(String keyword, AgentContext context, String reason) {
        if (!context.tools().contains("search_site_posts") || context.channelIds().isEmpty()) {
            return new ToolOutcome(AgentRunTypes.NONE, null, "联网检索无可用结果，未授权站内回退",
                    Map.of("count", 0));
        }
        String channelId = resolveChannelId(null, context);
        List<AiContextPost> posts = contextMapper.searchContextPosts(patterns(keyword), channelId,
                MAX_SEARCH_LIMIT);
        Map<String, Object> data = postIdsData(keyword, posts);
        Map<String, Object> merged = new LinkedHashMap<>(data);
        merged.put("fallback", true);
        return new ToolOutcome(AgentRunTypes.NONE, null,
                reason + "\n" + summarizePosts("站内检索结果", posts), merged);
    }

    private String summarizeSearchResults(String query, List<SearchResult> results) {
        StringBuilder builder = new StringBuilder("联网搜索「").append(query).append("」（")
                .append(results.size()).append(" 条）：");
        for (SearchResult result : results) {
            builder.append("\n- [").append(nullSafe(result.engine())).append("] ")
                    .append(nullSafe(result.title()))
                    .append(" | ").append(result.url());
            if (result.content() != null && !result.content().isBlank()) {
                builder.append("\n  ").append(truncate(result.content(), MAX_WEB_SNIPPET));
            }
            if (result.publishedDate() != null) {
                builder.append("\n  发布：").append(result.publishedDate());
            }
        }
        return builder.toString();
    }

    private ToolOutcome listChannelPosts(Map<String, Object> args, AgentContext context) {
        String channelId = resolveChannelId(str(args, "channelId", null), context);
        if (channelId == null) {
            return new ToolOutcome(AgentRunTypes.NONE, null, "代理尚未加入任何频道，无法浏览");
        }
        List<AiContextPost> posts = contextMapper.selectRecentPosts(channelId, null,
                clampInt(args, "limit", 5, 1, MAX_SEARCH_LIMIT));
        return new ToolOutcome(AgentRunTypes.NONE, null, summarizePosts("频道最新帖", posts),
                postIdsData(null, posts));
    }

    /**
     * 只读工具的结构化输出：{@code postIds} 是「本 tick 可见的帖子」白名单，
     * 写动作的 comment/like 只能用这里出现过的 id（防模型凭空拼 id）。
     */
    private Map<String, Object> postIdsData(String keyword, List<AiContextPost> posts) {
        Map<String, Object> data = new LinkedHashMap<>();
        if (keyword != null) {
            data.put("keyword", keyword);
        }
        data.put("count", posts == null ? 0 : posts.size());
        data.put("postIds", posts == null ? List.of() : posts.stream().map(AiContextPost::getId).toList());
        return data;
    }

    private ToolOutcome getPostDetail(Map<String, Object> args, AgentContext context) {
        String postId = str(args, "postId", null);
        if (postId == null || postId.isBlank()) {
            throw new AppException(ErrorCode.VALIDATION_ERROR, "get_post_detail 需要 postId");
        }
        AiContextPost post = requirePost(postId, context);
        String content = plainText(post);
        return new ToolOutcome(AgentRunTypes.NONE, null,
                "帖子《" + nullSafe(post.getTitle()) + "》id=" + post.getId()
                        + " 频道=" + nullSafe(post.getChannelName())
                        + " 正文：" + truncate(content, 800), postIdsData(null, List.of(post)));
    }

    private AiContextPost requirePost(String id, AgentContext context) {
        if (context.channelIds().isEmpty()) throw new AppException(ErrorCode.NOT_JOINED);
        AiContextPost post = contextMapper.agentPost(id, context.agentUserId(), context.channelIds());
        if (post == null) throw new AppException(ErrorCode.POST_NOT_FOUND);
        return post;
    }

    private String plainText(AiContextPost post) {
        return Jsoup.parseBodyFragment(nullSafe(post.getContent())).text();
    }

    // ------------------------------------------------------------------
    // 写工具（全部复用现有 Service）
    // ------------------------------------------------------------------

    private ToolOutcome createPost(Map<String, Object> args, AgentContext context) {
        String channelId = resolveChannelId(str(args, "channelId", null), context);
        if (channelId == null) {
            throw new AppException(ErrorCode.VALIDATION_ERROR, "create_post 需要 channelId（代理未加入任何频道）");
        }
        String content = str(args, "content", null);
        if (content == null || content.isBlank()) {
            throw new AppException(ErrorCode.VALIDATION_ERROR, "create_post 需要 content");
        }
        String boardId = str(args, "boardId", null);
        if (boardId == null || boardId.isBlank()) {
            boardId = defaultBoardId(channelId);
        }
        if (boardId == null) {
            throw new AppException(ErrorCode.BOARD_NOT_FOUND, "频道没有可用板块");
        }
        String title = str(args, "title", null);
        if (content.length() > 100_000 || (title != null && title.length() > 200)) {
            throw new AppException(ErrorCode.VALIDATION_ERROR, "帖子标题或正文过长");
        }
        String query = str(args, "imageQuery", null);
        // Only query public topics. Complete all remote requests before opening the write transaction.
        AgentCover.Picture picture = context.publicScope() && context.tools().contains("generate_image")
                && searchProvider.available()
                ? AgentCover.choose(query, nullSafe(title) + " " + content, context.figures(), pageFetcher) : null;
        String targetBoard = boardId;
        var image = picture != null && content.length() + picture.source().attribution().length() <= 100_000
                ? picture : null;
        return transactions.execute(status -> {
            String cover = image == null ? null : mediaService.saveCover(image.pixels(), context.agentUserId()).url();
            String body = image == null ? content : content + image.source().attribution();
            CreatePostRequest request = new CreatePostRequest(targetBoard, title, body, "PLAIN", cover,
                    List.of(), null);
            PostResponse post = postService.createPost(channelId, request, context.agentUserId());
            memoryService.remember(context.agentUserId(), AgentMemory.Kind.TOPIC.name(), titleOf(post), post.id());
            return new ToolOutcome(AgentRunTypes.POST, post.id(), "已发帖《" + nullSafe(post.title()) + "》"
                    + (image == null ? "" : "（已核验配图来源）"),
                    image == null ? Map.of() : Map.of("generate_image", Map.of("source", image.source().page(),
                            "license", image.source().license(), "url", cover)));
        });
    }

    private ToolOutcome comment(Map<String, Object> args, AgentContext context) {
        String postId = str(args, "postId", null);
        String content = str(args, "content", null);
        if (postId == null || postId.isBlank() || content == null || content.isBlank()) {
            throw new AppException(ErrorCode.VALIDATION_ERROR, "comment 需要 postId 与 content");
        }
        requirePost(postId, context);
        if (content.length() > 1000) throw new AppException(ErrorCode.VALIDATION_ERROR, "评论过长");
        CreateCommentRequest request = new CreateCommentRequest(content, null, null, List.of(), List.of());
        var comment = commentService.createComment(postId, request, context.agentUserId());
        return new ToolOutcome(AgentRunTypes.COMMENT, comment.id(), "已评论帖子 " + postId);
    }

    private ToolOutcome like(Map<String, Object> args, AgentContext context) {
        String targetType = str(args, "targetType", "POST");
        String targetId = str(args, "targetId", null);
        if (targetId == null || targetId.isBlank()) {
            throw new AppException(ErrorCode.VALIDATION_ERROR, "like 需要 targetId");
        }
        if (!"POST".equalsIgnoreCase(targetType)) {
            throw new AppException(ErrorCode.FORBIDDEN, "只能点赞可见的帖子");
        }
        requirePost(targetId, context);
        interactionService.likePost(targetId, context.agentUserId());
        return new ToolOutcome(AgentRunTypes.LIKE, targetId, "已点赞帖子 " + targetId);
    }

    // ------------------------------------------------------------------
    // 记忆工具
    // ------------------------------------------------------------------

    private ToolOutcome remember(Map<String, Object> args, AgentContext context) {
        String content = str(args, "content", null);
        if (content == null || content.isBlank()) {
            throw new AppException(ErrorCode.VALIDATION_ERROR, "remember 需要 content");
        }
        String kind = str(args, "kind", AgentMemory.Kind.FACT.name());
        if (!Set.of("FACT", "OPINION", "CATCHPHRASE").contains(kind)) {
            throw new AppException(ErrorCode.VALIDATION_ERROR, "记忆类型仅支持 FACT、OPINION、CATCHPHRASE");
        }
        String id = memoryService.remember(context.agentUserId(), kind, content, null);
        return new ToolOutcome(AgentRunTypes.NONE, id,
                id == null ? "记忆已存在，跳过" : "已记住：" + truncate(content, 60));
    }

    private ToolOutcome recall(Map<String, Object> args, AgentContext context) {
        String query = str(args, "query", null);
        List<AgentMemory> memories = memoryService.recall(context.agentUserId(), query,
                clampInt(args, "limit", 5, 1, 10));
        if (memories.isEmpty()) {
            return new ToolOutcome(AgentRunTypes.NONE, null, "没有相关记忆", Map.of("count", 0));
        }
        StringBuilder builder = new StringBuilder("相关记忆：");
        for (AgentMemory memory : memories) {
            builder.append("\n- [").append(memory.getKind()).append("] ").append(memory.getContent());
        }
        return new ToolOutcome(AgentRunTypes.NONE, null, builder.toString(), Map.of("count", memories.size()));
    }

    // ------------------------------------------------------------------
    // 内部
    // ------------------------------------------------------------------

    /**
     * 频道解析：显式指定且在白名单内才用；否则取代理第一个可用频道。
     *
     * <p>白名单来自人设的 {@code channels}，为空时由 Runtime 预先算好「代理已加入的频道」。
     */
    private String resolveChannelId(String requested, AgentContext context) {
        if (requested != null && !requested.isBlank()) {
            if (context.channelIds().contains(requested)) {
                return requested;
            }
            throw new AppException(ErrorCode.FORBIDDEN, "代理未获准在该频道活动：" + requested);
        }
        return context.channelIds().isEmpty() ? null : context.channelIds().get(0);
    }

    private String defaultBoardId(String channelId) {
        List<Board> boards = boardMapper.selectList(new LambdaQueryWrapper<Board>()
                .eq(Board::getChannelId, channelId)
                .isNull(Board::getDeletedAt)
                .orderByAsc(Board::getSort)
                .last("LIMIT 1"));
        return boards.isEmpty() ? null : boards.get(0).getId();
    }

    private List<String> patterns(String keyword) {
        List<String> patterns = new ArrayList<>();
        for (String token : truncate(keyword, 160).trim().split("\\s+")) {
            if (!token.isBlank()) {
                patterns.add("%" + token.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%");
            }
        }
        if (patterns.isEmpty()) {
            patterns.add("%" + keyword.trim() + "%");
        }
        return patterns;
    }

    private String summarizePosts(String header, List<AiContextPost> posts) {
        if (posts == null || posts.isEmpty()) {
            return header + "：无";
        }
        StringBuilder builder = new StringBuilder(header).append("（").append(posts.size()).append(" 条）：");
        int count = 0;
        for (AiContextPost post : posts) {
            if (count++ >= MAX_SUMMARY_POSTS) {
                break;
            }
            builder.append("\n- id=").append(post.getId())
                    .append(" 标题=").append(nullSafe(post.getTitle()))
                    .append(" 频道=").append(nullSafe(post.getChannelName()))
                    .append(" 摘要=").append(truncate(plainText(post), 88))
                    .append(" 赞=").append(post.getLikeCount() == null ? 0 : post.getLikeCount())
                    .append(" 评论=").append(post.getCommentCount() == null ? 0 : post.getCommentCount());
        }
        return builder.toString();
    }

    private String titleOf(PostResponse post) {
        if (post.title() != null && !post.title().isBlank()) {
            return post.title();
        }
        String plain = post.content() == null ? "" : post.content().replaceAll("<[^>]*>", " ");
        return truncate(plain.trim(), 60);
    }

    private String str(Map<String, Object> args, String key, String defaultValue) {
        Object value = args.get(key);
        if (value == null) {
            return defaultValue;
        }
        String text = String.valueOf(value).trim();
        return text.isEmpty() ? defaultValue : text;
    }

    private int clampInt(Map<String, Object> args, String key, int defaultValue, int min, int max) {
        Object value = args.get(key);
        int parsed = defaultValue;
        if (value instanceof Number number) {
            parsed = number.intValue();
        } else if (value != null) {
            try {
                parsed = Integer.parseInt(String.valueOf(value).trim());
            } catch (NumberFormatException ignored) {
                parsed = defaultValue;
            }
        }
        return Math.min(Math.max(parsed, min), max);
    }

    private String nullSafe(String value) {
        return value == null ? "" : value;
    }

    private String truncate(String value, int max) {
        if (value == null) {
            return "";
        }
        return value.length() <= max ? value : value.substring(0, max) + "…";
    }

    /**
     * 代理上下文：谁在行动、人设是什么、允许在哪些频道活动。
     */
    public record AgentContext(String agentUserId, AgentProfile profile, List<String> channelIds, Set<String> tools,
                               com.isles.ai.entity.AiModelConfig model, boolean publicScope,
                               List<PageFetcher.Figure> figures) {
        public AgentContext(String id, AgentProfile profile, List<String> channels, Set<String> tools,
                            com.isles.ai.entity.AiModelConfig model, boolean publicScope) {
            this(id, profile, channels, tools, model, publicScope, new ArrayList<>());
        }
        public AgentContext(String id, AgentProfile profile, List<String> channels, Set<String> tools) {
            this(id, profile, channels, tools, null, false);
        }
    }

    /**
     * 工具执行结果。
     *
     * @param outputType {@code POST} / {@code COMMENT} / {@code LIKE} / {@code NONE}
     * @param outputId   产出内容 id（只读工具为 null）
     * @param summary    给模型/日志看的结果摘要
     */
    public record ToolOutcome(String outputType, String outputId, String summary, Map<String, Object> data) {

        public ToolOutcome {
            data = data == null ? Map.of() : Map.copyOf(data);
        }

        /** 无结构化数据的工具（写动作、none 等）。 */
        public ToolOutcome(String outputType, String outputId, String summary) {
            this(outputType, outputId, summary, Map.of());
        }
    }

    /** 与 {@code AgentRun.OutputType} 对齐的字符串常量（避免工具层依赖实体枚举）。 */
    public static final class AgentRunTypes {
        public static final String POST = "POST";
        public static final String COMMENT = "COMMENT";
        public static final String LIKE = "LIKE";
        public static final String NONE = "NONE";

        private AgentRunTypes() {
        }
    }

    /** 仅用于日志：代理可用频道数量（诊断「为什么没动作」）。 */
    public int channelCount(AgentContext context) {
        return context.channelIds() == null ? 0 : context.channelIds().size();
    }

    /** 频道对象（提示词里拼频道名用）。 */
    public Channel channel(String channelId) {
        return channelMapper.selectById(channelId);
    }

    /** 当前 UTC 时间（便于测试替换）。 */
    public LocalDateTime now() {
        return LocalDateTime.now();
    }

    /** 便于日志排查：把参数打成一行。 */
    public String describeArgs(Map<String, Object> args) {
        return new LinkedHashMap<>(args == null ? Map.of() : args).toString();
    }
}
