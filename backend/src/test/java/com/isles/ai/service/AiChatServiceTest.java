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
}
