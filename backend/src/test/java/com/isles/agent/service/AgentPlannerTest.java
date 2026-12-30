package com.isles.agent.service;

import com.isles.agent.entity.AgentProfile;
import com.isles.ai.entity.AiModelConfig;
import com.isles.ai.provider.AiChatResult;
import com.isles.ai.provider.AiProvider;
import com.isles.ai.provider.AiUsage;
import com.isles.ai.service.AiModelConfigService;
import com.isles.common.error.AppException;
import com.isles.common.json.JsonSupport;
import com.isles.platform.setting.PlatformSettingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.verify;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 计划器单元测试（两阶段 tick）：研究动作解析、只读白名单过滤、产出动作解析。
 */
class AgentPlannerTest {

    private AiProvider provider;
    private AgentPlanner planner;
    private AiModelConfig model;
    private PlatformSettingService settingService;

    @BeforeEach
    void setUp() {
        AiModelConfigService modelConfigService = mock(AiModelConfigService.class);
        settingService = mock(PlatformSettingService.class);
        provider = mock(AiProvider.class);
        model = new AiModelConfig();
        model.setId("cfg-1");
        model.setModel("mock-chat");
        model.setMaxTokens(2048);
        when(modelConfigService.providerFor(any())).thenReturn(provider);
        planner = new AgentPlanner(modelConfigService, new JsonSupport(), settingService);
    }

    @Test
    void should_parse_multiple_research_actions() {
        reply("""
                {"actions":[
                  {"action":"web_search","args":{"query":"minecraft 建筑"}},
                  {"action":"list_channel_posts","args":{"channelId":"ch-1"}}
                ]}
                """);

        List<AgentPlanner.AgentPlan> plans = planner.research(model, profile(), List.of(), List.of());

        assertThat(plans).hasSize(2);
        assertThat(plans.get(0).action()).isEqualTo("web_search");
        assertThat(plans.get(0).args()).containsEntry("query", "minecraft 建筑");
        assertThat(plans.get(1).action()).isEqualTo("list_channel_posts");
    }

    @Test
    void should_filter_non_readonly_actions_in_research() {
        reply("""
                {"actions":[
                  {"action":"create_post","args":{"content":"直接发帖"}},
                  {"action":"web_search","args":{"query":"红石"}}
                ]}
                """);

        List<AgentPlanner.AgentPlan> plans = planner.research(model, profile(), List.of(), List.of());

        // 研究阶段只允许只读动作，写动作被丢弃
        assertThat(plans).hasSize(1);
        assertThat(plans.get(0).action()).isEqualTo("web_search");
    }

    @Test
    void should_cap_research_actions_at_two() {
        reply("""
                {"actions":[
                  {"action":"web_search","args":{"query":"a"}},
                  {"action":"web_search","args":{"query":"b"}},
                  {"action":"web_search","args":{"query":"c"}}
                ]}
                """);

        assertThat(planner.research(model, profile(), List.of(), List.of())).hasSize(2);
    }

    @Test
    void should_return_empty_when_model_declines_research() {
        reply("{\"actions\":[]}");

        assertThat(planner.research(model, profile(), List.of(), List.of())).isEmpty();
    }

    @Test
    void should_tolerate_code_fence_and_prose() {
        reply("""
                好的，我先查资料：
                ```json
                {"action":"web_search","args":{"query":"露营"}}
                ```
                上面就是计划。
                """);

        List<AgentPlanner.AgentPlan> plans = planner.research(model, profile(), List.of(), List.of());

        assertThat(plans).hasSize(1);
        assertThat(plans.get(0).args()).containsEntry("query", "露营");
    }

    @Test
    void should_parse_compose_action() {
        reply("{\"action\":\"comment\",\"args\":{\"postId\":\"post-1\",\"content\":\"同意\"}}");

        AgentPlanner.AgentPlan plan = planner.compose(model, profile(), List.of(), List.of(),
                "- [google cse] 红石教程 https://a.example.com", null, List.of("post-1"));

        assertThat(plan.action()).isEqualTo("comment");
        assertThat(plan.args()).containsEntry("postId", "post-1");
        assertThat(plan.tokensIn()).isPositive();
    }

    @Test
    void should_reject_non_json_compose_output() {
        reply("我觉得今天适合发个帖子。");

        assertThatThrownBy(() -> planner.compose(model, profile(), List.of(), List.of(),
                "素材", null, List.of()))
                .isInstanceOf(AppException.class);
    }

    private void reply(String content) {
        when(provider.chat(any())).thenReturn(new AiChatResult(content, null, new AiUsage(120, 40), "mock-chat"));
    }

    /** 输出预算：默认跟随模型配置，思考型模型放大 3 倍，配置中心可强制覆盖。 */
    @Test
    void should_use_model_max_tokens_as_output_budget() {
        reply("{\"action\":\"none\"}");
        planner.compose(model, profile(), List.of(), List.of(), "", null, List.of());
        assertThat(capturedMaxTokens()).isEqualTo(2048);

        model.setReasoningEnabled(true);
        planner.compose(model, profile(), List.of(), List.of(), "", null, List.of());
        assertThat(capturedMaxTokens()).isEqualTo(2048 * 3);
    }

    @Test
    void should_let_setting_override_output_budget() {
        when(settingService.getInt("agent.plannerMaxTokens")).thenReturn(4000);
        reply("{\"action\":\"none\"}");
        planner.compose(model, profile(), List.of(), List.of(), "", null, List.of());
        assertThat(capturedMaxTokens()).isEqualTo(4000);
    }

    private int capturedMaxTokens() {
        ArgumentCaptor<com.isles.ai.provider.AiChatRequest> captor =
                ArgumentCaptor.forClass(com.isles.ai.provider.AiChatRequest.class);
        verify(provider, atLeastOnce()).chat(captor.capture());
        return captor.getValue().maxTokens();
    }

    @Test
    void follow_up_parses_outcome_draft_and_sources() {
        reply("""
                {"outcome":"PROGRESS","title":"进展｜新版本开测","content":"官方宣布开启公测，新增联机模式。",
                 "summary":"开启公测","sources":["https://official.example.com/news/1",{"url":"https://official.example.com/news/2"}]}
                """);

        AgentPlanner.FollowUpDecision decision = planner.followUp(model, profile(), "《测试事件》", "- 旧来源",
                "素材 1：官方公告 https://official.example.com/news/1");

        assertThat(decision.outcome()).isEqualTo("PROGRESS");
        assertThat(decision.title()).isEqualTo("进展｜新版本开测");
        assertThat(decision.content()).contains("公测");
        assertThat(decision.summary()).isEqualTo("开启公测");
        assertThat(decision.sourceUrls()).containsExactly("https://official.example.com/news/1",
                "https://official.example.com/news/2");
        assertThat(decision.tokensIn()).isPositive();

        ArgumentCaptor<com.isles.ai.provider.AiChatRequest> captor =
                ArgumentCaptor.forClass(com.isles.ai.provider.AiChatRequest.class);
        verify(provider, atLeastOnce()).chat(captor.capture());
        String system = captor.getValue().messages().get(0).content();
        assertThat(system).contains("至少两个不同域名").contains("UNVERIFIED");
    }

    @Test
    void compose_prompt_mentions_follow_up_decision_and_horizon() {
        reply("{\"action\":\"none\"}");

        planner.compose(model, profile(), List.of(), List.of(), "", null, List.of());

        ArgumentCaptor<com.isles.ai.provider.AiChatRequest> captor =
                ArgumentCaptor.forClass(com.isles.ai.provider.AiChatRequest.class);
        verify(provider, atLeastOnce()).chat(captor.capture());
        String system = captor.getValue().messages().get(0).content();
        assertThat(system).contains("followUp").contains("NORMAL").contains("LONG").contains("14 天");
    }

    private AgentProfile profile() {
        AgentProfile profile = new AgentProfile();
        profile.setUserId("agent-1");
        profile.setDisplayName("岛民小蓝");
        profile.setTone("casual");
        profile.setInterests("[\"minecraft\",\"建筑\"]");
        return profile;
    }
}
