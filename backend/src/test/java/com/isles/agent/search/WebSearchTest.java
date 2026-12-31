package com.isles.agent.search;

import com.isles.ai.entity.AiModelConfig;
import com.isles.ai.service.AiModelConfigService;
import com.isles.platform.setting.PlatformSettingService;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class WebSearchTest {
    final PlatformSettingService settings = mock(PlatformSettingService.class);
    final AiModelConfigService models = mock(AiModelConfigService.class);
    final BailianSearch cloud = mock(BailianSearch.class);
    final SearxngSearchProvider backup = mock(SearxngSearchProvider.class);
    final SearchLedger ledger = mock(SearchLedger.class);
    final WebSearch service = new WebSearch(settings, models, cloud, backup, ledger);
    final AiModelConfig flash = new AiModelConfig();
    final List<SearchResult> data = List.of(new SearchResult("x", "https://example.org", "text", "test", null));

    WebSearchTest() {
        flash.setId("a");
        flash.setModel("flash");
        flash.setEnabled(true);
        flash.setNativeSearch(true);
        flash.setIsSearchDefault(true);
        when(backup.providerType()).thenReturn("AUTO");
        when(settings.getInt("agent.search.resultLimit")).thenReturn(5);
        when(settings.getInt("agent.search.timeoutSeconds")).thenReturn(10);
        when(models.listEnabled()).thenReturn(List.of(flash));
        when(ledger.reserve(any(), any(), any(), any(), any())).thenReturn(new SearchLedger.Ticket("id", 3));
    }

    @Test void nativeCacheAndPrivateScope() throws Exception {
        when(cloud.search(eq(flash), anyString(), isNull(), eq(5), eq(10)))
                .thenReturn(new BailianSearch.Response(data, 1, 61, 13));
        var first = service.lookup("a", "AGENT", flash, "hello world", null, 8, true);
        assertThat(first.route()).isEqualTo("NATIVE");
        assertThat(first.inputTokens()).isEqualTo(61);
        assertThat(first.feeMilli()).isEqualTo(3);
        assertThat(service.lookup("b", "AGENT", flash, "hello  world", null, 5, true).route()).isEqualTo("CACHE");
        assertThat(service.lookup("b", "CHAT", new AiModelConfig(), "hello world", null, 5, false).route()).isEqualTo("DEFAULT");
        verify(cloud, times(2)).search(flash, "hello world", null, 5, 10);
        verify(ledger).reserve("b", "CHAT", "flash", "turbo", "DEFAULT");
    }

    @Test void changingSearchBackendOrEnginesDoesNotReuseOldResults() {
        when(backup.providerType()).thenReturn("SEARXNG");
        when(backup.available()).thenReturn(true);
        when(backup.search("topic", null, 5)).thenReturn(data);
        when(settings.getString("agent.search.baseUrl")).thenReturn("first", "second", "second");
        when(settings.getString("agent.search.engines")).thenReturn("a", "a", "b");
        for (int i = 0; i < 3; i++) {
            assertThat(service.lookup("u", "AGENT", flash, "topic", null, 5, true).route())
                    .isEqualTo("SEARXNG");
        }
        verify(backup, times(3)).search("topic", null, 5);
    }

    @Test void limitFallsBackWithoutCloud() {
        when(ledger.reserve(any(), any(), any(), any(), any())).thenReturn(null);
        when(backup.search("topic", null, 5)).thenReturn(data);
        var result = service.lookup("u", "CHAT", flash, "topic", null, 5, false);
        assertThat(result.reason()).isEqualTo("BUDGET");
        assertThat(result.route()).isEqualTo("SEARXNG");
        verifyNoInteractions(cloud);
    }

    @Test void cooldownAfterThreeEmptyResults() throws Exception {
        when(cloud.search(eq(flash), any(), isNull(), eq(5), eq(10)))
                .thenReturn(new BailianSearch.Response(List.of(), 1, 40, 10));
        for (int i = 0; i < 3; i++) {
            var result = service.lookup("u", "CHAT", flash, "topic", null, 5, false);
            assertThat(result.route()).isEqualTo("SITE");
            assertThat(result.inputTokens()).isEqualTo(40);
        }
        assertThat(service.lookup("u", "CHAT", flash, "topic", null, 5, false).reason()).isEqualTo("COOLDOWN");
        verify(cloud, times(3)).search(flash, "topic", null, 5, 10);
    }

    @Test void onlySearchPublicTopicsOnDemand() {
        assertThat(WebSearch.needsSearch("今天心情怎么样")).isFalse();
        assertThat(WebSearch.needsSearch("请不要联网查最新新闻")).isFalse();
        assertThat(WebSearch.needsSearch("请勿联网，最新版本是什么")).isFalse();
        assertThat(WebSearch.needsSearch("不需要搜索最新新闻")).isFalse();
        assertThat(WebSearch.needsSearch("不要 使用 联网工具查新闻")).isFalse();
        assertThat(WebSearch.needsSearch("Latest news, do not use web search")).isFalse();
        assertThat(WebSearch.needsSearch("联网搜索 密钥")).isFalse();
        assertThat(WebSearch.needsSearch("最新版本的更新内容")).isTrue();
        assertThat(WebSearch.explicit("最新版本的更新内容")).isFalse();
        assertThat(WebSearch.explicit("请联网搜一下开源社区")).isTrue();
        assertThat(WebSearch.ttl("近期新闻", null)).isEqualTo(Duration.ofMinutes(30));
        assertThat(WebSearch.ttl("技术文档", null)).isEqualTo(Duration.ofHours(24));
        assertThat(WebSearch.ttl("普通主题", null)).isEqualTo(Duration.ofHours(6));
    }

    @Test void parseSourceReferencesAndUsage() {
        var response = BailianSearch.parse(JsonMapper.builder().build().readTree("""
                {"output":{"choices":[{"message":{"content":[{"text":"summary [ref_1][2]"}]}}],
                "search_info":{"search_results":[{"url":"javascript:void(0)"},{"index":1,"url":"https://example.com"},
                {"url":"https://example.com"},{"index":2,"url":"https://example.org"}]}},"usage":{"plugins":{"search":{"count":2}},"input_tokens":123}}
                """), 5);
        assertThat(response.results()).hasSize(2);
        assertThat(response.results().get(1).content()).isEqualTo("summary");
        assertThat(response.results().get(0).content()).isEqualTo("summary");
        assertThat(response.input()).isEqualTo(123);
        assertThat(response.count()).isEqualTo(2);
    }

    @Test void materialNumbersWebSourcesWithWPrefix() {
        String material = WebSearch.material(List.of(
                new SearchResult("甲", "https://a.example/1", "正文甲", "test", null),
                new SearchResult("乙", "https://b.example/2", "正文乙", "test", null)));
        assertThat(material).contains("[W1] 甲").contains("[W2] 乙").contains("[Wn]");
    }
}
