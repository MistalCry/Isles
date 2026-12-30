package com.isles.agent.follow;

import com.isles.agent.entity.AgentProfile;
import com.isles.agent.entity.AgentRun;
import com.isles.agent.follow.dto.AgentFollowDtos;
import com.isles.agent.follow.entity.AgentFollowCheck;
import com.isles.agent.follow.entity.AgentFollowEvent;
import com.isles.agent.follow.entity.AgentFollowEventPost;
import com.isles.agent.follow.entity.AgentFollowPostUpdate;
import com.isles.agent.follow.entity.AgentFollowSource;
import com.isles.agent.follow.mapper.AgentFollowCheckMapper;
import com.isles.agent.follow.mapper.AgentFollowEventMapper;
import com.isles.agent.follow.mapper.AgentFollowEventPostMapper;
import com.isles.agent.follow.mapper.AgentFollowPostUpdateMapper;
import com.isles.agent.follow.mapper.AgentFollowSourceMapper;
import com.isles.agent.mapper.AgentRunMapper;
import com.isles.agent.service.AgentActiveHours;
import com.isles.agent.service.AgentGuard;
import com.isles.agent.service.AgentModelService;
import com.isles.agent.service.AgentPlanner;
import com.isles.agent.tool.AgentToolbox;
import com.isles.ai.entity.AiModelConfig;
import com.isles.channel.entity.Channel;
import com.isles.channel.mapper.ChannelMapper;
import com.isles.channel.service.ChannelAccessService;
import com.isles.channel.service.ChannelPermissions;
import com.isles.common.error.AppException;
import com.isles.common.error.ErrorCode;
import com.isles.common.id.UlidGenerator;
import com.isles.common.json.JsonSupport;
import com.isles.common.time.ClockTimes;
import com.isles.post.dto.CreatePostRequest;
import com.isles.post.dto.PostResponse;
import com.isles.post.entity.Post;
import com.isles.post.mapper.PostMapper;
import com.isles.post.service.PostService;
import com.isles.platform.setting.PlatformSettingService;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionOperations;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * AI 用户事件跟进（V22）。
 *
 * <p>生命周期：
 * <ol>
 *   <li><b>发帖时</b>：{@link #registerFromPost} 根据模型判断与研究证据创建事件，普通追踪 7 天、
 *       长线 14 天，均从首帖创建时间算；到期时间与下次检查时间落库。</li>
 *   <li><b>每日检查</b>：{@link #checkDue} 由 {@code AgentRuntime.tick()} 调用，只在 AI 时区的活跃窗口内、
 *       且 {@code next_check_at <= now} 时执行；复用现有联网检索/配额、模型预算与发帖审核路径。</li>
 *   <li><b>可信进展</b>：只有本次检索素材中至少两个独立可靠来源印证（不同可注册域名）、相对既有来源是新的实质进展，且模型给出
 *       PROGRESS/TERMINAL 时才发一篇跟进帖；跟进帖不新建任务。</li>
 *   <li><b>旧帖回填</b>：逐一编辑同一事件下的旧帖（首帖 + 历次跟进帖），保留原文与人工编辑，
 *       追加「进展/结果」块并引用新跟进帖；已删除旧帖跳过。</li>
 *   <li><b>停止/到期</b>：终局停止；{@link #expireDue} 在每次调度 tick 无条件清理到期任务，
 *       不依赖 AI 当天是否上线或处于活跃时段。</li>
 * </ol>
 *
 * <p>并发/重试：事件行原子抢占（check_token），发布跟进帖与回填旧帖在同一数据库事务内完成，
 * 并受 {@code (target_post_id, follow_post_id)} 唯一键与事件级进展指纹保护，重试不会重复发帖或重复回填。
 */
@Service
@RequiredArgsConstructor
public class AgentFollowUpService {

    private static final Logger log = LoggerFactory.getLogger(AgentFollowUpService.class);

    private static final int MAX_DUE_PER_AGENT = 5;
    private static final int STALE_LOCK_MINUTES = 15;
    /** 连续失败退避间隔（分钟）：30min → 1h → 2h → 4h → 8h 封顶。 */
    private static final int[] RETRY_BACKOFF_MINUTES = {30, 60, 120, 240, 480};
    /** 连续失败达到此次数后暂停重试到次日活跃窗口，避免持续烧 token。 */
    private static final int MAX_CONSECUTIVE_FAILURES = 8;
    private static final int MAX_CREATE_SOURCES = 5;
    private static final int MAX_FETCH_PAGES = 2;
    private static final int MAX_MATERIAL_SOURCES = 6;
    private static final int MAX_TITLE = 200;
    private static final int MAX_CONTENT = 100_000;
    private static final int MAX_SUMMARY = 500;
    private static final int MAX_UPDATE_SUMMARY = 300;

    private final AgentFollowEventMapper eventMapper;
    private final AgentFollowSourceMapper sourceMapper;
    private final AgentFollowCheckMapper checkMapper;
    private final AgentFollowEventPostMapper eventPostMapper;
    private final AgentFollowPostUpdateMapper postUpdateMapper;
    private final PostMapper postMapper;
    private final PostService postService;
    private final ChannelMapper channelMapper;
    private final ChannelAccessService accessService;
    private final AgentPlanner planner;
    private final AgentToolbox toolbox;
    private final AgentGuard guard;
    private final AgentModelService modelService;
    private final AgentRunMapper runMapper;
    private final JsonSupport jsonSupport;
    private final PlatformSettingService settingService;
    private final TransactionOperations transactions;

    /** 跟进检查线程池：模型/检索耗时操作不占用调度 tick 心跳线程。 */
    private final ExecutorService followUpExecutor = Executors.newFixedThreadPool(2, runnable -> {
        Thread thread = new Thread(runnable, "agent-follow-up");
        thread.setDaemon(true);
        return thread;
    });
    /** 同一代理同一时刻只排一个异步检查任务，避免慢模型导致任务堆积。 */
    private final Set<String> inFlightAgents = ConcurrentHashMap.newKeySet();

    @PreDestroy
    public void shutdown() {
        followUpExecutor.shutdownNow();
    }

    /** 发帖时可信研究证据（来自本轮 web_search 结构化结果）。 */
    public record EvidenceSource(String url, String title, String snippet) {
    }

    private record FinalizeResult(boolean aborted, boolean alreadyPosted, boolean cancelled, String followPostId) {
        static FinalizeResult ofAborted() {
            return new FinalizeResult(true, false, false, null);
        }

        static FinalizeResult ofAlready() {
            return new FinalizeResult(false, true, false, null);
        }

        static FinalizeResult ofCancelled() {
            return new FinalizeResult(false, false, true, null);
        }

        static FinalizeResult ofPosted(String id) {
            return new FinalizeResult(false, false, false, id);
        }
    }

    /** 失败重试排期：下次检查时间、本次连续失败次数、是否已达上限暂停到次日。 */
    private record RetryPlan(LocalDateTime at, int consecutiveFailures, boolean pausedUntilNextDay) {

        String errorSuffix() {
            return pausedUntilNextDay
                    ? "（连续失败 " + consecutiveFailures + " 次，已暂停重试至次日活跃窗口）" : "";
        }
    }

    // ------------------------------------------------------------------
    // 到期清理（不依赖 AI 上线/活跃窗口）
    // ------------------------------------------------------------------

    /**
     * 删除所有到期跟进任务（子表级联删除）。由调度 tick 无条件调用。
     */
    public int expireDue(LocalDateTime now) {
        LocalDateTime staleBefore = now.minusMinutes(STALE_LOCK_MINUTES);
        int deleted = eventMapper.deleteExpired(now, staleBefore);
        if (deleted > 0) {
            log.info("AI 事件跟进：到期清理 {} 个任务", deleted);
        }
        return deleted;
    }

    /** 事件跟进总开关（配置中心可停用）；读取失败按停用处理，避免误发。 */
    public boolean followUpEnabled() {
        try {
            return settingService.getBoolean("agent.followUp.enabled");
        } catch (RuntimeException ex) {
            log.warn("AI 事件跟进：读取开关失败，按停用处理 reason={}", brief(ex));
            return false;
        }
    }

    /**
     * 管理端只读视图：返回某代理的全部追踪任务（含来源、关联帖与最近检查记录）。
     */
    public List<AgentFollowDtos.TaskView> listForAgent(String agentId) {
        List<AgentFollowEvent> events = eventMapper.selectByAgent(agentId);
        List<AgentFollowDtos.TaskView> views = new ArrayList<>(events.size());
        for (AgentFollowEvent event : events) {
            List<AgentFollowDtos.SourceView> sources = sourceMapper.selectByEventId(event.getId()).stream()
                    .map(source -> new AgentFollowDtos.SourceView(source.getUrl(), source.getTitle(),
                            source.getPublisher(), ClockTimes.toInstant(source.getFirstSeenAt()),
                            ClockTimes.toInstant(source.getLastSeenAt()),
                            ClockTimes.toInstant(source.getLastUsedAt()),
                            source.getUsedCount() == null ? 0 : source.getUsedCount()))
                    .toList();
            List<AgentFollowDtos.PostLinkView> posts = eventPostMapper.selectByEventId(event.getId()).stream()
                    .map(link -> new AgentFollowDtos.PostLinkView(link.getPostId(), link.getKind(),
                            ClockTimes.toInstant(link.getCreatedAt())))
                    .toList();
            List<AgentFollowDtos.CheckView> checks = checkMapper.selectRecent(event.getId(), 20).stream()
                    .map(check -> new AgentFollowDtos.CheckView(check.getId(),
                            ClockTimes.toInstant(check.getCheckedAt()),
                            check.getLocalDate() == null ? null : check.getLocalDate().toString(),
                            check.getOutcome(), check.getFollowPostId(), check.getSummary(), check.getError(),
                            check.getTokensIn() == null ? 0 : check.getTokensIn(),
                            check.getTokensOut() == null ? 0 : check.getTokensOut()))
                    .toList();
            views.add(new AgentFollowDtos.TaskView(event.getId(), event.getAgentId(), event.getChannelId(),
                    event.getBoardId(), event.getRootPostId(), event.getTitle(), event.getSearchTopic(),
                    event.getHorizon(), event.getStatus(), ClockTimes.toInstant(event.getExpiresAt()),
                    ClockTimes.toInstant(event.getNextCheckAt()), ClockTimes.toInstant(event.getLastCheckedAt()),
                    event.getLastCheckOutcome(), event.getLastCheckError(),
                    event.getProgressCount() == null ? 0 : event.getProgressCount(),
                    ClockTimes.toInstant(event.getLastProgressAt()), event.getLastFollowPostId(),
                    sources, posts, checks));
        }
        return views;
    }

    // ------------------------------------------------------------------
    // 发帖时创建事件
    // ------------------------------------------------------------------

    /**
     * 发帖成功后调用：按模型判断与可信研究证据决定是否创建跟进任务。
     *
     * @return 新建或已存在的事件；无需跟进/缺少可信来源时返回 null
     */
    public AgentFollowEvent registerFromPost(AgentProfile profile, String postId, Map<String, Object> args,
                                             List<EvidenceSource> researchSources, LocalDateTime now) {
        if (!followUpEnabled()) {
            return null;
        }
        if (profile == null || profile.getUserId() == null || postId == null || args == null) {
            return null;
        }
        Object raw = args.get("followUp");
        if (!(raw instanceof Map<?, ?> followUp)) {
            return null;
        }
        if (!truthy(followUp.get("needed"))) {
            return null;
        }
        Post post = postMapper.selectById(postId);
        if (post == null || post.getDeletedAt() != null
                || !Post.Status.PUBLISHED.name().equals(post.getStatus())
                || !profile.getUserId().equals(post.getAuthorId())) {
            return null;
        }
        Channel channel = channelMapper.selectById(post.getChannelId());
        if (channel == null || channel.getDeletedAt() != null
                || !Channel.Status.ACTIVE.name().equals(channel.getStatus())
                || !accessService.isPubliclyVisible(channel)) {
            // 只有公开可见频道的事件才允许进入外部检索/跟进流程
            log.debug("AI 事件跟进：非公开可见频道不创建任务 agentId={} postId={}", profile.getUserId(), postId);
            return null;
        }
        AgentFollowEvent existing = eventMapper.selectByRootPostId(postId);
        if (existing != null) {
            return existing;
        }
        List<FollowUpSourcePolicy.Candidate> sources = normalizeCreateSources(researchSources);
        if (sources.isEmpty()) {
            log.debug("AI 事件跟进：缺少可信研究来源，不创建任务 agentId={} postId={}", profile.getUserId(), postId);
            return null;
        }
        String topic = FollowUpSourcePolicy.sanitizeTopic(text(followUp.get("topic")));
        if (topic.isBlank()) {
            topic = FollowUpSourcePolicy.sanitizeTopic(post.getTitle());
        }
        if (topic.isBlank()) {
            topic = FollowUpSourcePolicy.sanitizeTopic(plainText(post.getContent()));
        }
        if (topic.isBlank()) {
            return null;
        }
        AgentFollowEvent.Horizon horizon = AgentFollowEvent.Horizon.parse(text(followUp.get("horizon")));
        LocalDateTime createdAt = now == null ? ClockTimes.nowUtc() : now;
        LocalDateTime baseTime = post.getCreatedAt() == null ? createdAt : post.getCreatedAt();
        LocalDateTime expiresAt = baseTime.plusDays(horizon.days());
        LocalDateTime nextCheck = AgentActiveHours.nextDailyCheck(profile.getActiveHours(), profile.getTimezone(),
                baseTime);
        if (!nextCheck.isBefore(expiresAt)) {
            nextCheck = null;
        }
        AgentFollowEvent event = new AgentFollowEvent();
        event.setId(UlidGenerator.generate());
        event.setAgentId(profile.getUserId());
        event.setChannelId(post.getChannelId());
        event.setBoardId(post.getBoardId());
        event.setRootPostId(postId);
        event.setTitle(truncate(postTitle(post), MAX_TITLE));
        event.setSearchTopic(topic);
        event.setHorizon(horizon.name());
        event.setStatus(AgentFollowEvent.Status.TRACKING.name());
        event.setExpiresAt(expiresAt);
        event.setNextCheckAt(nextCheck);
        event.setCheckState(AgentFollowEvent.CheckState.IDLE.name());
        event.setProgressCount(0);
        event.setCreatedAt(createdAt);
        event.setUpdatedAt(createdAt);

        try {
            transactions.execute(status -> {
                eventMapper.insert(event);
                AgentFollowEventPost link = new AgentFollowEventPost();
                link.setId(UlidGenerator.generate());
                link.setEventId(event.getId());
                link.setPostId(postId);
                link.setKind(AgentFollowEventPost.Kind.ROOT.name());
                link.setCreatedAt(createdAt);
                eventPostMapper.insert(link);
                for (FollowUpSourcePolicy.Candidate source : sources) {
                    AgentFollowSource row = new AgentFollowSource();
                    row.setId(UlidGenerator.generate());
                    row.setEventId(event.getId());
                    row.setUrl(source.url());
                    row.setUrlHash(FollowUpSourcePolicy.sha256(source.url()));
                    row.setTitle(truncate(source.title(), 500));
                    row.setPublisher(FollowUpSourcePolicy.host(source.url()));
                    row.setSnippetHash(FollowUpSourcePolicy.hashCandidate(source));
                    row.setFirstSeenAt(createdAt);
                    row.setLastSeenAt(createdAt);
                    row.setUsedCount(0);
                    sourceMapper.insert(row);
                }
                return event;
            });
            log.info("AI 事件跟进：创建任务 agentId={} rootPostId={} horizon={} expiresAt={}",
                    profile.getUserId(), postId, horizon, expiresAt);
            return event;
        } catch (DuplicateKeyException ex) {
            return eventMapper.selectByRootPostId(postId);
        }
    }

    // ------------------------------------------------------------------
    // 每日检查
    // ------------------------------------------------------------------

    /**
     * 检查某代理到期的跟进任务；只在 AI 时区的活跃窗口内执行。
     *
     * @return 本次实际处理的任务数
     */
    public int checkDue(AgentProfile profile, LocalDateTime now) {
        if (!followUpEnabled()) {
            return 0;
        }
        if (profile == null || !AgentProfile.Status.ACTIVE.name().equals(profile.getStatus())) {
            return 0;
        }
        if (!AgentActiveHours.isActive(profile, now)) {
            return 0;
        }
        List<AgentFollowEvent> due = eventMapper.selectDueByAgent(profile.getUserId(), now, MAX_DUE_PER_AGENT);
        int processed = 0;
        for (AgentFollowEvent event : due) {
            try {
                checkEvent(profile, event, now);
                processed++;
            } catch (RuntimeException ex) {
                log.error("AI 事件跟进：检查异常 eventId={} agentId={}", event.getId(), profile.getUserId(), ex);
            }
        }
        return processed;
    }

    /**
     * 调度心跳入口：只做轻量判断并把跟进检查提交到后台线程池，模型/检索耗时不会阻塞 tick。
     *
     * @return 是否提交了后台任务
     */
    public boolean submitDue(AgentProfile profile, LocalDateTime now) {
        if (profile == null || profile.getUserId() == null
                || !AgentProfile.Status.ACTIVE.name().equals(profile.getStatus())) {
            return false;
        }
        if (!followUpEnabled() || !AgentActiveHours.isActive(profile, now)) {
            return false;
        }
        String agentId = profile.getUserId();
        if (!inFlightAgents.add(agentId)) {
            return false;
        }
        try {
            followUpExecutor.submit(() -> {
                try {
                    checkDue(profile, now);
                } catch (RuntimeException ex) {
                    log.error("AI 事件跟进：异步检查异常 agentId={}", agentId, ex);
                } finally {
                    inFlightAgents.remove(agentId);
                }
            });
            return true;
        } catch (RejectedExecutionException ex) {
            inFlightAgents.remove(agentId);
            log.warn("AI 事件跟进：后台线程池已满，跳过本次提交 agentId={}", agentId);
            return false;
        }
    }

    private void checkEvent(AgentProfile profile, AgentFollowEvent event, LocalDateTime now) {
        if (event == null || !profile.getUserId().equals(event.getAgentId())) {
            return;
        }
        if (!AgentFollowEvent.Status.TRACKING.name().equals(event.getStatus())
                || event.getExpiresAt() == null || !now.isBefore(event.getExpiresAt())) {
            return;
        }
        if (event.getNextCheckAt() == null || now.isBefore(event.getNextCheckAt())) {
            return;
        }
        if (!AgentActiveHours.isActive(profile, now)) {
            return;
        }
        Post root = postMapper.selectById(event.getRootPostId());
        if (!usableRoot(root, profile.getUserId())) {
            cancelEvent(profile, event, "首帖已删除或不可用", now);
            return;
        }
        Channel channel = channelMapper.selectById(event.getChannelId());
        if (channel == null || channel.getDeletedAt() != null
                || !Channel.Status.ACTIVE.name().equals(channel.getStatus())) {
            cancelEvent(profile, event, "频道已解散或不可用", now);
            return;
        }
        if (!accessService.isPubliclyVisible(channel)) {
            // 频道已转私密/仅成员可见：停止外部检索，也不使用原帖正文做站内回退
            cancelEvent(profile, event, "频道已非公开可见，停止外部检索", now);
            return;
        }
        try {
            accessService.requireInteractionPermission(event.getChannelId(), profile.getUserId(),
                    ChannelPermissions.POST_CREATE);
        } catch (AppException ex) {
            if (ex.getErrorCode() == ErrorCode.CHANNEL_NOT_FOUND || ex.getErrorCode() == ErrorCode.NOT_JOINED) {
                cancelEvent(profile, event, "代理已无频道发帖权限：" + ex.getMessage(), now);
            } else {
                recordWithoutClaim(profile, event, now, AgentFollowCheck.Outcome.SKIPPED,
                        "发帖权限暂时受限：" + ex.getMessage(), nextDaily(profile, event, now),
                        AgentRun.Status.GUARDED, 0, 0, null);
            }
            return;
        }

        String token = UlidGenerator.generate();
        LocalDateTime staleBefore = now.minusMinutes(STALE_LOCK_MINUTES);
        if (eventMapper.claim(event.getId(), token, now, staleBefore) == 0) {
            return; // 并发/已过期/未到期
        }
        String checkId = UlidGenerator.generate();
        LocalDate localDate = AgentActiveHours.localDate(profile.getTimezone(), now);

        AiModelConfig model = null;
        String modelNote = null;
        try {
            AgentModelService.Choice choice = modelService.resolve(profile.getModelConfigId());
            model = choice == null ? null : choice.config();
            modelNote = choice == null ? null : choice.note();
        } catch (RuntimeException ex) {
            model = null;
        }
        if (model == null) {
            finishWithoutPost(profile, event, token, checkId, now, localDate,
                    AgentFollowCheck.Outcome.SKIPPED, "未配置可用的 AI 模型", nextDaily(profile, event, now),
                    AgentRun.Status.SKIPPED, 0, 0, null, null);
            return;
        }
        AgentGuard.GuardResult runGuard = guard.checkRun();
        if (!runGuard.allowed()) {
            finishWithoutPost(profile, event, token, checkId, now, localDate,
                    AgentFollowCheck.Outcome.SKIPPED, runGuard.reason(), nextDaily(profile, event, now),
                    AgentRun.Status.SKIPPED, 0, 0, model, modelNote);
            return;
        }
        AgentGuard.GuardResult postGuard = guard.checkFollowUpPost(profile);
        if (!postGuard.allowed()) {
            finishWithoutPost(profile, event, token, checkId, now, localDate,
                    AgentFollowCheck.Outcome.SKIPPED, postGuard.reason(), nextDaily(profile, event, now),
                    AgentRun.Status.GUARDED, 0, 0, model, modelNote);
            return;
        }
        Set<String> tools = AgentToolbox.enabled(profile, jsonSupport);
        if (!tools.contains("web_search")) {
            finishWithoutPost(profile, event, token, checkId, now, localDate,
                    AgentFollowCheck.Outcome.UNVERIFIED, "未启用联网检索，无法查证新进展",
                    nextDaily(profile, event, now), AgentRun.Status.SKIPPED, 0, 0, model, modelNote);
            return;
        }
        boolean publicScope = accessService.isPubliclyVisible(channel);
        if (!publicChannelStillVisible(event)) {
            cancelEvent(profile, event, "频道已非公开可见，停止外部检索", now);
            return;
        }
        AgentToolbox.AgentContext context = new AgentToolbox.AgentContext(profile.getUserId(), profile,
                List.of(event.getChannelId()), tools, model, publicScope);

        List<FollowUpSourcePolicy.Candidate> candidates = new ArrayList<>();
        try {
            String query = event.getSearchTopic() + " 最新进展";
            AgentToolbox.ToolOutcome search = toolbox.execute("web_search",
                    Map.of("query", query, "freshness", "week", "limit", 5), context);
            candidates.addAll(candidatesFrom(search));
        } catch (RuntimeException ex) {
            RetryPlan retry = retryPlan(profile, event, now);
            finishWithoutPost(profile, event, token, checkId, now, localDate,
                    AgentFollowCheck.Outcome.FAILED, "检索失败：" + brief(ex) + retry.errorSuffix(), retry.at(),
                    AgentRun.Status.FAILED, 0, 0, model, modelNote);
            return;
        }
        if (candidates.isEmpty()) {
            finishWithoutPost(profile, event, token, checkId, now, localDate,
                    AgentFollowCheck.Outcome.NO_CHANGE, "未检索到新的外部来源", nextDaily(profile, event, now),
                    AgentRun.Status.SKIPPED, 0, 0, model, modelNote);
            return;
        }
        if (tools.contains("fetch_page")) {
            int fetched = 0;
            for (int i = 0; i < candidates.size() && fetched < MAX_FETCH_PAGES; i++) {
                if (!publicChannelStillVisible(event)) {
                    cancelEvent(profile, event, "频道已非公开可见，停止外部检索", now);
                    return;
                }
                FollowUpSourcePolicy.Candidate candidate = candidates.get(i);
                if (!FollowUpSourcePolicy.isReliable(candidate.url(), candidate.title(), candidate.snippet())) {
                    continue;
                }
                try {
                    AgentToolbox.ToolOutcome page = toolbox.execute("fetch_page",
                            Map.of("url", candidate.url()), context);
                    candidates.set(i, candidate.withPageText(truncate(page.summary(), 3000)));
                    fetched++;
                } catch (RuntimeException ex) {
                    log.debug("AI 事件跟进：抓取来源失败 url={} reason={}", candidate.url(), ex.getClass().getSimpleName());
                }
            }
        }

        List<AgentFollowSource> existingSources = sourceMapper.selectByEventId(event.getId());
        String eventBrief = buildEventBrief(event, root, channel);
        String existingBrief = buildExistingBrief(existingSources);
        String materials = buildMaterials(candidates);
        if (!publicChannelStillVisible(event)) {
            cancelEvent(profile, event, "频道已非公开可见，停止外部检索", now);
            return;
        }
        AgentPlanner.FollowUpDecision decision;
        try {
            decision = planner.followUp(model, profile, eventBrief, existingBrief, materials);
        } catch (RuntimeException ex) {
            RetryPlan retry = retryPlan(profile, event, now);
            finishWithoutPost(profile, event, token, checkId, now, localDate,
                    AgentFollowCheck.Outcome.FAILED, "模型调用失败：" + brief(ex) + retry.errorSuffix(), retry.at(),
                    AgentRun.Status.FAILED, 0, 0, model, modelNote);
            return;
        }
        int tokensIn = decision.tokensIn();
        int tokensOut = decision.tokensOut();
        String outcomeText = upper(decision.outcome());
        if (!Set.of("NO_CHANGE", "UNVERIFIED", "PROGRESS", "TERMINAL").contains(outcomeText)) {
            finishWithoutPost(profile, event, token, checkId, now, localDate,
                    AgentFollowCheck.Outcome.UNVERIFIED, "模型输出未知 outcome", nextDaily(profile, event, now),
                    AgentRun.Status.FAILED, tokensIn, tokensOut, model, modelNote);
            return;
        }
        if ("NO_CHANGE".equals(outcomeText) || "UNVERIFIED".equals(outcomeText)) {
            // 模型已确认无变化/无法核实：把本轮可靠来源记为「已观察」，避免第二天同一证据被误判为新进展
            persistObservedSources(event.getId(), candidates, now);
            finishWithoutPost(profile, event, token, checkId, now, localDate,
                    AgentFollowCheck.Outcome.valueOf(outcomeText), decision.summary(),
                    nextDaily(profile, event, now), AgentRun.Status.SKIPPED, tokensIn, tokensOut, model, modelNote);
            return;
        }

        Map<String, FollowUpSourcePolicy.Candidate> candidateByUrl = candidates.stream()
                .filter(candidate -> candidate.url() != null)
                .collect(Collectors.toMap(FollowUpSourcePolicy.Candidate::url, Function.identity(),
                        (left, right) -> left));
        List<FollowUpSourcePolicy.Candidate> cited = new ArrayList<>();
        for (String rawUrl : decision.sourceUrls()) {
            String normalized = FollowUpSourcePolicy.normalizeUrl(rawUrl);
            FollowUpSourcePolicy.Candidate candidate = normalized == null ? null : candidateByUrl.get(normalized);
            if (candidate == null || !FollowUpSourcePolicy.isReliable(candidate.url(), candidate.title(),
                    candidate.snippet())) {
                continue;
            }
            if (!cited.contains(candidate)) {
                cited.add(candidate);
            }
        }
        // 发布时间早于首帖的旧文不能证明新进展：不计入新证据，也不参与双源印证
        cited.removeIf(candidate -> FollowUpSourcePolicy.isStaleEvidence(candidate, root.getCreatedAt()));
        if (cited.isEmpty()) {
            finishWithoutPost(profile, event, token, checkId, now, localDate,
                    AgentFollowCheck.Outcome.UNVERIFIED, "未引用本次检索到的可靠来源",
                    nextDaily(profile, event, now), AgentRun.Status.FAILED, tokensIn, tokensOut, model, modelNote);
            return;
        }
        // 进展/终局发帖须有至少两个独立来源印证（不同可注册域名，子域名算同一来源），
        // 且都通过可靠判定并被模型引用；单来源按 UNVERIFIED 处理，不发帖
        if (FollowUpSourcePolicy.independentDomainCount(cited) < 2) {
            finishWithoutPost(profile, event, token, checkId, now, localDate,
                    AgentFollowCheck.Outcome.UNVERIFIED, "进展证据不足两个独立来源，未发帖",
                    nextDaily(profile, event, now), AgentRun.Status.FAILED, tokensIn, tokensOut, model, modelNote);
            return;
        }
        Map<String, AgentFollowSource> existingByUrlHash = existingSources.stream()
                .collect(Collectors.toMap(AgentFollowSource::getUrlHash, Function.identity(), (left, right) -> left));
        boolean newEvidence = false;
        for (FollowUpSourcePolicy.Candidate candidate : cited) {
            String urlHash = FollowUpSourcePolicy.sha256(candidate.url());
            AgentFollowSource previous = existingByUrlHash.get(urlHash);
            if (previous == null
                    || !FollowUpSourcePolicy.hashCandidate(candidate).equals(previous.getSnippetHash())) {
                newEvidence = true;
                break;
            }
        }
        if (!newEvidence) {
            finishWithoutPost(profile, event, token, checkId, now, localDate,
                    AgentFollowCheck.Outcome.NO_CHANGE, "来源与既有证据相同，无新的实质进展",
                    nextDaily(profile, event, now), AgentRun.Status.SKIPPED, tokensIn, tokensOut, model, modelNote);
            return;
        }

        String effectiveOutcome = outcomeText;
        if ("TERMINAL".equals(effectiveOutcome) && cited.stream().noneMatch(candidate ->
                FollowUpSourcePolicy.isConclusive(candidate.title(), candidate.snippet(), candidate.pageText()))) {
            // 证据只够支撑中间进展：降级为 PROGRESS，继续追踪，避免把中间态写成结局
            effectiveOutcome = "PROGRESS";
        }
        String content = decision.content() == null ? "" : decision.content().trim();
        if (content.isBlank() || content.length() > MAX_CONTENT) {
            finishWithoutPost(profile, event, token, checkId, now, localDate,
                    AgentFollowCheck.Outcome.UNVERIFIED, "跟进正文为空或过长", nextDaily(profile, event, now),
                    AgentRun.Status.FAILED, tokensIn, tokensOut, model, modelNote);
            return;
        }
        String title = composeTitle(decision.title(), root.getTitle(), effectiveOutcome);
        String finalContent = appendSources(content, cited);
        if (finalContent.length() > MAX_CONTENT) {
            finishWithoutPost(profile, event, token, checkId, now, localDate,
                    AgentFollowCheck.Outcome.UNVERIFIED, "跟进正文超过长度限制", nextDaily(profile, event, now),
                    AgentRun.Status.FAILED, tokensIn, tokensOut, model, modelNote);
            return;
        }
        List<String> citedUrls = cited.stream().map(FollowUpSourcePolicy.Candidate::url).toList();
        String fingerprint = FollowUpSourcePolicy.fingerprint(effectiveOutcome, finalContent, citedUrls);
        if (fingerprint.equals(event.getLastProgressFingerprint())) {
            finishWithoutPost(profile, event, token, checkId, now, localDate,
                    AgentFollowCheck.Outcome.NO_CHANGE, "与上一次进展内容相同", nextDaily(profile, event, now),
                    AgentRun.Status.SKIPPED, tokensIn, tokensOut, model, modelNote);
            return;
        }
        String summary = decision.summary() == null || decision.summary().isBlank()
                ? truncate(content, 200) : truncate(decision.summary().trim(), MAX_SUMMARY);
        String finalOutcome = effectiveOutcome;
        AiModelConfig finalModel = model;
        String finalModelNote = modelNote;
        FinalizeResult result;
        try {
            result = transactions.execute(status -> finalizePost(profile, event, token, checkId, now, localDate,
                    finalOutcome, title, finalContent, cited, summary, fingerprint, tokensIn, tokensOut,
                    finalModel, finalModelNote));
        } catch (RuntimeException ex) {
            log.warn("AI 事件跟进：发布/回填失败，已回滚 eventId={} reason={}", event.getId(), brief(ex));
            RetryPlan retry = retryPlan(profile, event, now);
            finishWithoutPost(profile, event, token, checkId, now, localDate,
                    AgentFollowCheck.Outcome.FAILED, "发布跟进帖失败：" + brief(ex) + retry.errorSuffix(), retry.at(),
                    AgentRun.Status.FAILED, tokensIn, tokensOut, model, modelNote);
            return;
        }
        if (result == null || result.aborted()) {
            return;
        }
        if (result.cancelled()) {
            return;
        }
        if (result.alreadyPosted()) {
            return;
        }
        log.info("AI 事件跟进：已发布跟进帖 eventId={} followPostId={} outcome={}",
                event.getId(), result.followPostId(), finalOutcome);
    }

    /**
     * 在同一事务内完成：锁事件 → 创建跟进帖 → 记录来源/关联帖 → 逐篇回填旧帖 → 更新任务状态。
     * 任一步失败整体回滚，重试时不会留下半成品或重复帖。
     */
    private FinalizeResult finalizePost(AgentProfile profile, AgentFollowEvent event, String token, String checkId,
                                        LocalDateTime now, LocalDate localDate, String outcome, String title,
                                        String content, List<FollowUpSourcePolicy.Candidate> cited, String summary,
                                        String fingerprint, int tokensIn, int tokensOut, AiModelConfig model,
                                        String modelNote) {
        AgentFollowEvent locked = eventMapper.selectForUpdate(event.getId());
        if (locked == null
                || !AgentFollowEvent.Status.TRACKING.name().equals(locked.getStatus())
                || locked.getExpiresAt() == null || !now.isBefore(locked.getExpiresAt())
                || !token.equals(locked.getCheckToken())) {
            return FinalizeResult.ofAborted();
        }
        if (fingerprint.equals(locked.getLastProgressFingerprint())) {
            return FinalizeResult.ofAlready();
        }
        Post root = postMapper.selectByIdForUpdate(locked.getRootPostId());
        if (!usableRoot(root, profile.getUserId())) {
            eventMapper.cancel(locked.getId(), "首帖已删除或不可用", now);
            insertCheck(checkId, locked.getId(), profile.getUserId(), token, now, localDate,
                    AgentFollowCheck.Outcome.CANCELLED.name(), null, "首帖已删除或不可用", null, 0, 0);
            insertRun(checkId, profile, now, AgentRun.Status.SKIPPED, AgentRun.OutputType.NONE, null,
                    "首帖已删除或不可用", null, null, 0, 0, model, modelNote);
            return FinalizeResult.ofCancelled();
        }
        Channel channel = channelMapper.selectById(locked.getChannelId());
        if (channel == null || channel.getDeletedAt() != null
                || !Channel.Status.ACTIVE.name().equals(channel.getStatus())
                || !accessService.isPubliclyVisible(channel)) {
            eventMapper.cancel(locked.getId(), "频道已非公开可见，停止外部检索", now);
            insertCheck(checkId, locked.getId(), profile.getUserId(), token, now, localDate,
                    AgentFollowCheck.Outcome.CANCELLED.name(), null, "频道已非公开可见，停止外部检索", null, 0, 0);
            insertRun(checkId, profile, now, AgentRun.Status.SKIPPED, AgentRun.OutputType.NONE, null,
                    "频道已非公开可见，停止外部检索", null, null, 0, 0, model, modelNote);
            return FinalizeResult.ofCancelled();
        }
        CreatePostRequest request = new CreatePostRequest(locked.getBoardId(), title, content,
                Post.ContentFormat.PLAIN.name(), null, List.of(), List.of(locked.getRootPostId()));
        PostResponse follow = postService.createPost(locked.getChannelId(), request, profile.getUserId());
        if (follow == null || follow.id() == null) {
            throw new AppException(ErrorCode.INTERNAL_ERROR, "跟进帖创建失败");
        }
        String followId = follow.id();
        AgentFollowEventPost link = new AgentFollowEventPost();
        link.setId(UlidGenerator.generate());
        link.setEventId(locked.getId());
        link.setPostId(followId);
        link.setKind(AgentFollowEventPost.Kind.FOLLOW_UP.name());
        link.setCreatedAt(now);
        eventPostMapper.insert(link);
        persistCitedSources(locked.getId(), cited, now);

        List<AgentFollowEventPost> related = eventPostMapper.selectByEventId(locked.getId());
        String block = buildUpdateBlock(outcome, summary, title, now, profile.getTimezone());
        for (AgentFollowEventPost old : related) {
            if (followId.equals(old.getPostId())) {
                continue;
            }
            if (postUpdateMapper.selectByPair(old.getPostId(), followId) != null) {
                continue;
            }
            boolean edited = postService.appendFollowUpUpdate(old.getPostId(), profile.getUserId(), block,
                    followId, now);
            if (edited) {
                AgentFollowPostUpdate update = new AgentFollowPostUpdate();
                update.setId(UlidGenerator.generate());
                update.setEventId(locked.getId());
                update.setTargetPostId(old.getPostId());
                update.setFollowPostId(followId);
                update.setKind(outcome);
                update.setSummary(truncate(summary, MAX_SUMMARY));
                update.setCreatedAt(now);
                postUpdateMapper.insert(update);
            }
        }
        String nextStatus = "TERMINAL".equals(outcome)
                ? AgentFollowEvent.Status.COMPLETED.name() : AgentFollowEvent.Status.TRACKING.name();
        LocalDateTime nextCheck = "TERMINAL".equals(outcome) ? null : nextDaily(profile, locked, now);
        int updated = eventMapper.markProgress(locked.getId(), token, nextStatus, nextCheck, now, outcome,
                followId, fingerprint, now);
        if (updated == 0) {
            throw new AppException(ErrorCode.CONFLICT, "事件状态已变化");
        }
        insertCheck(checkId, locked.getId(), profile.getUserId(), token, now, localDate, outcome, followId,
                summary, null, tokensIn, tokensOut);
        insertRun(checkId, profile, now, AgentRun.Status.SUCCESS, AgentRun.OutputType.POST, followId, null,
                traceJson(outcome, summary, cited), summary, tokensIn, tokensOut, model, modelNote);
        return FinalizeResult.ofPosted(followId);
    }

    private void persistCitedSources(String eventId, List<FollowUpSourcePolicy.Candidate> cited, LocalDateTime now) {
        for (FollowUpSourcePolicy.Candidate candidate : cited) {
            String urlHash = FollowUpSourcePolicy.sha256(candidate.url());
            AgentFollowSource existing = sourceMapper.selectByEventAndUrlHash(eventId, urlHash);
            String snippetHash = FollowUpSourcePolicy.hashCandidate(candidate);
            if (existing == null) {
                AgentFollowSource row = new AgentFollowSource();
                row.setId(UlidGenerator.generate());
                row.setEventId(eventId);
                row.setUrl(candidate.url());
                row.setUrlHash(urlHash);
                row.setTitle(truncate(candidate.title(), 500));
                row.setPublisher(FollowUpSourcePolicy.host(candidate.url()));
                row.setSnippetHash(snippetHash);
                row.setFirstSeenAt(now);
                row.setLastSeenAt(now);
                row.setLastUsedAt(now);
                row.setUsedCount(1);
                sourceMapper.insert(row);
            } else {
                existing.setTitle(truncate(candidate.title(), 500));
                existing.setPublisher(FollowUpSourcePolicy.host(candidate.url()));
                existing.setSnippetHash(snippetHash);
                existing.setLastSeenAt(now);
                existing.setLastUsedAt(now);
                existing.setUsedCount((existing.getUsedCount() == null ? 0 : existing.getUsedCount()) + 1);
                sourceMapper.updateById(existing);
            }
        }
    }

    /**
     * 记录本轮观察到的可靠来源（不增加 used_count）：无变化/未发帖时也要持久化，
     * 否则同一来源第二天会被误判成「新证据」。
     */
    private void persistObservedSources(String eventId, List<FollowUpSourcePolicy.Candidate> candidates,
                                        LocalDateTime now) {
        for (FollowUpSourcePolicy.Candidate candidate : candidates) {
            if (!FollowUpSourcePolicy.isReliable(candidate.url(), candidate.title(), candidate.snippet())) {
                continue;
            }
            try {
                String urlHash = FollowUpSourcePolicy.sha256(candidate.url());
                String snippetHash = FollowUpSourcePolicy.hashCandidate(candidate);
                AgentFollowSource existing = sourceMapper.selectByEventAndUrlHash(eventId, urlHash);
                if (existing == null) {
                    AgentFollowSource row = new AgentFollowSource();
                    row.setId(UlidGenerator.generate());
                    row.setEventId(eventId);
                    row.setUrl(candidate.url());
                    row.setUrlHash(urlHash);
                    row.setTitle(truncate(candidate.title(), 500));
                    row.setPublisher(FollowUpSourcePolicy.host(candidate.url()));
                    row.setSnippetHash(snippetHash);
                    row.setFirstSeenAt(now);
                    row.setLastSeenAt(now);
                    row.setUsedCount(0);
                    sourceMapper.insert(row);
                } else {
                    if (!snippetHash.equals(existing.getSnippetHash())) {
                        existing.setTitle(truncate(candidate.title(), 500));
                        existing.setSnippetHash(snippetHash);
                    }
                    existing.setPublisher(FollowUpSourcePolicy.host(candidate.url()));
                    existing.setLastSeenAt(now);
                    sourceMapper.updateById(existing);
                }
            } catch (RuntimeException ex) {
                log.warn("AI 事件跟进：记录观察来源失败 eventId={} reason={}", eventId, brief(ex));
            }
        }
    }

    // ------------------------------------------------------------------
    // 结果记录 / 辅助
    // ------------------------------------------------------------------

    private void finishWithoutPost(AgentProfile profile, AgentFollowEvent event, String token, String checkId,
                                   LocalDateTime now, LocalDate localDate, AgentFollowCheck.Outcome outcome,
                                   String error, LocalDateTime nextCheck, AgentRun.Status runStatus,
                                   int tokensIn, int tokensOut, AiModelConfig model, String modelNote) {
        LocalDateTime next = nextCheck;
        if (next != null && !next.isBefore(event.getExpiresAt())) {
            next = null;
        }
        String summary = outcome == AgentFollowCheck.Outcome.NO_CHANGE ? error : null;
        String errorText = outcome == AgentFollowCheck.Outcome.NO_CHANGE ? null : error;
        int updated = eventMapper.releaseAndSchedule(event.getId(), token, now, outcome.name(),
                truncate(errorText, MAX_SUMMARY), next, now);
        if (updated == 0) {
            return;
        }
        try {
            insertCheck(checkId, event.getId(), profile.getUserId(), token, now, localDate, outcome.name(),
                    null, summary, truncate(errorText, MAX_SUMMARY), tokensIn, tokensOut);
            insertRun(checkId, profile, now, runStatus, AgentRun.OutputType.NONE, null, errorText,
                    traceJson(outcome.name(), summary == null ? errorText : summary, List.of()), null,
                    tokensIn, tokensOut, model, modelNote);
        } catch (RuntimeException ex) {
            log.warn("AI 事件跟进：记录检查结果失败 eventId={} reason={}", event.getId(), brief(ex));
        }
    }

    private void recordWithoutClaim(AgentProfile profile, AgentFollowEvent event, LocalDateTime now,
                                    AgentFollowCheck.Outcome outcome, String error, LocalDateTime nextCheck,
                                    AgentRun.Status runStatus, int tokensIn, int tokensOut, AiModelConfig model) {
        LocalDateTime next = nextCheck;
        if (next != null && !next.isBefore(event.getExpiresAt())) {
            next = null;
        }
        try {
            int updated = eventMapper.scheduleWithoutClaim(event.getId(), now, outcome.name(),
                    truncate(error, MAX_SUMMARY), next, now);
            if (updated == 0) {
                return;
            }
            String checkId = UlidGenerator.generate();
            insertCheck(checkId, event.getId(), profile.getUserId(), null, now,
                    AgentActiveHours.localDate(profile.getTimezone(), now), outcome.name(), null, error,
                    truncate(error, MAX_SUMMARY), tokensIn, tokensOut);
            insertRun(checkId, profile, now, runStatus, AgentRun.OutputType.NONE, null, error,
                    traceJson(outcome.name(), error, List.of()), null, tokensIn, tokensOut, model, null);
        } catch (RuntimeException ex) {
            log.warn("AI 事件跟进：记录跳过状态失败 eventId={} reason={}", event.getId(), brief(ex));
        }
    }

    private void cancelEvent(AgentProfile profile, AgentFollowEvent event, String reason, LocalDateTime now) {
        int updated = eventMapper.cancel(event.getId(), truncate(reason, MAX_SUMMARY), now);
        if (updated == 0) {
            return;
        }
        try {
            String checkId = UlidGenerator.generate();
            insertCheck(checkId, event.getId(), profile.getUserId(), null, now,
                    AgentActiveHours.localDate(profile.getTimezone(), now),
                    AgentFollowCheck.Outcome.CANCELLED.name(), null, reason, truncate(reason, MAX_SUMMARY), 0, 0);
            insertRun(checkId, profile, now, AgentRun.Status.SKIPPED, AgentRun.OutputType.NONE, null, reason,
                    traceJson("CANCELLED", reason, List.of()), null, 0, 0, null, null);
        } catch (RuntimeException ex) {
            log.warn("AI 事件跟进：记录取消状态失败 eventId={} reason={}", event.getId(), brief(ex));
        }
    }

    private void insertCheck(String id, String eventId, String agentId, String token, LocalDateTime now,
                             LocalDate localDate, String outcome, String followPostId, String summary,
                             String error, int tokensIn, int tokensOut) {
        AgentFollowCheck check = new AgentFollowCheck();
        check.setId(id);
        check.setEventId(eventId);
        check.setAgentId(agentId);
        check.setCheckToken(token);
        check.setCheckedAt(now);
        check.setLocalDate(localDate);
        check.setOutcome(outcome);
        check.setFollowPostId(followPostId);
        check.setSummary(truncate(summary, MAX_SUMMARY));
        check.setError(truncate(error, MAX_SUMMARY));
        check.setTokensIn(tokensIn);
        check.setTokensOut(tokensOut);
        check.setCreatedAt(now);
        checkMapper.insert(check);
    }

    private void insertRun(String id, AgentProfile profile, LocalDateTime now, AgentRun.Status status,
                           AgentRun.OutputType outputType, String outputId, String error, String planJson,
                           String summary, int tokensIn, int tokensOut, AiModelConfig model, String modelNote) {
        AgentRun run = new AgentRun();
        run.setId(id);
        run.setAgentId(profile.getUserId());
        run.setStartedAt(now);
        run.setFinishedAt(now);
        run.setStatus(status.name());
        run.setOutputType(outputType.name());
        run.setOutputId(outputId);
        String message = error;
        if (modelNote != null && !modelNote.isBlank()) {
            message = message == null || message.isBlank() ? modelNote : message + "；" + modelNote;
        }
        run.setError(truncate(message, MAX_SUMMARY));
        run.setPlanJson(planJson);
        run.setToolCallsJson(planJson);
        run.setTokensIn(tokensIn);
        run.setTokensOut(tokensOut);
        if (model != null) {
            run.setModelConfigId(model.getId());
            run.setModel(model.getModel());
        }
        runMapper.insert(run);
    }

    private String traceJson(String outcome, String summary, List<FollowUpSourcePolicy.Candidate> cited) {
        Map<String, Object> trace = new LinkedHashMap<>();
        trace.put("kind", "FOLLOW_UP");
        trace.put("outcome", outcome);
        trace.put("summary", truncate(summary, MAX_SUMMARY));
        trace.put("sources", cited.stream().map(FollowUpSourcePolicy.Candidate::url).toList());
        return jsonSupport.toJson(trace);
    }

    private List<FollowUpSourcePolicy.Candidate> candidatesFrom(AgentToolbox.ToolOutcome outcome) {
        List<FollowUpSourcePolicy.Candidate> candidates = new ArrayList<>();
        if (outcome == null || outcome.data() == null) {
            return candidates;
        }
        Object results = outcome.data().get("results");
        if (!(results instanceof List<?> list)) {
            return candidates;
        }
        Set<String> seen = new LinkedHashSet<>();
        for (Object item : list) {
            if (!(item instanceof Map<?, ?> map)) {
                continue;
            }
            String normalized = FollowUpSourcePolicy.normalizeUrl(text(map.get("url")));
            if (normalized == null || !seen.add(normalized)) {
                continue;
            }
            String published = text(map.get("publishedDate"));
            if (published == null || published.isBlank()) {
                published = text(map.get("pubdate"));
            }
            if (published == null || published.isBlank()) {
                published = text(map.get("publishedAt"));
            }
            candidates.add(new FollowUpSourcePolicy.Candidate(normalized,
                    text(map.get("title")), text(map.get("snippet")), "", text(map.get("engine")), published));
            if (candidates.size() >= MAX_MATERIAL_SOURCES) {
                break;
            }
        }
        return candidates;
    }

    private List<FollowUpSourcePolicy.Candidate> normalizeCreateSources(List<EvidenceSource> sources) {
        List<FollowUpSourcePolicy.Candidate> result = new ArrayList<>();
        if (sources == null) {
            return result;
        }
        Set<String> seen = new LinkedHashSet<>();
        for (EvidenceSource source : sources) {
            if (source == null) {
                continue;
            }
            String normalized = FollowUpSourcePolicy.normalizeUrl(source.url());
            if (normalized == null || !seen.add(normalized)) {
                continue;
            }
            if (!FollowUpSourcePolicy.isReliable(normalized, source.title(), source.snippet())) {
                continue;
            }
            result.add(new FollowUpSourcePolicy.Candidate(normalized, source.title(), source.snippet(), "", ""));
            if (result.size() >= MAX_CREATE_SOURCES) {
                break;
            }
        }
        return result;
    }

    private String buildEventBrief(AgentFollowEvent event, Post root, Channel channel) {
        return "《" + postTitle(root) + "》 频道：" + (channel == null ? event.getChannelId() : channel.getName())
                + "；追踪周期：" + event.getHorizon() + "；到期：" + event.getExpiresAt()
                + "；已发布跟进帖：" + (event.getProgressCount() == null ? 0 : event.getProgressCount()) + " 次"
                + "；检索主题：" + event.getSearchTopic();
    }

    private String buildExistingBrief(List<AgentFollowSource> sources) {
        if (sources == null || sources.isEmpty()) {
            return "";
        }
        StringBuilder builder = new StringBuilder();
        int count = 0;
        for (AgentFollowSource source : sources) {
            if (count++ >= 10) {
                break;
            }
            builder.append("- ").append(nullSafe(source.getTitle())).append(" | ").append(source.getUrl())
                    .append(" | 已引用 ").append(source.getUsedCount() == null ? 0 : source.getUsedCount())
                    .append(" 次\n");
        }
        return builder.toString();
    }

    private String buildMaterials(List<FollowUpSourcePolicy.Candidate> candidates) {
        StringBuilder builder = new StringBuilder();
        int index = 1;
        for (FollowUpSourcePolicy.Candidate candidate : candidates) {
            if (index > MAX_MATERIAL_SOURCES) {
                break;
            }
            builder.append("素材 ").append(index++).append("：").append(nullSafe(candidate.title())).append('\n')
                    .append("URL：").append(candidate.url()).append('\n');
            if (candidate.engine() != null && !candidate.engine().isBlank()) {
                builder.append("引擎：").append(candidate.engine()).append('\n');
            }
            if (candidate.snippet() != null && !candidate.snippet().isBlank()) {
                builder.append("摘要：").append(truncate(candidate.snippet(), 300)).append('\n');
            }
            if (candidate.pageText() != null && !candidate.pageText().isBlank()) {
                builder.append("正文节选：").append(truncate(candidate.pageText(), 800)).append('\n');
            }
            builder.append('\n');
        }
        return builder.toString();
    }

    private String composeTitle(String rawTitle, String rootTitle, String outcome) {
        String title = rawTitle == null ? "" : rawTitle.trim();
        String root = rootTitle == null ? "" : rootTitle.trim();
        if (title.isBlank()) {
            title = ("TERMINAL".equals(outcome) ? "结果：" : "进展：") + (root.isBlank() ? "事件跟进" : root);
        }
        if ("TERMINAL".equals(outcome)) {
            if (!containsAny(title, "结果", "终", "确认", "完成", "宣布", "生效")) {
                title = "结果｜" + title;
            }
        } else if (!containsAny(title, "进展", "更新", "最新")) {
            title = "进展｜" + title;
        }
        return truncate(title, MAX_TITLE);
    }

    private String appendSources(String content, List<FollowUpSourcePolicy.Candidate> cited) {
        StringBuilder builder = new StringBuilder(content.trim());
        builder.append("\n\n来源：");
        for (FollowUpSourcePolicy.Candidate candidate : cited) {
            String label = candidate.title() == null || candidate.title().isBlank()
                    ? FollowUpSourcePolicy.host(candidate.url()) : candidate.title().trim();
            builder.append("\n- ").append(truncate(label, 120)).append("：").append(candidate.url());
        }
        return builder.toString();
    }

    private String buildUpdateBlock(String outcome, String summary, String followTitle, LocalDateTime now,
                                    String timezone) {
        String label = "TERMINAL".equals(outcome) ? "结果" : "进展";
        String date = AgentActiveHours.localDate(timezone, now).toString();
        String text = summary == null || summary.isBlank() ? "已发布后续帖" : truncate(summary.trim(), MAX_UPDATE_SUMMARY);
        return "—— " + label + "（" + date + "）——\n" + text + "\n后续帖：《" + truncate(followTitle, 120) + "》";
    }

    private LocalDateTime nextDaily(AgentProfile profile, AgentFollowEvent event, LocalDateTime now) {
        LocalDateTime next = AgentActiveHours.nextDailyCheck(profile.getActiveHours(), profile.getTimezone(), now);
        if (event.getExpiresAt() != null && !next.isBefore(event.getExpiresAt())) {
            return null;
        }
        return next;
    }

    /**
     * 失败重试排期：连续失败次数由最近检查记录推导（本次失败尚未落库，故 +1），
     * 任一次非 FAILED 检查（成功/无变化/未核实/跳过）都会中断连续失败、计数清零。
     * 退避 30min → 1h → 2h → 4h → 8h 封顶；连续失败达到上限后暂停到次日活跃窗口，
     * 次日若仍失败则继续按日暂停，不再高频重试烧 token。排期不越过事件到期时间。
     */
    private RetryPlan retryPlan(AgentProfile profile, AgentFollowEvent event, LocalDateTime now) {
        int previous = 0;
        for (AgentFollowCheck check : checkMapper.selectRecent(event.getId(), MAX_CONSECUTIVE_FAILURES + 8)) {
            if (!AgentFollowCheck.Outcome.FAILED.name().equals(check.getOutcome())) {
                break;
            }
            previous++;
        }
        int failures = previous + 1;
        if (failures >= MAX_CONSECUTIVE_FAILURES) {
            return new RetryPlan(nextDaily(profile, event, now), failures, true);
        }
        int delay = RETRY_BACKOFF_MINUTES[Math.min(failures - 1, RETRY_BACKOFF_MINUTES.length - 1)];
        LocalDateTime retry = now.plusMinutes(delay);
        if (event.getExpiresAt() != null && !retry.isBefore(event.getExpiresAt())) {
            retry = null;
        }
        return new RetryPlan(retry, failures, false);
    }

    private boolean usableRoot(Post post, String agentId) {
        return post != null && post.getDeletedAt() == null
                && Post.Status.PUBLISHED.name().equals(post.getStatus())
                && agentId.equals(post.getAuthorId());
    }

    /**
     * 每次外部检索/模型调用前重新校验来源频道：仅公开可见频道允许对外发送，
     * 注册后转为私密的来源立即停止，绝不使用其正文做站内回退。
     */
    private boolean publicChannelStillVisible(AgentFollowEvent event) {
        Channel channel = channelMapper.selectById(event.getChannelId());
        return channel != null && channel.getDeletedAt() == null
                && Channel.Status.ACTIVE.name().equals(channel.getStatus())
                && accessService.isPubliclyVisible(channel);
    }

    private String postTitle(Post post) {
        if (post.getTitle() != null && !post.getTitle().isBlank()) {
            return post.getTitle().trim();
        }
        String plain = plainText(post.getContent());
        return plain.isBlank() ? "未命名帖子" : truncate(plain, 60);
    }

    private String plainText(String content) {
        if (content == null) {
            return "";
        }
        return org.jsoup.Jsoup.parseBodyFragment(content).text().replaceAll("\\s+", " ").trim();
    }

    private boolean truthy(Object value) {
        if (value instanceof Boolean bool) {
            return bool;
        }
        return value != null && "true".equalsIgnoreCase(String.valueOf(value).trim());
    }

    private String text(Object value) {
        return value == null ? null : String.valueOf(value).trim();
    }

    private String upper(String value) {
        return value == null ? "" : value.trim().toUpperCase(Locale.ROOT);
    }

    private boolean containsAny(String text, String... needles) {
        for (String needle : needles) {
            if (text.contains(needle)) {
                return true;
            }
        }
        return false;
    }

    private String nullSafe(String value) {
        return value == null ? "" : value;
    }

    private String brief(RuntimeException ex) {
        String message = ex.getMessage();
        return message == null || message.isBlank() ? ex.getClass().getSimpleName() : message;
    }

    private String truncate(String value, int max) {
        if (value == null) {
            return null;
        }
        return value.length() <= max ? value : value.substring(0, max);
    }
}
