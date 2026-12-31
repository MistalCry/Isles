package com.isles.agent.follow;

import com.isles.agent.entity.AgentProfile;
import com.isles.agent.entity.AgentRun;
import com.isles.agent.follow.dto.AgentFollowDtos;
import com.isles.agent.follow.entity.AgentFollowCheck;
import com.isles.agent.follow.entity.AgentFollowEvent;
import com.isles.agent.follow.entity.AgentFollowEventPost;
import com.isles.agent.follow.entity.AgentFollowSource;
import com.isles.agent.follow.mapper.AgentFollowCheckMapper;
import com.isles.agent.follow.mapper.AgentFollowEventMapper;
import com.isles.agent.follow.mapper.AgentFollowEventPostMapper;
import com.isles.agent.follow.mapper.AgentFollowPostUpdateMapper;
import com.isles.agent.follow.mapper.AgentFollowSourceMapper;
import com.isles.agent.mapper.AgentRunMapper;
import com.isles.agent.service.AgentGuard;
import com.isles.agent.service.AgentModelService;
import com.isles.agent.service.AgentPlanner;
import com.isles.agent.tool.AgentToolbox;
import com.isles.ai.entity.AiModelConfig;
import com.isles.channel.entity.Channel;
import com.isles.channel.mapper.ChannelMemberMapper;
import com.isles.channel.mapper.ChannelMapper;
import com.isles.channel.service.ChannelAccessService;
import com.isles.common.json.JsonSupport;
import com.isles.post.dto.CreatePostRequest;
import com.isles.post.dto.PostResponse;
import com.isles.post.dto.PostReferenceResponse;
import com.isles.post.entity.Post;
import com.isles.post.entity.PostFollowUpReference;
import com.isles.post.entity.PostReference;
import com.isles.post.mapper.PostFollowUpReferenceMapper;
import com.isles.post.mapper.PostMapper;
import com.isles.post.mapper.PostReferenceMapper;
import com.isles.post.service.PostReferenceService;
import com.isles.post.service.PostService;
import com.isles.platform.setting.PlatformSettingService;
import com.isles.support.LocalMyBatisDb;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * AI 事件跟进端到端服务测试：真实 MyBatis Mapper + H2 本地隔离库（MySQL 模式）+
 * 模拟模型/检索/发帖服务。覆盖时钟边界、权限、已删帖、并发抢占、异常重试、无进展、多次跟进、到期清理。
 */
class AgentFollowUpServiceH2Test {

    // 首帖在活跃窗口 [[20,21]] 内发布，下一次检查是下一个本地日 20:00
    private static final LocalDateTime ROOT_CREATED = LocalDateTime.of(2026, 1, 1, 20, 0);
    private static final LocalDateTime DAY1_CHECK = LocalDateTime.of(2026, 1, 2, 20, 0);
    private static final LocalDateTime DAY2_CHECK = LocalDateTime.of(2026, 1, 3, 20, 0);
    private static final String SOURCE_0 = "https://official.example.com/news/0";
    private static final String SOURCE_1 = "https://official.example.com/news/update-1";
    private static final String SOURCE_2 = "https://official.example.com/news/result-2";

    private LocalMyBatisDb db;
    private AgentFollowEventMapper eventMapper;
    private AgentFollowSourceMapper sourceMapper;
    private AgentFollowCheckMapper checkMapper;
    private AgentFollowEventPostMapper eventPostMapper;
    private AgentFollowPostUpdateMapper postUpdateMapper;
    private PostMapper postMapper;
    private PostReferenceMapper referenceMapper;
    private PostFollowUpReferenceMapper followUpReferenceMapper;
    private AgentRunMapper runMapper;

    private PostService postService;
    private ChannelMapper channelMapper;
    private ChannelAccessService accessService;
    private AgentPlanner planner;
    private AgentToolbox toolbox;
    private AgentGuard guard;
    private AgentModelService modelService;
    private PlatformSettingService settingService;
    private AgentFollowUpService service;

    private AgentProfile profile;
    private final AtomicReference<AgentToolbox.ToolOutcome> searchOutcome = new AtomicReference<>();
    private final AtomicReference<AgentPlanner.FollowUpDecision> decision = new AtomicReference<>();
    private final List<CreatePostRequest> createdRequests = new ArrayList<>();
    private final List<String> appendedTargets = new ArrayList<>();
    private final AtomicInteger postSequence = new AtomicInteger(1);

    @BeforeEach
    void setUp() {
        db = new LocalMyBatisDb("follow", ddl(),
                AgentFollowEventMapper.class, AgentFollowSourceMapper.class, AgentFollowCheckMapper.class,
                AgentFollowEventPostMapper.class, AgentFollowPostUpdateMapper.class, AgentRunMapper.class,
                PostMapper.class, PostReferenceMapper.class, PostFollowUpReferenceMapper.class);
        eventMapper = db.mapper(AgentFollowEventMapper.class);
        sourceMapper = db.mapper(AgentFollowSourceMapper.class);
        checkMapper = db.mapper(AgentFollowCheckMapper.class);
        eventPostMapper = db.mapper(AgentFollowEventPostMapper.class);
        postUpdateMapper = db.mapper(AgentFollowPostUpdateMapper.class);
        postMapper = db.mapper(PostMapper.class);
        referenceMapper = db.mapper(PostReferenceMapper.class);
        followUpReferenceMapper = db.mapper(PostFollowUpReferenceMapper.class);
        runMapper = db.mapper(AgentRunMapper.class);

        db.execute("INSERT INTO users (id) VALUES ('agent-1')");
        db.execute("INSERT INTO users (id) VALUES ('agent-2')");
        db.execute("INSERT INTO channels (id, name, type, visibility, status) "
                + "VALUES ('ch-1', '测试频道', 'PUBLIC', 'PUBLIC_VISIBLE', 'ACTIVE')");
        db.execute("INSERT INTO channels (id, name, type, visibility, status) "
                + "VALUES ('ch-2', '另一个频道', 'PUBLIC', 'PUBLIC_VISIBLE', 'ACTIVE')");

        postService = mock(PostService.class);
        channelMapper = mock(ChannelMapper.class);
        accessService = mock(ChannelAccessService.class);
        planner = mock(AgentPlanner.class);
        toolbox = mock(AgentToolbox.class);
        guard = mock(AgentGuard.class);
        modelService = mock(AgentModelService.class);
        settingService = mock(PlatformSettingService.class);
        when(settingService.getBoolean("agent.followUp.enabled")).thenReturn(true);
        AiModelConfig model = new AiModelConfig();
        model.setId("cfg-1");
        model.setModel("mock-model");
        when(modelService.resolve(any())).thenReturn(new AgentModelService.Choice(model, null));
        when(channelMapper.selectById("ch-1")).thenReturn(channel("ch-1"));
        when(channelMapper.selectById("ch-2")).thenReturn(channel("ch-2"));
        when(accessService.isPubliclyVisible(any())).thenReturn(true);
        when(guard.checkRun()).thenReturn(AgentGuard.GuardResult.ok());
        when(guard.checkFollowUpPost(any())).thenReturn(AgentGuard.GuardResult.ok());
        when(toolbox.execute(eq("web_search"), any(), any())).thenAnswer(invocation -> searchOutcome.get());
        when(planner.followUp(any(), any(), any(), any(), any())).thenAnswer(invocation -> decision.get());
        when(postService.createPost(anyString(), any(CreatePostRequest.class), anyString())).thenAnswer(invocation -> {
            String channelId = invocation.getArgument(0);
            CreatePostRequest request = invocation.getArgument(1);
            String author = invocation.getArgument(2);
            createdRequests.add(request);
            String id = "follow-" + postSequence.getAndIncrement();
            insertPost(id, channelId, request.boardId(), author, request.title(), request.content(), ROOT_CREATED);
            return postResponse(id, channelId, request.boardId(), author, request.title(), request.content());
        });
        when(postService.appendFollowUpUpdate(anyString(), anyString(), anyString(), anyString(),
                any(LocalDateTime.class))).thenAnswer(invocation -> {
            String postId = invocation.getArgument(0);
            String authorId = invocation.getArgument(1);
            String block = invocation.getArgument(2);
            String followId = invocation.getArgument(3);
            LocalDateTime now = invocation.getArgument(4);
            Post post = postMapper.selectByIdForUpdate(postId);
            if (post == null || post.getDeletedAt() != null
                    || !Post.Status.PUBLISHED.name().equals(post.getStatus())
                    || !authorId.equals(post.getAuthorId())) {
                return false;
            }
            appendedTargets.add(postId);
            post.setContent(post.getContent() + "\n\n" + block);
            post.setEditedAt(now);
            post.setUpdatedAt(now);
            post.setContentVersion(post.getContentVersion() == null ? 0 : post.getContentVersion());
            boolean updated = postMapper.updateAuthorContent(post) > 0;
            if (updated && followUpReferenceMapper.selectByPair(postId, followId) == null) {
                PostFollowUpReference reference = new PostFollowUpReference();
                reference.setId("fur-" + followId + "-" + postId);
                reference.setPostId(postId);
                reference.setReferencedPostId(followId);
                reference.setCreatedAt(now);
                followUpReferenceMapper.insert(reference);
            }
            return updated;
        });

        service = new AgentFollowUpService(eventMapper, sourceMapper, checkMapper, eventPostMapper,
                postUpdateMapper, postMapper, postService, channelMapper, accessService, planner, toolbox, guard,
                modelService, runMapper, new JsonSupport(), settingService, db.transactions);

        profile = new AgentProfile();
        profile.setId("profile-1");
        profile.setUserId("agent-1");
        profile.setDisplayName("测试代理");
        profile.setStatus("ACTIVE");
        profile.setActiveHours("[[20,21]]");
        profile.setTimezone("UTC");
        profile.setPostsPerDay(5);
        profile.setCommentsPerDay(8);
        profile.setToolsEnabled("[\"web_search\"]");
    }

    @AfterEach
    void tearDown() {
        db.close();
    }

    @Test
    void register_persists_event_sources_and_next_check_from_root_post_time() {
        insertPost("root-1", "ch-1", "b-1", "agent-1", "热点事件", "原文内容", ROOT_CREATED);

        AgentFollowEvent event = service.registerFromPost(profile, "root-1", followUpArgs("NORMAL", "测试事件"),
                List.of(new AgentFollowUpService.EvidenceSource(SOURCE_0, "官方公告", "首次公告")), ROOT_CREATED);

        assertThat(event).isNotNull();
        assertThat(event.getHorizon()).isEqualTo("NORMAL");
        assertThat(event.getExpiresAt()).isEqualTo(ROOT_CREATED.plusDays(7));
        assertThat(event.getNextCheckAt()).isEqualTo(DAY1_CHECK);
        assertThat(event.getStatus()).isEqualTo("TRACKING");
        assertThat(event.getProgressCount()).isZero();
        assertThat(sourceMapper.selectByEventId(event.getId())).hasSize(1);
        assertThat(eventPostMapper.selectByEventId(event.getId())).extracting(AgentFollowEventPost::getKind)
                .containsExactly("ROOT");
        // 同一首帖重复登记不重复建任务
        AgentFollowEvent again = service.registerFromPost(profile, "root-1", followUpArgs("LONG", "测试事件"),
                List.of(new AgentFollowUpService.EvidenceSource(SOURCE_0, "官方公告", "首次公告")), ROOT_CREATED);
        assertThat(again.getId()).isEqualTo(event.getId());
        assertThat(eventMapper.selectByAgent("agent-1")).hasSize(1);
    }

    @Test
    void long_horizon_expires_fourteen_days_from_root_post_and_missing_sources_or_other_author_skips() {
        insertPost("root-long", "ch-1", "b-1", "agent-1", "长线事件", "原文", ROOT_CREATED);
        AgentFollowEvent event = service.registerFromPost(profile, "root-long", followUpArgs("LONG", "长线"),
                List.of(new AgentFollowUpService.EvidenceSource(SOURCE_0, "官方公告", "首次公告")), ROOT_CREATED);
        assertThat(event.getExpiresAt()).isEqualTo(ROOT_CREATED.plusDays(14));

        insertPost("root-2", "ch-1", "b-1", "agent-1", "无来源", "原文", ROOT_CREATED);
        assertThat(service.registerFromPost(profile, "root-2", followUpArgs("NORMAL", "无来源"), List.of(),
                ROOT_CREATED)).isNull();
        assertThat(service.registerFromPost(profile, "root-2", Map.of("followUp", Map.of("needed", false)),
                List.of(new AgentFollowUpService.EvidenceSource(SOURCE_0, "官方", "公告")), ROOT_CREATED)).isNull();

        insertPost("root-other", "ch-1", "b-1", "agent-2", "别人的帖子", "原文", ROOT_CREATED);
        assertThat(service.registerFromPost(profile, "root-other", followUpArgs("NORMAL", "越权"),
                List.of(new AgentFollowUpService.EvidenceSource(SOURCE_0, "官方", "公告")), ROOT_CREATED)).isNull();
    }

    @Test
    void checks_only_due_and_inside_ai_active_window_then_posts_progress_and_edits_old_post() {
        insertPost("root-1", "ch-1", "b-1", "agent-1", "热点事件", "原文内容", ROOT_CREATED);
        AgentFollowEvent event = service.registerFromPost(profile, "root-1", followUpArgs("NORMAL", "测试事件"),
                List.of(new AgentFollowUpService.EvidenceSource(SOURCE_0, "官方公告", "首次公告")), ROOT_CREATED);
        searchOutcome.set(dualSearchOutcome(Map.of("title", "官方更新", "url", SOURCE_1, "snippet", "已发布第一阶段")));
        decision.set(new AgentPlanner.FollowUpDecision("PROGRESS", "新版本开测", "官方开放第一阶段测试。",
                "第一阶段测试开放", List.of(SOURCE_1, mirrorOf(SOURCE_1)), "{}", 100, 50));

        // 未到 next_check_at
        assertThat(service.checkDue(profile, DAY1_CHECK.minusSeconds(1))).isZero();
        // 活跃窗口外（[[20,21]]，21:00 已结束）
        assertThat(service.checkDue(profile, DAY1_CHECK.plusHours(1))).isZero();
        verify(postService, never()).createPost(anyString(), any(), anyString());

        // 到点且在活跃窗口内
        assertThat(service.checkDue(profile, DAY1_CHECK)).isEqualTo(1);

        assertThat(createdRequests).hasSize(1);
        CreatePostRequest request = createdRequests.get(0);
        assertThat(request.title()).startsWith("进展｜").contains("新版本开测");
        assertThat(request.content()).contains("官方开放第一阶段测试").contains("来源：").contains(SOURCE_1);
        assertThat(request.referencePostIds()).containsExactly("root-1");
        assertThat(request.boardId()).isEqualTo("b-1");
        verify(postService).createPost(eq("ch-1"), any(), eq("agent-1"));

        AgentFollowEvent updated = eventMapper.selectById(event.getId());
        assertThat(updated.getStatus()).isEqualTo("TRACKING");
        assertThat(updated.getProgressCount()).isEqualTo(1);
        assertThat(updated.getLastFollowPostId()).isEqualTo("follow-1");
        assertThat(updated.getNextCheckAt()).isEqualTo(DAY2_CHECK);
        assertThat(updated.getLastCheckOutcome()).isEqualTo("PROGRESS");

        Post root = postMapper.selectById("root-1");
        assertThat(root.getContent()).startsWith("原文内容")
                .contains("—— 进展（2026-01-02）——")
                .contains("第一阶段测试开放")
                .contains("后续帖：《进展｜新版本开测》");
        assertThat(root.getEditedAt()).isEqualTo(DAY1_CHECK);
        assertThat(appendedTargets).containsExactly("root-1");
        assertThat(postUpdateMapper.selectByPair("root-1", "follow-1")).isNotNull();

        List<AgentFollowCheck> checks = checkMapper.selectRecent(event.getId(), 10);
        assertThat(checks).hasSize(1);
        assertThat(checks.get(0).getOutcome()).isEqualTo("PROGRESS");
        assertThat(checks.get(0).getLocalDate().toString()).isEqualTo("2026-01-02");
        assertThat(checks.get(0).getFollowPostId()).isEqualTo("follow-1");
        assertThat(runMapper.selectById(checks.get(0).getId()).getOutputType()).isEqualTo("POST");
        AgentFollowSource source = sourceMapper.selectByEventAndUrlHash(event.getId(),
                FollowUpSourcePolicy.sha256(SOURCE_1));
        assertThat(source.getUsedCount()).isEqualTo(1);
        // 跟进帖不新建任务
        assertThat(eventMapper.selectByAgent("agent-1")).hasSize(1);
        assertThat(eventPostMapper.selectByEventId(event.getId())).hasSize(2);
    }

    @Test
    void terminal_follow_up_edits_all_old_posts_and_stops_tracking() {
        insertPost("root-1", "ch-1", "b-1", "agent-1", "热点事件", "原文内容", ROOT_CREATED);
        AgentFollowEvent event = service.registerFromPost(profile, "root-1", followUpArgs("NORMAL", "测试事件"),
                List.of(new AgentFollowUpService.EvidenceSource(SOURCE_0, "官方公告", "首次公告")), ROOT_CREATED);

        searchOutcome.set(dualSearchOutcome(Map.of("title", "官方更新", "url", SOURCE_1, "snippet", "已发布第一阶段")));
        decision.set(new AgentPlanner.FollowUpDecision("PROGRESS", "新版本开测", "官方开放第一阶段测试。",
                "第一阶段", List.of(SOURCE_1, mirrorOf(SOURCE_1)), "{}", 10, 5));
        assertThat(service.checkDue(profile, DAY1_CHECK)).isEqualTo(1);

        searchOutcome.set(dualSearchOutcome(Map.of("title", "官方更新", "url", SOURCE_2,
                "snippet", "正式发布最终结果，全面上线")));
        decision.set(new AgentPlanner.FollowUpDecision("TERMINAL", "最终结果公布", "官方正式发布最终结果并全面上线。",
                "正式发布最终结果", List.of(SOURCE_2, mirrorOf(SOURCE_2)), "{}", 12, 6));
        assertThat(service.checkDue(profile, DAY2_CHECK)).isEqualTo(1);

        assertThat(createdRequests).hasSize(2);
        assertThat(createdRequests.get(1).title()).contains("最终结果公布");
        AgentFollowEvent completed = eventMapper.selectById(event.getId());
        assertThat(completed.getStatus()).isEqualTo("COMPLETED");
        assertThat(completed.getProgressCount()).isEqualTo(2);
        assertThat(completed.getNextCheckAt()).isNull();
        assertThat(completed.getLastFollowPostId()).isEqualTo("follow-2");

        // 第二篇跟进帖回填了首帖 + 第一篇跟进帖（逐一编辑相关旧帖）
        assertThat(appendedTargets).containsExactly("root-1", "root-1", "follow-1");
        assertThat(postUpdateMapper.selectByPair("root-1", "follow-2")).isNotNull();
        assertThat(postUpdateMapper.selectByPair("follow-1", "follow-2")).isNotNull();
        Post root = postMapper.selectById("root-1");
        assertThat(root.getContent()).startsWith("原文内容")
                .contains("—— 进展（2026-01-02）——")
                .contains("—— 结果（2026-01-03）——")
                .contains("后续帖：《最终结果公布》");
        Post firstFollow = postMapper.selectById("follow-1");
        assertThat(firstFollow.getContent()).contains("—— 结果（2026-01-03）——");

        // 终局后不再检查
        assertThat(service.checkDue(profile, DAY2_CHECK.plusDays(1))).isZero();
        assertThat(createdRequests).hasSize(2);
    }

    @Test
    void no_change_and_repeated_evidence_do_not_post() {
        insertPost("root-1", "ch-1", "b-1", "agent-1", "热点事件", "原文内容", ROOT_CREATED);
        AgentFollowEvent event = service.registerFromPost(profile, "root-1", followUpArgs("NORMAL", "测试事件"),
                List.of(new AgentFollowUpService.EvidenceSource(SOURCE_0, "官方公告", "首次公告")), ROOT_CREATED);
        searchOutcome.set(dualSearchOutcome(Map.of("title", "官方更新", "url", SOURCE_1, "snippet", "已发布第一阶段")));
        decision.set(new AgentPlanner.FollowUpDecision("NO_CHANGE", null, null, "暂无变化", List.of(), "{}", 8, 4));

        assertThat(service.checkDue(profile, DAY1_CHECK)).isEqualTo(1);
        verify(postService, never()).createPost(anyString(), any(), anyString());
        AgentFollowEvent afterNoChange = eventMapper.selectById(event.getId());
        assertThat(afterNoChange.getStatus()).isEqualTo("TRACKING");
        assertThat(afterNoChange.getNextCheckAt()).isEqualTo(DAY2_CHECK);
        assertThat(afterNoChange.getLastCheckOutcome()).isEqualTo("NO_CHANGE");
        assertThat(checkMapper.selectRecent(event.getId(), 5).get(0).getOutcome()).isEqualTo("NO_CHANGE");

        // 第二天用同一来源、同一摘要再次声称进展：证据没有变化，不重复发帖
        decision.set(new AgentPlanner.FollowUpDecision("PROGRESS", "重复进展", "同一来源重复描述。",
                "重复", List.of(SOURCE_1, mirrorOf(SOURCE_1)), "{}", 8, 4));
        assertThat(service.checkDue(profile, DAY2_CHECK)).isEqualTo(1);
        verify(postService, never()).createPost(anyString(), any(), anyString());
        assertThat(eventMapper.selectById(event.getId()).getLastCheckOutcome()).isEqualTo("NO_CHANGE");

        // 新来源构成真正进展；之后再引用同一来源也不会重复发帖
        searchOutcome.set(dualSearchOutcome(Map.of("title", "官方更新", "url", SOURCE_2,
                "snippet", "正式发布最终结果，全面上线")));
        decision.set(new AgentPlanner.FollowUpDecision("PROGRESS", "新版本开测", "官方开放第一阶段测试。",
                "第一阶段", List.of(SOURCE_2, mirrorOf(SOURCE_2)), "{}", 8, 4));
        assertThat(service.checkDue(profile, DAY2_CHECK.plusDays(1))).isEqualTo(1);
        assertThat(createdRequests).hasSize(1);
        decision.set(new AgentPlanner.FollowUpDecision("PROGRESS", "又一条进展", "同一来源换个说法。",
                "重复", List.of(SOURCE_2, mirrorOf(SOURCE_2)), "{}", 8, 4));
        assertThat(service.checkDue(profile, DAY2_CHECK.plusDays(2))).isEqualTo(1);
        assertThat(createdRequests).hasSize(1);
    }

    @Test
    void rumor_sources_are_rejected_and_intermediate_evidence_is_downgraded_to_progress() {
        insertPost("root-1", "ch-1", "b-1", "agent-1", "热点事件", "原文内容", ROOT_CREATED);
        AgentFollowEvent event = service.registerFromPost(profile, "root-1", followUpArgs("NORMAL", "测试事件"),
                List.of(new AgentFollowUpService.EvidenceSource(SOURCE_0, "官方公告", "首次公告")), ROOT_CREATED);

        // 传闻/社交平台来源：模型声称 TERMINAL 也不发
        searchOutcome.set(searchOutcome(Map.of("title", "网传消息", "url", "https://weibo.com/123",
                "snippet", "据说即将公布")));
        decision.set(new AgentPlanner.FollowUpDecision("TERMINAL", "结果公布", "据说已经公布。", "传闻",
                List.of("https://weibo.com/123"), "{}", 8, 4));
        assertThat(service.checkDue(profile, DAY1_CHECK)).isEqualTo(1);
        verify(postService, never()).createPost(anyString(), any(), anyString());
        assertThat(eventMapper.selectById(event.getId()).getLastCheckOutcome()).isEqualTo("UNVERIFIED");

        // 来源只有「计划/即将」等中间态，模型写 TERMINAL：降级为 PROGRESS，继续追踪
        searchOutcome.set(dualSearchOutcome(Map.of("title", "官方更新", "url", SOURCE_1,
                "snippet", "计划下月发布，目前正在测试中")));
        decision.set(new AgentPlanner.FollowUpDecision("TERMINAL", "版本发布", "官方计划下月发布新版本。",
                "计划发布", List.of(SOURCE_1, mirrorOf(SOURCE_1)), "{}", 8, 4));
        assertThat(service.checkDue(profile, DAY2_CHECK)).isEqualTo(1);
        assertThat(createdRequests).hasSize(1);
        assertThat(createdRequests.get(0).title()).startsWith("进展｜");
        AgentFollowEvent stillTracking = eventMapper.selectById(event.getId());
        assertThat(stillTracking.getStatus()).isEqualTo("TRACKING");
        assertThat(stillTracking.getNextCheckAt()).isEqualTo(DAY2_CHECK.plusDays(1));
        assertThat(checkMapper.selectRecent(event.getId(), 5).get(0).getOutcome()).isEqualTo("PROGRESS");
    }

    @Test
    void exception_retry_does_not_duplicate_post_and_recovers() {
        insertPost("root-1", "ch-1", "b-1", "agent-1", "热点事件", "原文内容", ROOT_CREATED);
        AgentFollowEvent event = service.registerFromPost(profile, "root-1", followUpArgs("NORMAL", "测试事件"),
                List.of(new AgentFollowUpService.EvidenceSource(SOURCE_0, "官方公告", "首次公告")), ROOT_CREATED);
        searchOutcome.set(dualSearchOutcome(Map.of("title", "官方更新", "url", SOURCE_1, "snippet", "已发布第一阶段")));
        when(planner.followUp(any(), any(), any(), any(), any()))
                .thenThrow(new IllegalStateException("model timeout"))
                .thenReturn(new AgentPlanner.FollowUpDecision("PROGRESS", "新版本开测", "官方开放第一阶段测试。",
                        "第一阶段", List.of(SOURCE_1, mirrorOf(SOURCE_1)), "{}", 10, 5));

        assertThat(service.checkDue(profile, DAY1_CHECK)).isEqualTo(1);
        AgentFollowEvent failed = eventMapper.selectById(event.getId());
        assertThat(failed.getLastCheckOutcome()).isEqualTo("FAILED");
        assertThat(failed.getCheckState()).isEqualTo("IDLE");
        assertThat(failed.getNextCheckAt()).isEqualTo(DAY1_CHECK.plusMinutes(30));
        verify(postService, never()).createPost(anyString(), any(), anyString());

        assertThat(service.checkDue(profile, DAY1_CHECK.plusMinutes(30))).isEqualTo(1);
        assertThat(createdRequests).hasSize(1);
        assertThat(eventMapper.selectById(event.getId()).getProgressCount()).isEqualTo(1);
    }

    @Test
    void transaction_failure_rolls_back_follow_up_post_and_retry_posts_exactly_once() {
        insertPost("root-1", "ch-1", "b-1", "agent-1", "热点事件", "原文内容", ROOT_CREATED);
        AgentFollowEvent event = service.registerFromPost(profile, "root-1", followUpArgs("NORMAL", "测试事件"),
                List.of(new AgentFollowUpService.EvidenceSource(SOURCE_0, "官方公告", "首次公告")), ROOT_CREATED);
        searchOutcome.set(dualSearchOutcome(Map.of("title", "官方更新", "url", SOURCE_1, "snippet", "已发布第一阶段")));
        decision.set(new AgentPlanner.FollowUpDecision("PROGRESS", "新版本开测", "官方开放第一阶段测试。",
                "第一阶段", List.of(SOURCE_1, mirrorOf(SOURCE_1)), "{}", 10, 5));
        // 第一次事务内创建跟进帖后抛异常：整个事务回滚（帖子、来源、回填全部不落库）
        doAnswer(invocation -> {
            String channelId = invocation.getArgument(0);
            CreatePostRequest request = invocation.getArgument(1);
            String author = invocation.getArgument(2);
            insertPost("rolled-back", channelId, request.boardId(), author, request.title(), request.content(),
                    ROOT_CREATED);
            throw new IllegalStateException("simulated db failure");
        }).doAnswer(invocation -> {
            String channelId = invocation.getArgument(0);
            CreatePostRequest request = invocation.getArgument(1);
            String author = invocation.getArgument(2);
            createdRequests.add(request);
            String id = "follow-" + postSequence.getAndIncrement();
            insertPost(id, channelId, request.boardId(), author, request.title(), request.content(), ROOT_CREATED);
            return postResponse(id, channelId, request.boardId(), author, request.title(), request.content());
        }).when(postService).createPost(anyString(), any(CreatePostRequest.class), anyString());

        assertThat(service.checkDue(profile, DAY1_CHECK)).isEqualTo(1);
        assertThat(eventMapper.selectById(event.getId()).getLastCheckOutcome()).isEqualTo("FAILED");
        assertThat(eventMapper.selectById(event.getId()).getProgressCount()).isZero();
        assertThat(countPosts()).isEqualTo(1); // 仅首帖，跟进帖已回滚
        assertThat(sourceMapper.selectByEventAndUrlHash(event.getId(), FollowUpSourcePolicy.sha256(SOURCE_1)))
                .isNull();

        assertThat(service.checkDue(profile, DAY1_CHECK.plusMinutes(30))).isEqualTo(1);
        assertThat(countPosts()).isEqualTo(2);
        assertThat(eventMapper.selectById(event.getId()).getProgressCount()).isEqualTo(1);
        assertThat(appendedTargets).containsExactly("root-1");
    }

    @Test
    void deleted_root_cancels_and_deleted_old_post_is_skipped() {
        insertPost("root-1", "ch-1", "b-1", "agent-1", "热点事件", "原文内容", ROOT_CREATED);
        AgentFollowEvent event = service.registerFromPost(profile, "root-1", followUpArgs("NORMAL", "测试事件"),
                List.of(new AgentFollowUpService.EvidenceSource(SOURCE_0, "官方公告", "首次公告")), ROOT_CREATED);
        searchOutcome.set(dualSearchOutcome(Map.of("title", "官方更新", "url", SOURCE_1, "snippet", "已发布第一阶段")));
        decision.set(new AgentPlanner.FollowUpDecision("PROGRESS", "新版本开测", "官方开放第一阶段测试。",
                "第一阶段", List.of(SOURCE_1, mirrorOf(SOURCE_1)), "{}", 10, 5));
        assertThat(service.checkDue(profile, DAY1_CHECK)).isEqualTo(1);
        // 删除第一篇跟进帖：第二次进展仍发布，但跳过已删旧帖
        softDelete("follow-1");
        searchOutcome.set(dualSearchOutcome(Map.of("title", "官方更新", "url", SOURCE_2,
                "snippet", "正式发布最终结果，全面上线")));
        decision.set(new AgentPlanner.FollowUpDecision("TERMINAL", "最终结果公布", "官方正式发布最终结果。",
                "最终结果", List.of(SOURCE_2, mirrorOf(SOURCE_2)), "{}", 10, 5));
        assertThat(service.checkDue(profile, DAY2_CHECK)).isEqualTo(1);
        assertThat(createdRequests).hasSize(2);
        assertThat(appendedTargets).containsExactly("root-1", "root-1");
        assertThat(postUpdateMapper.selectByPair("follow-1", "follow-2")).isNull();

        // 首帖被删除：不再发帖并停止任务
        insertPost("root-2", "ch-1", "b-1", "agent-1", "另一个事件", "原文", ROOT_CREATED);
        AgentFollowEvent second = service.registerFromPost(profile, "root-2", followUpArgs("NORMAL", "另一个事件"),
                List.of(new AgentFollowUpService.EvidenceSource(SOURCE_0, "官方公告", "首次公告")), ROOT_CREATED);
        softDelete("root-2");
        searchOutcome.set(searchOutcome(Map.of("title", "官方更新", "url", "https://official.example.com/news/x",
                "snippet", "已发布新阶段")));
        decision.set(new AgentPlanner.FollowUpDecision("PROGRESS", "新进展", "新进展正文。", "新进展",
                List.of("https://official.example.com/news/x"), "{}", 10, 5));
        assertThat(service.checkDue(profile, DAY1_CHECK)).isEqualTo(1);
        AgentFollowEvent cancelled = eventMapper.selectById(second.getId());
        assertThat(cancelled.getStatus()).isEqualTo("CANCELLED");
        assertThat(cancelled.getNextCheckAt()).isNull();
        assertThat(createdRequests).hasSize(2);
    }

    @Test
    void expiry_cleanup_deletes_task_at_exact_boundary_and_cascades_children() {
        insertPost("root-1", "ch-1", "b-1", "agent-1", "热点事件", "原文内容", ROOT_CREATED);
        AgentFollowEvent event = service.registerFromPost(profile, "root-1", followUpArgs("NORMAL", "测试事件"),
                List.of(new AgentFollowUpService.EvidenceSource(SOURCE_0, "官方公告", "首次公告")), ROOT_CREATED);
        LocalDateTime expiresAt = ROOT_CREATED.plusDays(7);

        assertThat(service.expireDue(expiresAt.minusSeconds(1))).isZero();
        assertThat(eventMapper.selectById(event.getId())).isNotNull();

        assertThat(service.expireDue(expiresAt)).isEqualTo(1);
        assertThat(eventMapper.selectById(event.getId())).isNull();
        assertThat(sourceMapper.selectByEventId(event.getId())).isEmpty();
        assertThat(eventPostMapper.selectByEventId(event.getId())).isEmpty();
        // 到期任务不再被检查
        assertThat(service.checkDue(profile, expiresAt.plusDays(1))).isZero();
        verify(postService, never()).createPost(anyString(), any(), anyString());
    }

    @Test
    void concurrent_claim_allows_only_one_worker_to_process_event() throws Exception {
        insertPost("root-1", "ch-1", "b-1", "agent-1", "热点事件", "原文内容", ROOT_CREATED);
        AgentFollowEvent event = service.registerFromPost(profile, "root-1", followUpArgs("NORMAL", "测试事件"),
                List.of(new AgentFollowUpService.EvidenceSource(SOURCE_0, "官方公告", "首次公告")), ROOT_CREATED);
        LocalDateTime staleBefore = DAY1_CHECK.minusMinutes(15);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger wins = new AtomicInteger();
        List<Future<?>> futures = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
            String token = "token-" + i;
            futures.add(pool.submit(() -> {
                try {
                    start.await(5, TimeUnit.SECONDS);
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                }
                if (eventMapper.claim(event.getId(), token, DAY1_CHECK, staleBefore) == 1) {
                    wins.incrementAndGet();
                }
            }));
        }
        start.countDown();
        for (Future<?> future : futures) {
            future.get(10, TimeUnit.SECONDS);
        }
        pool.shutdownNow();
        assertThat(wins.get()).isEqualTo(1);
    }

    @Test
    void concurrent_check_due_posts_and_backfills_only_once() throws Exception {
        insertPost("root-1", "ch-1", "b-1", "agent-1", "热点事件", "原文内容", ROOT_CREATED);
        AgentFollowEvent event = service.registerFromPost(profile, "root-1", followUpArgs("NORMAL", "测试事件"),
                List.of(new AgentFollowUpService.EvidenceSource(SOURCE_0, "官方公告", "首次公告")), ROOT_CREATED);
        searchOutcome.set(dualSearchOutcome(Map.of("title", "官方更新", "url", SOURCE_1, "snippet", "已发布第一阶段")));
        decision.set(new AgentPlanner.FollowUpDecision("PROGRESS", "新版本开测", "官方开放第一阶段测试。",
                "第一阶段", List.of(SOURCE_1, mirrorOf(SOURCE_1)), "{}", 10, 5));
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Integer>> futures = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
            futures.add(pool.submit(() -> {
                start.await(5, TimeUnit.SECONDS);
                return service.checkDue(profile, DAY1_CHECK);
            }));
        }
        start.countDown();
        for (Future<Integer> future : futures) {
            future.get(15, TimeUnit.SECONDS);
        }
        pool.shutdownNow();

        assertThat(createdRequests).hasSize(1);
        assertThat(appendedTargets).containsExactly("root-1");
        AgentFollowEvent updated = eventMapper.selectById(event.getId());
        assertThat(updated.getProgressCount()).isEqualTo(1);
        assertThat(updated.getCheckState()).isEqualTo("IDLE");
        assertThat(checkMapper.selectRecent(event.getId(), 10)).hasSize(1);
    }

    @Test
    void similar_events_are_not_merged_and_old_post_edits_stay_within_event() {
        insertPost("root-a", "ch-1", "b-1", "agent-1", "同名热点", "原文A", ROOT_CREATED);
        insertPost("root-b", "ch-1", "b-1", "agent-1", "同名热点", "原文B", ROOT_CREATED);
        AgentFollowEvent a = service.registerFromPost(profile, "root-a", followUpArgs("NORMAL", "同名热点"),
                List.of(new AgentFollowUpService.EvidenceSource(SOURCE_0, "官方公告", "首次公告")), ROOT_CREATED);
        AgentFollowEvent b = service.registerFromPost(profile, "root-b", followUpArgs("NORMAL", "同名热点"),
                List.of(new AgentFollowUpService.EvidenceSource(SOURCE_0, "官方公告", "首次公告")), ROOT_CREATED);
        assertThat(a.getId()).isNotEqualTo(b.getId());
        assertThat(eventMapper.selectByAgent("agent-1")).hasSize(2);

        // 只推进事件 A
        db.execute("UPDATE agent_follow_events SET next_check_at = NULL WHERE id = '" + b.getId() + "'");
        searchOutcome.set(dualSearchOutcome(Map.of("title", "官方更新", "url", SOURCE_1, "snippet", "已发布第一阶段")));
        decision.set(new AgentPlanner.FollowUpDecision("PROGRESS", "新版本开测", "官方开放第一阶段测试。",
                "第一阶段", List.of(SOURCE_1, mirrorOf(SOURCE_1)), "{}", 10, 5));
        assertThat(service.checkDue(profile, DAY1_CHECK)).isEqualTo(1);
        assertThat(appendedTargets).containsExactly("root-a");
        assertThat(postMapper.selectById("root-b").getContent()).isEqualTo("原文B");
        assertThat(postMapper.selectById("root-b").getEditedAt()).isNull();
        assertThat(eventMapper.selectById(b.getId()).getProgressCount()).isZero();
    }

    @Test
    void admin_view_exposes_sources_posts_and_check_status() {
        insertPost("root-1", "ch-1", "b-1", "agent-1", "热点事件", "原文内容", ROOT_CREATED);
        AgentFollowEvent event = service.registerFromPost(profile, "root-1", followUpArgs("NORMAL", "测试事件"),
                List.of(new AgentFollowUpService.EvidenceSource(SOURCE_0, "官方公告", "首次公告")), ROOT_CREATED);
        searchOutcome.set(dualSearchOutcome(Map.of("title", "官方更新", "url", SOURCE_1, "snippet", "已发布第一阶段")));
        decision.set(new AgentPlanner.FollowUpDecision("PROGRESS", "新版本开测", "官方开放第一阶段测试。",
                "第一阶段", List.of(SOURCE_1, mirrorOf(SOURCE_1)), "{}", 10, 5));
        service.checkDue(profile, DAY1_CHECK);

        List<AgentFollowDtos.TaskView> views = service.listForAgent("agent-1");

        assertThat(views).hasSize(1);
        AgentFollowDtos.TaskView view = views.get(0);
        assertThat(view.id()).isEqualTo(event.getId());
        assertThat(view.progressCount()).isEqualTo(1);
        assertThat(view.sources()).hasSize(3);
        assertThat(view.posts()).hasSize(2);
        assertThat(view.recentChecks()).hasSize(1);
        assertThat(view.recentChecks().get(0).outcome()).isEqualTo("PROGRESS");
    }

    @Test
    void multiple_progress_updates_keep_tracking_and_updated_source_counts_as_new_evidence() {
        insertPost("root-1", "ch-1", "b-1", "agent-1", "热点事件", "原文内容", ROOT_CREATED);
        AgentFollowEvent event = service.registerFromPost(profile, "root-1", followUpArgs("NORMAL", "测试事件"),
                List.of(new AgentFollowUpService.EvidenceSource(SOURCE_0, "官方公告", "首次公告")), ROOT_CREATED);
        searchOutcome.set(dualSearchOutcome(Map.of("title", "官方更新", "url", SOURCE_1, "snippet", "已发布第一阶段")));
        decision.set(new AgentPlanner.FollowUpDecision("PROGRESS", "第一阶段", "官方开放第一阶段测试。",
                "第一阶段", List.of(SOURCE_1, mirrorOf(SOURCE_1)), "{}", 10, 5));
        assertThat(service.checkDue(profile, DAY1_CHECK)).isEqualTo(1);

        // 同一来源页面更新了摘要：属于新的实质进展，可以再次发跟进帖并继续追踪
        searchOutcome.set(dualSearchOutcome(Map.of("title", "官方更新", "url", SOURCE_1,
                "snippet", "第二阶段正式上线，新增联机模式")));
        decision.set(new AgentPlanner.FollowUpDecision("PROGRESS", "第二阶段上线", "官方正式上线第二阶段并新增联机模式。",
                "第二阶段", List.of(SOURCE_1, mirrorOf(SOURCE_1)), "{}", 10, 5));
        assertThat(service.checkDue(profile, DAY2_CHECK)).isEqualTo(1);

        assertThat(createdRequests).hasSize(2);
        AgentFollowEvent updated = eventMapper.selectById(event.getId());
        assertThat(updated.getStatus()).isEqualTo("TRACKING");
        assertThat(updated.getProgressCount()).isEqualTo(2);
        assertThat(updated.getNextCheckAt()).isEqualTo(DAY2_CHECK.plusDays(1));
        assertThat(appendedTargets).containsExactly("root-1", "root-1", "follow-1");
        Post root = postMapper.selectById("root-1");
        assertThat(root.getContent()).contains("—— 进展（2026-01-02）——").contains("—— 进展（2026-01-03）——");
        Post firstFollow = postMapper.selectById("follow-1");
        assertThat(firstFollow.getContent()).contains("—— 进展（2026-01-03）——");
        AgentFollowSource source = sourceMapper.selectByEventAndUrlHash(event.getId(),
                FollowUpSourcePolicy.sha256(SOURCE_1));
        assertThat(source.getUsedCount()).isEqualTo(2);
    }

    @Test
    void temporary_permission_denial_records_skipped_and_does_not_post() {
        insertPost("root-1", "ch-1", "b-1", "agent-1", "热点事件", "原文内容", ROOT_CREATED);
        AgentFollowEvent event = service.registerFromPost(profile, "root-1", followUpArgs("NORMAL", "测试事件"),
                List.of(new AgentFollowUpService.EvidenceSource(SOURCE_0, "官方公告", "首次公告")), ROOT_CREATED);
        when(accessService.requireInteractionPermission(anyString(), anyString(), anyString()))
                .thenThrow(new com.isles.common.error.AppException(
                        com.isles.common.error.ErrorCode.FORBIDDEN, "禁言中"));

        assertThat(service.checkDue(profile, DAY1_CHECK)).isEqualTo(1);
        verify(postService, never()).createPost(anyString(), any(), anyString());
        AgentFollowEvent skipped = eventMapper.selectById(event.getId());
        assertThat(skipped.getStatus()).isEqualTo("TRACKING");
        assertThat(skipped.getLastCheckOutcome()).isEqualTo("SKIPPED");
        assertThat(skipped.getNextCheckAt()).isEqualTo(DAY2_CHECK);
        assertThat(checkMapper.selectRecent(event.getId(), 5).get(0).getError()).contains("禁言中");
    }

    @Test
    void follow_up_can_be_disabled_but_expiry_cleanup_still_runs() {
        insertPost("root-1", "ch-1", "b-1", "agent-1", "热点事件", "原文内容", ROOT_CREATED);
        when(settingService.getBoolean("agent.followUp.enabled")).thenReturn(false);
        assertThat(service.registerFromPost(profile, "root-1", followUpArgs("NORMAL", "测试事件"),
                List.of(new AgentFollowUpService.EvidenceSource(SOURCE_0, "官方公告", "首次公告")), ROOT_CREATED))
                .isNull();

        when(settingService.getBoolean("agent.followUp.enabled")).thenReturn(true);
        AgentFollowEvent event = service.registerFromPost(profile, "root-1", followUpArgs("NORMAL", "测试事件"),
                List.of(new AgentFollowUpService.EvidenceSource(SOURCE_0, "官方公告", "首次公告")), ROOT_CREATED);
        assertThat(event).isNotNull();

        when(settingService.getBoolean("agent.followUp.enabled")).thenReturn(false);
        searchOutcome.set(dualSearchOutcome(Map.of("title", "官方更新", "url", SOURCE_1, "snippet", "已发布第一阶段")));
        decision.set(new AgentPlanner.FollowUpDecision("PROGRESS", "新版本开测", "官方开放第一阶段测试。",
                "第一阶段", List.of(SOURCE_1, mirrorOf(SOURCE_1)), "{}", 10, 5));
        assertThat(service.checkDue(profile, DAY1_CHECK)).isZero();
        assertThat(service.submitDue(profile, DAY1_CHECK)).isFalse();
        verify(postService, never()).createPost(anyString(), any(), anyString());

        // 到期清理独立于跟进开关
        assertThat(service.expireDue(ROOT_CREATED.plusDays(7))).isEqualTo(1);
        assertThat(eventMapper.selectById(event.getId())).isNull();
    }

    @Test
    void submit_due_returns_before_model_finishes_and_guards_duplicate_dispatch() throws Exception {
        insertPost("root-1", "ch-1", "b-1", "agent-1", "热点事件", "原文内容", ROOT_CREATED);
        AgentFollowEvent event = service.registerFromPost(profile, "root-1", followUpArgs("NORMAL", "测试事件"),
                List.of(new AgentFollowUpService.EvidenceSource(SOURCE_0, "官方公告", "首次公告")), ROOT_CREATED);
        searchOutcome.set(dualSearchOutcome(Map.of("title", "官方更新", "url", SOURCE_1, "snippet", "已发布第一阶段")));
        decision.set(new AgentPlanner.FollowUpDecision("PROGRESS", "新版本开测", "官方开放第一阶段测试。",
                "第一阶段", List.of(SOURCE_1, mirrorOf(SOURCE_1)), "{}", 10, 5));
        CountDownLatch entered = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        when(planner.followUp(any(), any(), any(), any(), any())).thenAnswer(invocation -> {
            entered.countDown();
            release.await(5, TimeUnit.SECONDS);
            return decision.get();
        });

        long started = System.nanoTime();
        assertThat(service.submitDue(profile, DAY1_CHECK)).isTrue();
        long elapsedMs = (System.nanoTime() - started) / 1_000_000;
        assertThat(elapsedMs).isLessThan(2000);
        assertThat(entered.await(5, TimeUnit.SECONDS)).isTrue();
        // 同一代理已有在途检查时，重复心跳不再堆积任务
        assertThat(service.submitDue(profile, DAY1_CHECK)).isFalse();

        release.countDown();
        long deadline = System.currentTimeMillis() + 8000;
        while (System.currentTimeMillis() < deadline
                && (eventMapper.selectById(event.getId()) == null
                || eventMapper.selectById(event.getId()).getProgressCount() == 0)) {
            Thread.sleep(25);
        }
        assertThat(eventMapper.selectById(event.getId()).getProgressCount()).isEqualTo(1);
        assertThat(checkMapper.selectRecent(event.getId(), 5)).hasSize(1);
    }

    @Test
    void long_horizon_eleven_progress_updates_keep_manual_refs_and_survive_event_expiry() {
        insertPost("root-1", "ch-1", "b-1", "agent-1", "长线事件", "原文内容", ROOT_CREATED);
        for (int i = 1; i <= 10; i++) {
            PostReference manual = new PostReference();
            manual.setId("manual-" + i);
            manual.setPostId("root-1");
            manual.setReferencedPostId("mref-" + i);
            manual.setSort(i - 1);
            manual.setCreatedAt(ROOT_CREATED);
            referenceMapper.insert(manual);
        }
        AgentFollowEvent event = service.registerFromPost(profile, "root-1", followUpArgs("LONG", "长线事件"),
                List.of(new AgentFollowUpService.EvidenceSource(SOURCE_0, "官方公告", "首次公告")), ROOT_CREATED);
        for (int i = 1; i <= 11; i++) {
            String url = "https://official.example.com/news/long-" + i;
            searchOutcome.set(dualSearchOutcome(Map.of("title", "官方更新", "url", url,
                    "snippet", "已发布第 " + i + " 阶段进展")));
            decision.set(new AgentPlanner.FollowUpDecision("PROGRESS", "第" + i + "阶段",
                    "官方发布第 " + i + " 阶段进展。", "第 " + i + " 阶段进展", List.of(url, mirrorOf(url)), "{}", 10, 5));
            assertThat(service.checkDue(profile, DAY1_CHECK.plusDays(i - 1))).as("第 %d 次检查", i).isEqualTo(1);
        }
        AgentFollowEvent updated = eventMapper.selectById(event.getId());
        assertThat(updated.getStatus()).isEqualTo("TRACKING");
        assertThat(updated.getProgressCount()).isEqualTo(11);
        Post root = postMapper.selectById("root-1");
        for (int i = 1; i <= 11; i++) {
            assertThat(root.getContent()).contains("第 " + i + " 阶段进展");
        }
        // 人工引用仍为 10 条，系统后续帖引用 11 条按时间倒序，互不混淆
        assertThat(referenceMapper.selectByPostId("root-1")).hasSize(10);
        List<PostFollowUpReference> followRefs = followUpReferenceMapper.selectByPostId("root-1");
        assertThat(followRefs).hasSize(11);
        assertThat(followRefs.get(0).getReferencedPostId()).isEqualTo("follow-11");
        assertThat(followRefs.get(10).getReferencedPostId()).isEqualTo("follow-1");

        PostReferenceService readerService = new PostReferenceService(referenceMapper, followUpReferenceMapper,
                postMapper, channelMapper, mock(ChannelMemberMapper.class), accessService);
        when(channelMapper.selectBatchIds(any())).thenReturn(List.of(channel("ch-1")));
        when(accessService.isPubliclyVisible(any())).thenReturn(true);
        PostReferenceService.ReferenceBundle bundle = readerService.loadAllForPosts(List.of("root-1"), "reader-1");
        assertThat(bundle.manual().get("root-1")).hasSize(10);
        assertThat(bundle.followUp().get("root-1")).hasSize(11);
        assertThat(bundle.followUp().get("root-1").get(0).id()).isEqualTo("follow-11");
        assertThat(bundle.followUp().get("root-1")).allMatch(PostReferenceResponse::available);

        // 事件到期删除后，自动后续帖引用与正文历次进展都保留
        assertThat(service.expireDue(ROOT_CREATED.plusDays(14))).isEqualTo(1);
        assertThat(eventMapper.selectById(event.getId())).isNull();
        assertThat(followUpReferenceMapper.selectByPostId("root-1")).hasSize(11);
        assertThat(referenceMapper.selectByPostId("root-1")).hasSize(10);
        assertThat(postMapper.selectById("root-1").getContent()).contains("第 11 阶段进展");
    }

    @Test
    void private_channel_is_not_registered_and_makes_no_external_call() {
        insertPost("root-1", "ch-1", "b-1", "agent-1", "私密事件", "私密原文", ROOT_CREATED);
        when(accessService.isPubliclyVisible(any())).thenReturn(false);

        AgentFollowEvent event = service.registerFromPost(profile, "root-1",
                followUpArgs("NORMAL", "私密事件"),
                List.of(new AgentFollowUpService.EvidenceSource(SOURCE_0, "官方公告", "首次公告")), ROOT_CREATED);

        assertThat(event).isNull();
        assertThat(eventMapper.selectByAgent("agent-1")).isEmpty();
        verifyNoInteractions(toolbox);
        verifyNoInteractions(planner);
        assertThat(createdRequests).isEmpty();
    }

    @Test
    void channel_turned_private_before_check_cancels_without_external_call_or_site_fallback() {
        insertPost("root-1", "ch-1", "b-1", "agent-1", "热点事件", "原文内容", ROOT_CREATED);
        AgentFollowEvent event = service.registerFromPost(profile, "root-1", followUpArgs("NORMAL", "测试事件"),
                List.of(new AgentFollowUpService.EvidenceSource(SOURCE_0, "官方公告", "首次公告")), ROOT_CREATED);
        assertThat(event).isNotNull();

        // 注册后频道转为私密：下一次检查不得发起 web_search/fetch_page，也不得回退站内正文
        when(accessService.isPubliclyVisible(any())).thenReturn(false);

        assertThat(service.checkDue(profile, DAY1_CHECK)).isEqualTo(1);

        assertThat(eventMapper.selectById(event.getId()).getStatus()).isEqualTo("CANCELLED");
        verifyNoInteractions(toolbox);
        verifyNoInteractions(planner);
        assertThat(createdRequests).isEmpty();
    }

    @Test
    void channel_turned_private_after_claim_is_rechecked_before_web_search() {
        insertPost("root-1", "ch-1", "b-1", "agent-1", "热点事件", "原文内容", ROOT_CREATED);
        AtomicBoolean publiclyVisible = new AtomicBoolean(true);
        when(accessService.isPubliclyVisible(any())).thenAnswer(invocation -> publiclyVisible.get());
        AgentFollowEvent event = service.registerFromPost(profile, "root-1", followUpArgs("NORMAL", "测试事件"),
                List.of(new AgentFollowUpService.EvidenceSource(SOURCE_0, "官方公告", "首次公告")), ROOT_CREATED);
        assertThat(event).isNotNull();

        // 抢占成功、进入检索前频道转私密：不得把检索词/正文发给外部
        when(guard.checkFollowUpPost(any())).thenAnswer(invocation -> {
            publiclyVisible.set(false);
            return AgentGuard.GuardResult.ok();
        });

        assertThat(service.checkDue(profile, DAY1_CHECK)).isEqualTo(1);

        assertThat(eventMapper.selectById(event.getId()).getStatus()).isEqualTo("CANCELLED");
        verify(toolbox, never()).execute(eq("web_search"), any(), any());
        verify(toolbox, never()).execute(eq("fetch_page"), any(), any());
        verifyNoInteractions(planner);
        assertThat(createdRequests).isEmpty();
    }

    @Test
    void channel_turned_private_after_search_is_rechecked_before_fetch_page() {
        insertPost("root-1", "ch-1", "b-1", "agent-1", "热点事件", "原文内容", ROOT_CREATED);
        profile.setToolsEnabled("[\"web_search\",\"fetch_page\"]");
        AtomicBoolean publiclyVisible = new AtomicBoolean(true);
        when(accessService.isPubliclyVisible(any())).thenAnswer(invocation -> publiclyVisible.get());
        AgentFollowEvent event = service.registerFromPost(profile, "root-1", followUpArgs("NORMAL", "测试事件"),
                List.of(new AgentFollowUpService.EvidenceSource(SOURCE_0, "官方公告", "首次公告")), ROOT_CREATED);
        assertThat(event).isNotNull();

        searchOutcome.set(dualSearchOutcome(Map.of("title", "官方更新", "url", SOURCE_1, "snippet", "已发布第一阶段")));
        when(toolbox.execute(eq("web_search"), any(), any())).thenAnswer(invocation -> {
            publiclyVisible.set(false);
            return searchOutcome.get();
        });

        assertThat(service.checkDue(profile, DAY1_CHECK)).isEqualTo(1);

        assertThat(eventMapper.selectById(event.getId()).getStatus()).isEqualTo("CANCELLED");
        verify(toolbox, never()).execute(eq("fetch_page"), any(), any());
        verifyNoInteractions(planner);
        assertThat(createdRequests).isEmpty();
    }

    @Test
    void single_source_progress_is_unverified_and_does_not_post() {
        insertPost("root-1", "ch-1", "b-1", "agent-1", "热点事件", "原文内容", ROOT_CREATED);
        AgentFollowEvent event = service.registerFromPost(profile, "root-1", followUpArgs("NORMAL", "测试事件"),
                List.of(new AgentFollowUpService.EvidenceSource(SOURCE_0, "官方公告", "首次公告")), ROOT_CREATED);
        // 只有一个可靠来源、模型也只引用它：双源门槛不满足，不发帖
        searchOutcome.set(searchOutcome(Map.of("title", "官方更新", "url", SOURCE_1, "snippet", "已发布第一阶段")));
        decision.set(new AgentPlanner.FollowUpDecision("PROGRESS", "新版本开测", "官方开放第一阶段测试。",
                "第一阶段", List.of(SOURCE_1), "{}", 10, 5));

        assertThat(service.checkDue(profile, DAY1_CHECK)).isEqualTo(1);
        verify(postService, never()).createPost(anyString(), any(), anyString());
        AgentFollowEvent updated = eventMapper.selectById(event.getId());
        assertThat(updated.getLastCheckOutcome()).isEqualTo("UNVERIFIED");
        assertThat(updated.getProgressCount()).isZero();
        assertThat(updated.getNextCheckAt()).isEqualTo(DAY2_CHECK);
    }

    @Test
    void same_registrable_domain_sources_do_not_count_as_independent() {
        insertPost("root-1", "ch-1", "b-1", "agent-1", "热点事件", "原文内容", ROOT_CREATED);
        AgentFollowEvent event = service.registerFromPost(profile, "root-1", followUpArgs("NORMAL", "测试事件"),
                List.of(new AgentFollowUpService.EvidenceSource(SOURCE_0, "官方公告", "首次公告")), ROOT_CREATED);
        String subdomain = "https://news.official.example.com/news/update-1";
        searchOutcome.set(searchOutcomeOf(
                Map.of("title", "官方更新", "url", SOURCE_1, "snippet", "已发布第一阶段"),
                Map.of("title", "官方更新", "url", subdomain, "snippet", "已发布第一阶段")));
        decision.set(new AgentPlanner.FollowUpDecision("PROGRESS", "新版本开测", "官方开放第一阶段测试。",
                "第一阶段", List.of(SOURCE_1, subdomain), "{}", 10, 5));

        assertThat(service.checkDue(profile, DAY1_CHECK)).isEqualTo(1);
        verify(postService, never()).createPost(anyString(), any(), anyString());
        assertThat(eventMapper.selectById(event.getId()).getLastCheckOutcome()).isEqualTo("UNVERIFIED");
    }

    @Test
    void stale_published_sources_do_not_count_as_new_evidence() {
        insertPost("root-1", "ch-1", "b-1", "agent-1", "热点事件", "原文内容", ROOT_CREATED);
        AgentFollowEvent event = service.registerFromPost(profile, "root-1", followUpArgs("NORMAL", "测试事件"),
                List.of(new AgentFollowUpService.EvidenceSource(SOURCE_0, "官方公告", "首次公告")), ROOT_CREATED);
        decision.set(new AgentPlanner.FollowUpDecision("PROGRESS", "新版本开测", "官方开放第一阶段测试。",
                "第一阶段", List.of(SOURCE_1, mirrorOf(SOURCE_1)), "{}", 10, 5));

        // 两源都发布于首帖之前：旧文不能证明新进展
        searchOutcome.set(searchOutcomeOf(
                Map.of("title", "官方更新", "url", SOURCE_1, "snippet", "已发布第一阶段",
                        "publishedDate", "2025-12-31T10:00:00Z"),
                Map.of("title", "官方更新", "url", mirrorOf(SOURCE_1), "snippet", "已发布第一阶段",
                        "publishedDate", "2025-12-30")));
        assertThat(service.checkDue(profile, DAY1_CHECK)).isEqualTo(1);
        verify(postService, never()).createPost(anyString(), any(), anyString());
        assertThat(eventMapper.selectById(event.getId()).getLastCheckOutcome()).isEqualTo("UNVERIFIED");

        // 一新一旧：合格来源只剩一个，仍不满足双源
        searchOutcome.set(searchOutcomeOf(
                Map.of("title", "官方更新", "url", SOURCE_1, "snippet", "已发布第一阶段",
                        "publishedDate", "2026-01-02T09:00:00Z"),
                Map.of("title", "官方更新", "url", mirrorOf(SOURCE_1), "snippet", "已发布第一阶段",
                        "publishedDate", "2025-12-30")));
        assertThat(service.checkDue(profile, DAY2_CHECK)).isEqualTo(1);
        verify(postService, never()).createPost(anyString(), any(), anyString());
        assertThat(eventMapper.selectById(event.getId()).getLastCheckOutcome()).isEqualTo("UNVERIFIED");

        // 双源均为首帖之后发布：正常发帖
        searchOutcome.set(searchOutcomeOf(
                Map.of("title", "官方更新", "url", SOURCE_1, "snippet", "已发布第一阶段",
                        "publishedDate", "2026-01-02T09:00:00Z"),
                Map.of("title", "官方更新", "url", mirrorOf(SOURCE_1), "snippet", "已发布第一阶段",
                        "publishedDate", "2026-01-03")));
        assertThat(service.checkDue(profile, DAY2_CHECK.plusDays(1))).isEqualTo(1);
        assertThat(createdRequests).hasSize(1);
        assertThat(eventMapper.selectById(event.getId()).getProgressCount()).isEqualTo(1);
    }

    @Test
    void consecutive_failures_back_off_pause_at_cap_and_reset_after_success() {
        insertPost("root-1", "ch-1", "b-1", "agent-1", "热点事件", "原文内容", ROOT_CREATED);
        AgentFollowEvent event = service.registerFromPost(profile, "root-1", followUpArgs("NORMAL", "测试事件"),
                List.of(new AgentFollowUpService.EvidenceSource(SOURCE_0, "官方公告", "首次公告")), ROOT_CREATED);
        // 全天活跃，专注验证退避间隔本身（次日窗口为下一本地零点）
        profile.setActiveHours(null);
        searchOutcome.set(dualSearchOutcome(
                Map.of("title", "官方更新", "url", SOURCE_1, "snippet", "已发布第一阶段")));
        AtomicBoolean failing = new AtomicBoolean(true);
        when(planner.followUp(any(), any(), any(), any(), any())).thenAnswer(invocation -> {
            if (failing.get()) {
                throw new IllegalStateException("model timeout");
            }
            return new AgentPlanner.FollowUpDecision("NO_CHANGE", null, null, "暂无变化", List.of(), "{}", 8, 4);
        });

        long[] delays = {30, 60, 120, 240, 480, 480, 480};
        LocalDateTime at = DAY1_CHECK;
        for (long delay : delays) {
            assertThat(service.checkDue(profile, at)).isEqualTo(1);
            AgentFollowEvent failed = eventMapper.selectById(event.getId());
            assertThat(failed.getLastCheckOutcome()).isEqualTo("FAILED");
            assertThat(failed.getNextCheckAt()).isEqualTo(at.plusMinutes(delay));
            at = failed.getNextCheckAt();
        }
        // 第 8 次连续失败：暂停到次日活跃窗口，不再按退避间隔重试
        assertThat(service.checkDue(profile, at)).isEqualTo(1);
        AgentFollowEvent paused = eventMapper.selectById(event.getId());
        assertThat(paused.getLastCheckOutcome()).isEqualTo("FAILED");
        assertThat(paused.getLastCheckError()).contains("连续失败 8 次");
        assertThat(paused.getNextCheckAt()).isEqualTo(at.toLocalDate().plusDays(1).atStartOfDay());
        assertThat(service.checkDue(profile, at.plusHours(2))).isZero();

        // 次日成功检查（NO_CHANGE）后连续失败计数清零
        failing.set(false);
        LocalDateTime resumeAt = paused.getNextCheckAt();
        assertThat(service.checkDue(profile, resumeAt)).isEqualTo(1);
        assertThat(eventMapper.selectById(event.getId()).getLastCheckOutcome()).isEqualTo("NO_CHANGE");

        // 再次失败从 30 分钟退避重新开始
        failing.set(true);
        LocalDateTime nextDaily = eventMapper.selectById(event.getId()).getNextCheckAt();
        assertThat(service.checkDue(profile, nextDaily)).isEqualTo(1);
        AgentFollowEvent failedAgain = eventMapper.selectById(event.getId());
        assertThat(failedAgain.getLastCheckOutcome()).isEqualTo("FAILED");
        assertThat(failedAgain.getNextCheckAt()).isEqualTo(nextDaily.plusMinutes(30));
    }

    // ------------------------------------------------------------------
    // helpers
    // ------------------------------------------------------------------

    private Map<String, Object> followUpArgs(String horizon, String topic) {
        return Map.of("followUp", Map.of("needed", true, "horizon", horizon, "topic", topic));
    }

    private AgentToolbox.ToolOutcome searchOutcome(Map<String, Object> result) {
        return new AgentToolbox.ToolOutcome("NONE", null, "联网搜索", Map.of("count", 1, "results", List.of(result)));
    }

    @SafeVarargs
    private AgentToolbox.ToolOutcome searchOutcomeOf(Map<String, Object>... results) {
        return new AgentToolbox.ToolOutcome("NONE", null, "联网搜索",
                Map.of("count", results.length, "results", List.of(results)));
    }

    /** 同一进展的独立印证来源：不同可注册域名（press.example.org），满足双源发帖门槛。 */
    private static String mirrorOf(String url) {
        return url.replace("official.example.com", "press.example.org");
    }

    /** 双源检索结果：官方来源 + 独立域名转载印证（标题/摘要相同）。 */
    private AgentToolbox.ToolOutcome dualSearchOutcome(Map<String, Object> result) {
        Map<String, Object> mirror = new java.util.LinkedHashMap<>(result);
        mirror.put("url", mirrorOf(String.valueOf(result.get("url"))));
        return new AgentToolbox.ToolOutcome("NONE", null, "联网搜索",
                Map.of("count", 2, "results", List.of(result, mirror)));
    }

    private Channel channel(String id) {
        Channel channel = new Channel();
        channel.setId(id);
        channel.setName("频道" + id);
        channel.setType("PUBLIC");
        channel.setVisibility("PUBLIC_VISIBLE");
        channel.setStatus("ACTIVE");
        return channel;
    }

    private void insertPost(String id, String channelId, String boardId, String authorId, String title,
                            String content, LocalDateTime createdAt) {
        Post post = new Post();
        post.setId(id);
        post.setChannelId(channelId);
        post.setBoardId(boardId);
        post.setAuthorId(authorId);
        post.setTitle(title);
        post.setContent(content);
        post.setContentFormat("PLAIN");
        post.setViewCount(0L);
        post.setLikeCount(0L);
        post.setCommentCount(0L);
        post.setShareCount(0L);
        post.setIsPinned(false);
        post.setIsEssence(false);
        post.setIsAiGenerated(true);
        post.setStatus("PUBLISHED");
        post.setCreatedAt(createdAt);
        post.setUpdatedAt(createdAt);
        post.setContentVersion(0);
        postMapper.insert(post);
    }

    private void softDelete(String postId) {
        db.execute("UPDATE posts SET status = 'DELETED', deleted_at = CURRENT_TIMESTAMP WHERE id = '" + postId + "'");
    }

    private int countPosts() {
        return db.transactions.execute(status -> postMapper.selectList(null).size());
    }

    private PostResponse postResponse(String id, String channelId, String boardId, String authorId, String title,
                                      String content) {
        return new PostResponse(id, channelId, "测试频道", null, boardId, "板块", authorId, "测试代理", null,
                title, content, "PLAIN", null, List.of(), 0, 0, 0, 0, 0, false, false, false, "PUBLISHED",
                Instant.now(), null, true, true, null, 0, List.of(), List.of(), null, null, false);
    }

    private static List<String> ddl() {
        return List.of(
                "CREATE TABLE users (id VARCHAR(26) PRIMARY KEY)",
                """
                CREATE TABLE channels (
                  id VARCHAR(26) PRIMARY KEY, name VARCHAR(100), type VARCHAR(16),
                  visibility VARCHAR(32), status VARCHAR(16), deleted_at TIMESTAMP(3))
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
                CREATE TABLE agent_runs (
                  id VARCHAR(26) PRIMARY KEY, agent_id VARCHAR(26), started_at TIMESTAMP(3),
                  finished_at TIMESTAMP(3), plan_json VARCHAR(200000), tool_calls_json VARCHAR(200000),
                  output_type VARCHAR(16), output_id VARCHAR(26), status VARCHAR(16),
                  error VARCHAR(500), tokens_in INT, tokens_out INT,
                  model_config_id VARCHAR(26), model VARCHAR(128))
                """,
                """
                CREATE TABLE agent_follow_events (
                  id VARCHAR(26) PRIMARY KEY, agent_id VARCHAR(26) NOT NULL,
                  channel_id VARCHAR(26) NOT NULL, board_id VARCHAR(26) NOT NULL,
                  root_post_id VARCHAR(26) NOT NULL UNIQUE, title VARCHAR(200) NOT NULL,
                  search_topic VARCHAR(160) NOT NULL, horizon VARCHAR(16) NOT NULL,
                  status VARCHAR(16) NOT NULL, expires_at TIMESTAMP(3) NOT NULL,
                  next_check_at TIMESTAMP(3), last_checked_at TIMESTAMP(3),
                  last_check_outcome VARCHAR(24), last_check_error VARCHAR(500),
                  check_state VARCHAR(16) NOT NULL DEFAULT 'IDLE', check_token VARCHAR(26),
                  check_claimed_at TIMESTAMP(3), progress_count INT NOT NULL DEFAULT 0,
                  last_progress_at TIMESTAMP(3), last_follow_post_id VARCHAR(26),
                  last_progress_fingerprint VARCHAR(64), created_at TIMESTAMP(3) NOT NULL,
                  updated_at TIMESTAMP(3) NOT NULL)
                """,
                """
                CREATE TABLE agent_follow_sources (
                  id VARCHAR(26) PRIMARY KEY, event_id VARCHAR(26) NOT NULL,
                  url VARCHAR(1024) NOT NULL, url_hash VARCHAR(64) NOT NULL,
                  title VARCHAR(500), publisher VARCHAR(200), snippet_hash VARCHAR(64),
                  first_seen_at TIMESTAMP(3) NOT NULL, last_seen_at TIMESTAMP(3) NOT NULL,
                  last_used_at TIMESTAMP(3), used_count INT NOT NULL DEFAULT 0,
                  UNIQUE (event_id, url_hash),
                  FOREIGN KEY (event_id) REFERENCES agent_follow_events (id) ON DELETE CASCADE)
                """,
                """
                CREATE TABLE agent_follow_checks (
                  id VARCHAR(26) PRIMARY KEY, event_id VARCHAR(26) NOT NULL,
                  agent_id VARCHAR(26) NOT NULL, check_token VARCHAR(26),
                  checked_at TIMESTAMP(3) NOT NULL, local_date DATE NOT NULL,
                  outcome VARCHAR(24) NOT NULL, follow_post_id VARCHAR(26),
                  summary VARCHAR(500), error VARCHAR(500),
                  tokens_in INT NOT NULL DEFAULT 0, tokens_out INT NOT NULL DEFAULT 0,
                  created_at TIMESTAMP(3) NOT NULL,
                  FOREIGN KEY (event_id) REFERENCES agent_follow_events (id) ON DELETE CASCADE)
                """,
                """
                CREATE TABLE agent_follow_event_posts (
                  id VARCHAR(26) PRIMARY KEY, event_id VARCHAR(26) NOT NULL,
                  post_id VARCHAR(26) NOT NULL UNIQUE, kind VARCHAR(16) NOT NULL,
                  created_at TIMESTAMP(3) NOT NULL,
                  FOREIGN KEY (event_id) REFERENCES agent_follow_events (id) ON DELETE CASCADE)
                """,
                """
                CREATE TABLE agent_follow_post_updates (
                  id VARCHAR(26) PRIMARY KEY, event_id VARCHAR(26) NOT NULL,
                  target_post_id VARCHAR(26) NOT NULL, follow_post_id VARCHAR(26) NOT NULL,
                  kind VARCHAR(16) NOT NULL, summary VARCHAR(500),
                  created_at TIMESTAMP(3) NOT NULL,
                  UNIQUE (target_post_id, follow_post_id),
                  FOREIGN KEY (event_id) REFERENCES agent_follow_events (id) ON DELETE CASCADE)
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
                  referenced_post_id VARCHAR(26) NOT NULL, created_at TIMESTAMP(3) NOT NULL,
                  UNIQUE (post_id, referenced_post_id))
                """);
    }
}
