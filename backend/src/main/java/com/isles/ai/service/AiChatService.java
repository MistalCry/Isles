package com.isles.ai.service;

import com.isles.ai.config.AiProperties;
import com.isles.ai.dto.AiRequests;
import com.isles.ai.dto.AiResponses;
import com.isles.ai.entity.AiConversation;
import com.isles.ai.entity.AiMessage;
import com.isles.ai.entity.AiModelConfig;
import com.isles.ai.entity.ChannelAiSetting;
import com.isles.ai.mapper.ChannelAiSettingMapper;
import com.isles.ai.provider.AiChatMessage;
import com.isles.agent.search.WebSearch;
import com.isles.agent.search.SearchResult;
import com.isles.ai.provider.AiChatRequest;
import com.isles.ai.provider.AiProvider;
import com.isles.ai.provider.AiProviderException;
import com.isles.ai.provider.AiStreamListener;
import com.isles.ai.provider.AiToolCall;
import com.isles.ai.provider.AiToolDefinition;
import com.isles.ai.provider.AiUsage;
import com.isles.ai.tool.AiToolRegistry;
import com.isles.channel.entity.Channel;
import com.isles.channel.mapper.ChannelMapper;
import com.isles.channel.service.ChannelAccessService;
import com.isles.common.error.AppException;
import com.isles.common.error.ErrorCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.MediaType;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

/**
 * 频道问问对话编排（docs/03 FR-AIQA-01/03/04/05/07/08/09、§6.5）。
 *
 * <p>流程：校验会话/频道可见性 → 解析模型 → 配额与并发检查 → 持久化提问 → 检索上下文拼装提示词 →
 * 落库助手占位消息 → 异步调用 Provider 流式生成 → SSE 推送 delta/reasoning → 结束后落库。
 *
 * <p>并发与线程：SSE 请求线程只做同步校验与 emitter 创建；阻塞的模型调用在
 * {@code aiStreamExecutor} 线程池执行，单用户同时只允许一个生成（docs/07 §7「并发 1」）。
 */
@Service
public class AiChatService {

    private static final Logger log = LoggerFactory.getLogger(AiChatService.class);

    private static final String EVENT_META = "meta";
    private static final String EVENT_DELTA = "delta";
    private static final String EVENT_REASONING = "reasoning";
    private static final String EVENT_DONE = "done";
    private static final String EVENT_ERROR = "error";
    /** 来源引用事件：每次回答都会下发（0 命中发空数组），前端以此为准 */
    private static final String EVENT_SOURCES = "sources";
    private static final int FALLBACK_SOURCE_LIMIT = 4;
    private static final int ESTIMATED_CHARS_PER_TOKEN = 4;

    private final AiConversationService conversationService;
    private final AiModelConfigService modelConfigService;
    private final AiContextService contextService;
    private final AiToolLoopService toolLoopService;
    private final AiToolRegistry toolRegistry;
    private final AiImageResolver imageResolver;
    private final AiStreamRegistry streamRegistry;
    private final ChannelAccessService accessService;
    private final ChannelMapper channelMapper;
    private final ChannelAiSettingMapper channelAiSettingMapper;
    private final AiProperties properties;
    private final ThreadPoolTaskExecutor streamExecutor;

    private final java.util.Set<String> activeStreams = ConcurrentHashMap.newKeySet();

    private final WebSearch web;

    public AiChatService(WebSearch web, AiConversationService conversationService,
                         AiModelConfigService modelConfigService,
                         AiContextService contextService,
                         AiToolLoopService toolLoopService,
                         AiToolRegistry toolRegistry,
                         AiImageResolver imageResolver,
                         AiStreamRegistry streamRegistry,
                         ChannelAccessService accessService,
                         ChannelMapper channelMapper,
                         ChannelAiSettingMapper channelAiSettingMapper,
                         AiProperties properties,
                         @Qualifier("aiStreamExecutor") ThreadPoolTaskExecutor streamExecutor) {
        this.conversationService = conversationService;
        this.web = web;
        this.modelConfigService = modelConfigService;
        this.contextService = contextService;
        this.toolLoopService = toolLoopService;
        this.toolRegistry = toolRegistry;
        this.imageResolver = imageResolver;
        this.streamRegistry = streamRegistry;
        this.accessService = accessService;
        this.channelMapper = channelMapper;
        this.channelAiSettingMapper = channelAiSettingMapper;
        this.properties = properties;
        this.streamExecutor = streamExecutor;
    }

    // ---------------------------------------------------------------------
    // 对外入口
    // ---------------------------------------------------------------------

    /**
     * 发送提问（流式）。{@code request.regenerate=true} 等价于对最后一条提问重新生成。
     */
    public SseEmitter streamSend(String conversationId, AiRequests.SendMessageRequest request, String userId) {
        return withStreamSlot(userId, () -> prepareSend(conversationId, request, userId));
    }

    private SseEmitter prepareSend(String conversationId, AiRequests.SendMessageRequest request, String userId) {
        AiConversation conversation = conversationService.requireOwnedConversation(conversationId, userId);
        validateChannelScope(conversation, userId);
        AiModelConfig model = modelConfigService.resolveForChat(
                blankToNull(request.modelConfigId()), conversation.getModelConfigId());

        List<AiMessage> history;
        String question;
        List<String> images;
        String userMessageId;
        if (request.regenerate()) {
            AiMessage lastUserMessage = conversationService.findLastUserMessage(conversationId);
            if (lastUserMessage == null) {
                throw new AppException(ErrorCode.BUSINESS_RULE_VIOLATION, "当前会话还没有可重新生成的提问");
            }
            conversationService.deleteMessagesAfter(conversationId, lastUserMessage.getId());
            history = historyBefore(conversationId, lastUserMessage.getId());
            question = lastUserMessage.getContent();
            images = conversationService.parseImages(lastUserMessage.getImages());
            userMessageId = lastUserMessage.getId();
        } else {
            history = conversationService.recentHistory(conversationId, properties.historyMaxMessages());
            question = request.content().trim();
            images = request.imageUrls() == null ? List.of() : request.imageUrls();
            enforceQuota(userId);
            AiMessage appended = conversationService.appendUserMessage(conversationId, userId, question, images);
            userMessageId = appended == null ? null : appended.getId();
        }
        return startStream(conversation, userId, model, question, images, history, request.deepThinking(), userMessageId);
    }

    /**
     * 重新生成最后一条回答。
     */
    public SseEmitter streamRegenerate(String conversationId, AiRequests.RegenerateRequest request, String userId) {
        return withStreamSlot(userId, () -> prepareRegenerate(conversationId, request, userId));
    }

    private SseEmitter prepareRegenerate(String conversationId, AiRequests.RegenerateRequest request, String userId) {
        AiConversation conversation = conversationService.requireOwnedConversation(conversationId, userId);
        validateChannelScope(conversation, userId);
        AiModelConfig model = modelConfigService.resolveForChat(
                blankToNull(request.modelConfigId()), conversation.getModelConfigId());
        AiMessage lastUserMessage = conversationService.findLastUserMessage(conversationId);
        if (lastUserMessage == null) {
            throw new AppException(ErrorCode.BUSINESS_RULE_VIOLATION, "当前会话还没有可重新生成的提问");
        }
        conversationService.deleteMessagesAfter(conversationId, lastUserMessage.getId());
        List<AiMessage> history = historyBefore(conversationId, lastUserMessage.getId());
        return startStream(conversation, userId, model, lastUserMessage.getContent(),
                conversationService.parseImages(lastUserMessage.getImages()), history, request.deepThinking(),
                lastUserMessage.getId());
    }

    /**
     * 编辑历史提问并重发：截断该提问之后的所有消息，再基于新提问生成回答。
     */
    public SseEmitter streamEdit(String messageId, AiRequests.EditMessageRequest request, String userId) {
        return withStreamSlot(userId, () -> prepareEdit(messageId, request, userId));
    }

    private SseEmitter prepareEdit(String messageId, AiRequests.EditMessageRequest request, String userId) {
        AiMessage message = conversationService.requireUserMessageOwned(messageId, userId);
        AiConversation conversation = conversationService.requireOwnedConversation(message.getConversationId(), userId);
        validateChannelScope(conversation, userId);
        AiModelConfig model = modelConfigService.resolveForChat(
                blankToNull(request.modelConfigId()), conversation.getModelConfigId());
        conversationService.editUserMessage(messageId, userId, request.content());
        List<AiMessage> history = historyBefore(conversation.getId(), messageId);
        return startStream(conversation, userId, model, request.content().trim(),
                conversationService.parseImages(message.getImages()), history, request.deepThinking(), messageId);
    }

    /**
     * 停止生成：置位取消标记，Provider 在下个 chunk 前结束；未在生成中返回 stopped=false。
     */
    public AiResponses.StopResponse stop(String messageId, String userId) {
        return new AiResponses.StopResponse(streamRegistry.cancel(messageId, userId));
    }

    // ---------------------------------------------------------------------
    // 流式执行
    // ---------------------------------------------------------------------

    private SseEmitter startStream(AiConversation conversation, String userId, AiModelConfig selected, String question,
                                   List<String> images, List<AiMessage> history, boolean deepThinking,
                                   String userMessageId) {
        List<String> resolvedImages = imageResolver.resolveAll(images);
        AiModelConfig model = modelConfigService.routeImages(selected, !resolvedImages.isEmpty());
        deepThinking = deepThinking && Boolean.TRUE.equals(model.getReasoningEnabled());
        String notice = model != selected ? "本次图片由视觉兜底模型 " + model.getName() + " 处理" : null;
        if (!images.isEmpty() && resolvedImages.isEmpty()) notice = "图片读取失败，本次仅处理文字";
        else if (images.stream().distinct().count() > resolvedImages.size()) {
            notice = (notice == null ? "" : notice + "。") + "部分图片无法读取，已跳过";
        }
        boolean visionEnabled = Boolean.TRUE.equals(model.getVisionEnabled());
        int ignoredImages = 0;
        if (!resolvedImages.isEmpty() && !visionEnabled) {
            // 模型不支持视觉时降级为纯文本（docs/03 FR-AIQA-04），并告诉模型「有图但被忽略」，
            // 避免模型因为看不到图而反问或报 400
            log.info("模型未开启视觉能力，图片降级为纯文本 modelConfigId={} count={}",
                    model.getId(), resolvedImages.size());
            notice = "当前模型不支持视觉且没有配置视觉兜底，图片已忽略";
            ignoredImages = resolvedImages.size();
            resolvedImages = List.of();
        }
        AiContextService.AiPromptRequest promptRequest = new AiContextService.AiPromptRequest(
                conversation.getScope(),
                conversation.getChannelId(),
                channelName(conversation),
                question,
                resolvedImages,
                history,
                deepThinking,
                assistantPersona(conversation));
        // 工具调用模式：不预置检索结果，由模型主动检索；其余模型保持原有关键词检索
        boolean toolMode = Boolean.TRUE.equals(model.getToolCallEnabled());
        AiContextService.AiPrompt prompt = toolMode
                ? contextService.buildToolPrompt(promptRequest)
                : contextService.buildPrompt(promptRequest);
        if (!visionEnabled) {
            // 兜底：历史/提示词里若带图片 part（多模态历史），一并剥离并统计
            PromptCleanup cleanup = stripImages(prompt.messages(), ignoredImages);
            if (cleanup.ignored() > 0) {
                List<AiChatMessage> cleaned = new ArrayList<>(cleanup.messages());
                cleaned.add(AiChatMessage.system("当前模型不支持图片，已忽略 " + cleanup.ignored()
                        + " 张图片；如需理解图片内容请切换到支持视觉的模型。"));
                prompt = new AiContextService.AiPrompt(cleaned, prompt.sources());
            }
        }
        List<AiResponses.SourceResponse> initialSources = prompt.sources();
        if (toolMode && initialSources.isEmpty()) {
            // meta 事件早于工具执行：先给一份关键词兜底引用，工具跑完后用 sources 事件覆盖为真实命中
            initialSources = contextService.toSources(contextService.retrieve(question,
                    channelScoped(conversation) ? conversation.getChannelId() : null, FALLBACK_SOURCE_LIMIT));
        }
        String sourcesJson = conversationService.toSourcesJson(prompt.sources());

        // 先落库占位消息：meta 事件用同一 id，前端停止/刷新都能定位
        AiMessage placeholder = conversationService.createAssistantPlaceholder(
                conversation.getId(), userId, sourcesJson, model.getModel(), model.getId());
        streamRegistry.register(placeholder.getId(), userId);

        SseEmitter emitter = new SseEmitter(Math.max(10, properties.streamTimeoutSeconds()) * 1000L);
        StreamTask task = new StreamTask(conversation.getId(), userId, model, prompt, sourcesJson,
                placeholder.getId(), userMessageId, deepThinking, promptRequest, toolMode, channelScoped(conversation),
                conversation.getChannelId(), initialSources, notice, !images.isEmpty());
        emitter.onTimeout(() -> streamRegistry.cancel(placeholder.getId(), userId));
        emitter.onError(ex -> streamRegistry.cancel(placeholder.getId(), userId));
        try {
            streamExecutor.execute(() -> runStream(emitter, task));
        } catch (RejectedExecutionException ex) {
            streamRegistry.remove(placeholder.getId());
            failPlaceholder(task, AiMessage.Status.FAILED, "");
            throw new AppException(ErrorCode.RATE_LIMITED, "AI 服务繁忙，请稍后再试");
        }
        return emitter;
    }

    private record StreamResult(List<AiResponses.SourceResponse> sources, int rounds) {}

    /**
     * 网页结果去重，保持首次顺序使 [Wn] 编号稳定（素材编号与来源组装共用本函数结果）。
     *
     * <p>两层：规范化 URL 相同（同篇文章多引擎返回）；同站近重复——同注册域名且
     * 标题二元组相似度高，或共享标志性数字（同站同数据、标题写法不同，如在线人数报道）。
     */
    static List<SearchResult> dedupeWebResults(List<SearchResult> items) {
        if (items == null || items.isEmpty()) {
            return List.of();
        }
        var seen = new java.util.LinkedHashSet<String>();
        var result = new ArrayList<SearchResult>(items.size());
        for (var item : items) {
            String key = item.url() == null ? "" : item.url().trim().toLowerCase(java.util.Locale.ROOT);
            while (key.endsWith("/")) {
                key = key.substring(0, key.length() - 1);
            }
            if (!key.isEmpty() && !seen.add(key)) {
                continue;
            }
            boolean nearDuplicate = result.stream().anyMatch(kept -> isNearDuplicateWeb(kept, item));
            if (!nearDuplicate) {
                result.add(item);
            }
        }
        return result;
    }

    private static boolean isNearDuplicateWeb(SearchResult a, SearchResult b) {
        String domainA = registrableDomain(a.url());
        if (domainA.isEmpty() || !domainA.equals(registrableDomain(b.url()))) {
            return false;
        }
        if (titleSimilarity(a.title(), b.title()) >= 0.55) {
            return true;
        }
        // 同站同数据：标题/摘要共享标志性数字（≥5 位，或至少两个 ≥3 位数字）
        var numbersA = distinctiveNumbers(a);
        var numbersB = distinctiveNumbers(b);
        long shared = numbersA.stream().filter(numbersB::contains).count();
        boolean sharedBig = numbersA.stream()
                .anyMatch(number -> number.length() >= 5 && numbersB.contains(number));
        return sharedBig || shared >= 2;
    }

    private static String registrableDomain(String url) {
        if (url == null || url.isBlank()) return "";
        try {
            String host = java.net.URI.create(url.trim()).getHost();
            if (host == null) return "";
            host = host.toLowerCase(java.util.Locale.ROOT).replaceFirst("^www\\.", "");
            String[] labels = host.split("\\.");
            return labels.length <= 2 ? host : labels[labels.length - 2] + "." + labels[labels.length - 1];
        } catch (IllegalArgumentException ex) {
            return "";
        }
    }

    /** 标题二元组 Jaccard 相似度（去标点空白后），中英混排都适用。 */
    private static double titleSimilarity(String a, String b) {
        var gramsA = bigrams(a);
        var gramsB = bigrams(b);
        if (gramsA.isEmpty() || gramsB.isEmpty()) return 0;
        long intersection = gramsA.stream().filter(gramsB::contains).count();
        long union = gramsA.size() + gramsB.size() - intersection;
        return union == 0 ? 0 : (double) intersection / union;
    }

    private static java.util.Set<String> bigrams(String text) {
        String normalized = text == null ? ""
                : text.toLowerCase(java.util.Locale.ROOT).replaceAll("[\\s\\p{Punct}]+", "");
        var grams = new java.util.LinkedHashSet<String>();
        for (int i = 0; i + 1 < normalized.length(); i++) {
            grams.add(normalized.substring(i, i + 2));
        }
        return grams;
    }

    private static java.util.Set<String> distinctiveNumbers(SearchResult item) {
        String text = (item.title() == null ? "" : item.title()) + " "
                + (item.content() == null ? "" : item.content());
        var numbers = new java.util.LinkedHashSet<String>();
        var matcher = java.util.regex.Pattern.compile("\\d[\\d,]{2,}\\d|\\d{3,}").matcher(text);
        while (matcher.find()) {
            numbers.add(matcher.group().replace(",", ""));
        }
        return numbers;
    }

    private List<SearchResult> research(StreamTask task) {
        String query = task.promptRequest().question();
        if (task.hadImages() || streamRegistry.isCancelled(task.messageId())
                || !(task.channelScope() ? WebSearch.explicit(query) : WebSearch.needsSearch(query))) return List.of();
        return dedupeWebResults(web.lookup(task.userId(), task.channelScope() ? "CHANNEL" : "CHAT",
                task.model(), query, null, 5, false).results());
    }

    private List<AiChatMessage> enriched(List<AiChatMessage> messages, List<SearchResult> items) {
        if (items.isEmpty()) return messages;
        var copy = new ArrayList<>(messages);
        copy.add(copy.size() - 1, AiChatMessage.user(WebSearch.material(items)));
        return copy;
    }

    private StreamResult generate(SseEmitter emitter, StreamTask task, StringBuilder content,
                                  StringBuilder reasoning, long deadline, List<SearchResult> items) {
        sendEvent(emitter, EVENT_META, new AiResponses.StreamMeta(task.conversationId(), task.messageId(),
                task.userMessageId(), task.model().getModel(), task.initialSources(), task.deepThinking(),
                task.notice()));
        AiProvider provider = modelConfigService.providerFor(task.model());
        AiChatRequest baseRequest = AiChatRequest.of(task.model().getModel(), enriched(task.prompt().messages(), items),
                true, task.deepThinking(), task.model().getMaxTokens() == null ? 0 : task.model().getMaxTokens(),
                Boolean.TRUE.equals(task.model().getReasoningEnabled()), task.model().getThinkingMode());
        List<AiToolDefinition> tools = task.toolMode()
                ? toolRegistry.definitions(task.channelScope())
                : List.of();
        // 降级时用关键词检索结果替换初始来源（meta 已下发，sources 事件会覆盖）
        // 工具模式的 meta 占位引用没有发给模型，不能当作实际命中落库。
        List<AiResponses.SourceResponse> effectiveSources = task.prompt().sources();
        AiToolLoopService.ToolLoopResult loopResult;
        try {
            loopResult = toolLoopService.run(baseRequest, tools, task.channelId(),
                    deadline, () -> streamRegistry.isCancelled(task.messageId()),
                    request -> streamRound(provider, request, emitter, task, content, reasoning));
        } catch (AiProviderException ex) {
            // 模型不支持 tools 时上游常直接报 400：降级为关键词检索再答一次，功能不能坏
            if (!task.toolMode() || !content.isEmpty() || !reasoning.isEmpty()
                    || !AiProviderException.UPSTREAM_ERROR.equals(ex.getCode())
                    || streamRegistry.isCancelled(task.messageId())) {
                throw ex;
            }
            log.warn("模型工具调用失败，降级为关键词检索 modelConfigId={} code={} message={}",
                    task.model().getId(), ex.getCode(), ex.getMessage());
            AiContextService.AiPrompt fallback = contextService.buildPrompt(task.promptRequest());
            loopResult = toolLoopService.run(baseRequest.withMessages(enriched(fallback.messages(), items)), List.of(),
                    task.channelId(), deadline, () -> streamRegistry.isCancelled(task.messageId()),
                    request -> streamRound(provider, request, emitter, task, content, reasoning));
            effectiveSources = fallback.sources();
        }
        var sources = new ArrayList<>(loopResult.hits().isEmpty() ? effectiveSources
                : contextService.toSources(loopResult.hits()));
        // 网页来源用 [Wn] 独立编号，与提示词素材中的编号一一对应，不与帖子 [n] 混排
        var webItems = dedupeWebResults(items);
        for (int i = 0; i < webItems.size(); i++) {
            var item = webItems.get(i);
            sources.add(new AiResponses.SourceResponse("web-W" + (i + 1),
                    item.title(), null, item.engine(), item.content(), item.url(), "W" + (i + 1)));
        }
        return new StreamResult(sources, loopResult.toolRounds());
    }

    private void runStream(SseEmitter emitter, StreamTask task) {
        StringBuilder content = new StringBuilder();
        StringBuilder reasoning = new StringBuilder();
        AtomicBoolean finished = new AtomicBoolean(false);
        try {
            long deadline = System.currentTimeMillis() + Math.max(10, properties.streamTimeoutSeconds()) * 1000L;
            var items = research(task);
            StreamResult result;
            try {
                result = generate(emitter, task, content, reasoning, deadline, items);
            } catch (AiProviderException ex) {
                // 只有首个增量之前允许跨模型重试一次。共用同一消息、截止时间和停止标记。
                if (!content.isEmpty() || !reasoning.isEmpty() || streamRegistry.isCancelled(task.messageId())
                        || task.promptRequest().imageUrls().isEmpty() || System.currentTimeMillis() >= deadline
                        || AiProviderException.UNAUTHORIZED.equals(ex.getCode())) throw ex;
                AiModelConfig backup = modelConfigService.visionFallback(task.model());
                if (backup == null) throw ex;
                var prompt = contextService.buildPrompt(task.promptRequest());
                task = new StreamTask(task.conversationId(), task.userId(), backup, prompt,
                        conversationService.toSourcesJson(prompt.sources()), task.messageId(), task.userMessageId(),
                        task.deepThinking() && Boolean.TRUE.equals(backup.getReasoningEnabled()),
                        task.promptRequest(), false, task.channelScope(), task.channelId(), prompt.sources(),
                        "原视觉模型未返回内容，已切换到 " + backup.getName(), task.hadImages());
                result = generate(emitter, task, content, reasoning, deadline, items);
            }
            boolean aborted = streamRegistry.isCancelled(task.messageId());
            AiMessage.Status status = aborted ? AiMessage.Status.ABORTED : AiMessage.Status.COMPLETED;
            List<AiResponses.SourceResponse> sources = result.sources();
            // 无条件下发：前端以本事件为「引用可展示」的唯一信号（0 命中也要发空数组），
            // 非工具模式同样发（sources 即关键词检索结果），避免前端一直等不到事件。
            sendEventQuietly(emitter, EVENT_SOURCES,
                    new AiResponses.StreamSources(sources, result.rounds()));
            int tokenIn = estimateTokens(enriched(task.prompt().messages(), items));
            int tokenOut = estimateTokens(content.toString());
            conversationService.finishAssistantMessage(task.messageId(), content.toString(), reasoning.toString(),
                    conversationService.toSourcesJson(sources), task.model().getModel(), task.model().getId(),
                    tokenIn, tokenOut, status);
            finished.set(true);
            sendEventQuietly(emitter, EVENT_DONE, new AiResponses.StreamDone(task.messageId(), aborted, status.name(),
                    tokenIn, tokenOut, sources));
            completeQuietly(emitter);
        } catch (ClientDisconnectedException ex) {
            // 客户端断开：已生成的部分保留为 ABORTED
            log.debug("AI 流式连接已断开 conversationId={}", task.conversationId());
            persistFailure(task, content.toString(), reasoning.toString(), AiMessage.Status.ABORTED);
            finished.set(true);
            completeQuietly(emitter);
        } catch (AiProviderException ex) {
            log.warn("AI 流式生成失败 conversationId={} code={} message={}",
                    task.conversationId(), ex.getCode(), ex.getMessage());
            persistFailure(task, content.toString(), reasoning.toString(), AiMessage.Status.FAILED);
            finished.set(true);
            sendEventQuietly(emitter, EVENT_ERROR, new AiResponses.StreamError(ex.getCode(), ex.getMessage()));
            sendEventQuietly(emitter, EVENT_DONE,
                    new AiResponses.StreamDone(task.messageId(), false, AiMessage.Status.FAILED.name(), null, null));
            completeQuietly(emitter);
        } catch (RuntimeException ex) {
            log.error("AI 流式生成异常 conversationId={}", task.conversationId(), ex);
            persistFailure(task, content.toString(), reasoning.toString(), AiMessage.Status.FAILED);
            finished.set(true);
            sendEventQuietly(emitter, EVENT_ERROR,
                    new AiResponses.StreamError(AiProviderException.INTERNAL_ERROR, "AI 生成失败，请稍后重试"));
            sendEventQuietly(emitter, EVENT_DONE,
                    new AiResponses.StreamDone(task.messageId(), false, AiMessage.Status.FAILED.name(), null, null));
            completeQuietly(emitter);
        } finally {
            if (!finished.get()) {
                // 兜底（如线程被中断/超时）：把占位消息收敛到 ABORTED，避免长期停留在 STREAMING
                persistFailure(task, content.toString(), reasoning.toString(), AiMessage.Status.ABORTED);
            }
            streamRegistry.remove(task.messageId());
            activeStreams.remove(task.userId());
        }
    }

    /**
     * 执行一轮流式模型调用：delta 实时推给前端，同时收集本轮工具调用与用量。
     *
     * <p>工具轮次通常没有正文增量，因此「边收边推」不会把中间态暴露成最终答案；
     * 若模型在工具轮里也输出了文本，会作为回答的一部分保留（与上游行为一致）。
     */
    private AiToolLoopService.ToolTurn streamRound(AiProvider provider, AiChatRequest request, SseEmitter emitter,
                                                   StreamTask task, StringBuilder content, StringBuilder reasoning) {
        StringBuilder roundContent = new StringBuilder();
        StringBuilder roundReasoning = new StringBuilder();
        AtomicReference<List<AiToolCall>> toolCalls = new AtomicReference<>(List.of());
        AtomicReference<AiUsage> usage = new AtomicReference<>(AiUsage.empty());
        provider.streamChat(request, new AiStreamListener() {
            @Override
            public void onDelta(String delta) {
                content.append(delta);
                roundContent.append(delta);
                sendEventQuietly(emitter, EVENT_DELTA, new AiResponses.StreamDelta(delta));
            }

            @Override
            public void onReasoning(String delta) {
                reasoning.append(delta);
                roundReasoning.append(delta);
                sendEventQuietly(emitter, EVENT_REASONING, new AiResponses.StreamDelta(delta));
            }

            @Override
            public void onToolCalls(List<AiToolCall> calls, String finishReason) {
                toolCalls.set(calls);
            }

            @Override
            public void onCompleted(AiUsage roundUsage) {
                if (roundUsage != null) {
                    usage.set(roundUsage);
                }
            }

            @Override
            public boolean isCancelled() {
                return streamRegistry.isCancelled(task.messageId());
            }
        });
        return new AiToolLoopService.ToolTurn(roundContent.toString(), roundReasoning.toString(), usage.get(),
                toolCalls.get());
    }

    private void completeQuietly(SseEmitter emitter) {
        try {
            emitter.complete();
        } catch (RuntimeException ex) {
            // 第 21 轮：这里原先连堆栈都不打（debug 且丢掉 ex），出问题无从排查。
            // 语义上是「收尾阶段连接已不可写」，WARN + 堆栈足够，用 ERROR 会被客户端断连刷屏。
            log.warn("SSE 连接收尾失败（客户端可能已断开）", ex);
        }
    }

    private void persistFailure(StreamTask task, String content, String reasoning, AiMessage.Status status) {
        try {
            conversationService.finishAssistantMessage(task.messageId(), content, reasoning, task.sourcesJson(),
                    task.model().getModel(), task.model().getId(), estimateTokens(task.prompt().messages()),
                    estimateTokens(content), status);
        } catch (RuntimeException ex) {
            log.error("AI 失败状态落库失败 messageId={}", task.messageId(), ex);
        }
    }

    private void failPlaceholder(StreamTask task, AiMessage.Status status, String content) {
        persistFailure(task, content, "", status);
    }

    // ---------------------------------------------------------------------
    // 辅助
    // ---------------------------------------------------------------------

    private void validateChannelScope(AiConversation conversation, String userId) {
        String scope = conversation.getScope();
        boolean channelScope = AiConversation.Scope.CHANNEL.name().equals(scope)
                || AiConversation.Scope.CHANNEL_ASSISTANT.name().equals(scope);
        if (!channelScope) {
            return;
        }
        if (conversation.getChannelId() == null) {
            throw new AppException(ErrorCode.BUSINESS_RULE_VIOLATION, "频道会话缺少频道信息");
        }
        if (AiConversation.Scope.CHANNEL_ASSISTANT.name().equals(scope)) {
            // 助手私聊要求成员身份（频道可见不等于能占用助手会话）
            conversationService.requireChannelMember(conversation.getChannelId(), userId);
            return;
        }
        // 频道内问答仅对可见频道开放；仅成员可见频道由 AccessService 强制成员校验
        accessService.requireVisibleChannel(conversation.getChannelId(), userId);
    }

    private void enforceQuota(String userId) {
        long used = conversationService.countTodayUserQuestions(userId);
        int quota = Math.max(1, properties.dailyQuota());
        if (used >= quota) {
            throw new AppException(ErrorCode.RATE_LIMITED, "今日 AI 提问已达上限（" + quota + " 次），请明天再试");
        }
    }

    // 提前占位，第二个并发请求不能扣配额、截断历史或写入半条对话。
    private SseEmitter withStreamSlot(String userId, Supplier<SseEmitter> start) {
        if (!activeStreams.add(userId)) {
            throw new AppException(ErrorCode.RATE_LIMITED, "已有正在生成的回答，请等待完成或停止后再试");
        }
        try {
            return start.get();
        } catch (RuntimeException ex) {
            activeStreams.remove(userId);
            throw ex;
        }
    }

    private List<AiMessage> historyBefore(String conversationId, String messageId) {
        List<AiMessage> history = conversationService.recentHistory(conversationId, properties.historyMaxMessages());
        if (!history.isEmpty() && messageId.equals(history.get(history.size() - 1).getId())) {
            return history.subList(0, history.size() - 1);
        }
        return history;
    }

    /**
     * 剥离消息里的图片 part，返回清理后的消息与「被忽略的图片总数」。
     */
    private PromptCleanup stripImages(List<AiChatMessage> messages, int alreadyIgnored) {
        int ignored = alreadyIgnored;
        List<AiChatMessage> cleaned = new ArrayList<>(messages.size());
        for (AiChatMessage message : messages) {
            if (message.hasImages()) {
                ignored += message.imageUrls().size();
                cleaned.add(new AiChatMessage(message.role(), message.content(), List.of(),
                        message.toolCallId(), message.toolCalls()));
            } else {
                cleaned.add(message);
            }
        }
        return new PromptCleanup(cleaned, ignored);
    }

    private record PromptCleanup(List<AiChatMessage> messages, int ignored) {
    }

    private boolean channelScoped(AiConversation conversation) {
        String scope = conversation.getScope();
        boolean channelScope = AiConversation.Scope.CHANNEL.name().equals(scope)
                || AiConversation.Scope.CHANNEL_ASSISTANT.name().equals(scope);
        return channelScope && conversation.getChannelId() != null;
    }

    private String channelName(AiConversation conversation) {
        if (!channelScoped(conversation)) {
            return null;
        }
        Channel channel = channelMapper.selectById(conversation.getChannelId());
        return channel == null ? null : channel.getName();
    }

    private String assistantPersona(AiConversation conversation) {
        if (!channelScoped(conversation)) {
            return null;
        }
        ChannelAiSetting setting = channelAiSettingMapper.selectOne(
                com.baomidou.mybatisplus.core.toolkit.Wrappers.<ChannelAiSetting>lambdaQuery()
                        .eq(ChannelAiSetting::getChannelId, conversation.getChannelId())
                        .last("LIMIT 1"));
        return setting == null ? null : setting.getPersona();
    }

    private int estimateTokens(List<AiChatMessage> messages) {
        int chars = 0;
        for (AiChatMessage message : messages) {
            chars += message.content() == null ? 0 : message.content().length();
            chars += message.imageUrls().size() * 256;
        }
        return Math.max(1, chars / ESTIMATED_CHARS_PER_TOKEN);
    }

    private int estimateTokens(String content) {
        if (content == null || content.isEmpty()) {
            return 0;
        }
        return Math.max(1, content.length() / ESTIMATED_CHARS_PER_TOKEN);
    }

    private void sendEvent(SseEmitter emitter, String name, Object data) {
        try {
            emitter.send(SseEmitter.event().name(name).data(data, MediaType.APPLICATION_JSON));
        } catch (IOException | IllegalStateException ex) {
            // 客户端断开：抛给上游停止生成（由 runStream 的 finally 标记 ABORTED）
            throw new ClientDisconnectedException(ex);
        }
    }

    private void sendEventQuietly(SseEmitter emitter, String name, Object data) {
        try {
            emitter.send(SseEmitter.event().name(name).data(data, MediaType.APPLICATION_JSON));
        } catch (IOException | IllegalStateException ex) {
            // 已经断开时忽略推送失败；取消标记由 onError/onTimeout 回调设置
            log.debug("SSE 推送失败（客户端可能已断开） event={}", name);
        }
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    /** 单次流式任务上下文。 */
    private record StreamTask(String conversationId,
                              String userId,
                              AiModelConfig model,
                              AiContextService.AiPrompt prompt,
                              String sourcesJson,
                              String messageId,
                              String userMessageId,
                              boolean deepThinking,
                              AiContextService.AiPromptRequest promptRequest,
                              boolean toolMode,
                              boolean channelScope,
                              String channelId,
                              List<AiResponses.SourceResponse> initialSources, String notice, boolean hadImages) {
    }

    /** 客户端断开连接：内部异常，仅用于中止读取循环。 */
    private static class ClientDisconnectedException extends RuntimeException {
        ClientDisconnectedException(Throwable cause) {
            super("客户端已断开", cause);
        }
    }
}
