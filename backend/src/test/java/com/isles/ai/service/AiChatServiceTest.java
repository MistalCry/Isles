package com.isles.ai.service;

import com.isles.agent.search.SearchResult;
import com.isles.agent.search.WebSearch;
import com.isles.ai.config.AiProperties;
import com.isles.ai.dto.AiContextPost;
import com.isles.ai.dto.AiRequests;
import com.isles.ai.entity.AiConversation;
import com.isles.ai.entity.AiMessage;
import com.isles.ai.entity.AiModelConfig;
import com.isles.ai.mapper.AiContextMapper;
import com.isles.ai.provider.AiProvider;
import com.isles.ai.provider.AiStreamListener;
import com.isles.ai.tool.AiToolRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class AiChatServiceTest {
    @Test
    void image_question_skips_web_even_when_unreadable_and_unused_meta_sources_are_not_saved() {
        var web = mock(WebSearch.class);
        var conversations = mock(AiConversationService.class);
        var models = mock(AiModelConfigService.class);
        var mapper = mock(AiContextMapper.class);
        var tools = mock(AiToolRegistry.class);
        var executor = mock(ThreadPoolTaskExecutor.class);
        var config = AiProperties.defaults();
        var service = new AiChatService(web, conversations, models, new AiContextService(mapper, config),
                new AiToolLoopService(tools), tools, mock(AiImageResolver.class),
                new AiStreamRegistry(), null, null, null, config, executor);
        var conversation = new AiConversation();
        conversation.setId("c");
        conversation.setScope("GLOBAL");
        var model = new AiModelConfig();
        model.setId("m");
        model.setModel("text");
        model.setToolCallEnabled(true);
        var placeholder = new AiMessage();
        placeholder.setId("a");
        var post = new AiContextPost();
        post.setId("p");
        var provider = mock(AiProvider.class);
        when(conversations.requireOwnedConversation("c", "u")).thenReturn(conversation);
        when(models.resolveForChat(null, null)).thenReturn(model);
        when(models.routeImages(model, false)).thenReturn(model);
        when(models.providerFor(model)).thenReturn(provider);
        when(mapper.searchContextPosts(any(), isNull(), anyInt())).thenReturn(List.of(post));
        when(conversations.toSourcesJson(anyList())).thenAnswer(call ->
                call.getArgument(0, List.class).isEmpty() ? null : "placeholder");
        when(conversations.createAssistantPlaceholder(eq("c"), eq("u"), nullable(String.class), eq("text"), eq("m")))
                .thenReturn(placeholder);
        doAnswer(call -> {
            call.getArgument(1, AiStreamListener.class).onDelta("reply");
            return null;
        }).when(provider).streamChat(any(), any());
        doAnswer(call -> {
            call.getArgument(0, Runnable.class).run();
            return null;
        }).when(executor).execute(any(Runnable.class));

        service.streamSend("c", new AiRequests.SendMessageRequest("联网查最新新闻",
                List.of("/uploads/missing.png"), null, false, false), "u");
        verifyNoInteractions(web);
        verify(conversations).createAssistantPlaceholder("c", "u", null, "text", "m");
        verify(conversations).finishAssistantMessage(eq("a"), eq("reply"), eq(""), isNull(),
                eq("text"), eq("m"), anyInt(), anyInt(), eq(AiMessage.Status.COMPLETED));
    }

    @Test
    void dedupe_web_results_by_normalized_url_keeps_first() {
        var items = List.of(
                new SearchResult("甲", "https://Example.com/a/", "x", "e", null),
                new SearchResult("甲重复", "https://example.com/a", "y", "e", null),
                new SearchResult("乙", "https://example.com/b", "z", "e", null));
        assertThat(AiChatService.dedupeWebResults(items))
                .extracting(SearchResult::title).containsExactly("甲", "乙");
    }

    @Test
    void dedupe_web_results_drops_same_site_near_duplicates() {
        var items = List.of(
                new SearchResult("Steam 同时在线冲到 89,979 人创历史新高",
                        "https://steamdb.info/charts/", "同时在线 89,979 人", "e", null),
                // 同站同数据、标题写法不同：近重复，只留第一条，[Wn] 编号稳定
                new SearchResult("Steam 在线人数新纪录：89979 人同时在线",
                        "https://www.steamdb.info/app/753/charts/", "峰值 89979", "e", null),
                // 同站不同主题：保留
                new SearchResult("Steam 冬季特卖开启",
                        "https://steamdb.info/sales/", "折扣活动", "e", null),
                // 不同站同数据：保留（独立来源印证）
                new SearchResult("Steam 同时在线 89,979 人",
                        "https://example.org/news/steam", "同时在线 89,979 人", "e", null));
        assertThat(AiChatService.dedupeWebResults(items))
                .extracting(SearchResult::title)
                .containsExactly("Steam 同时在线冲到 89,979 人创历史新高", "Steam 冬季特卖开启",
                        "Steam 同时在线 89,979 人");
    }
}
