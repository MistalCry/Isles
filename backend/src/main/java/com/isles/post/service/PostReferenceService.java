package com.isles.post.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.isles.channel.entity.Channel;
import com.isles.channel.entity.ChannelMember;
import com.isles.channel.mapper.ChannelMapper;
import com.isles.channel.mapper.ChannelMemberMapper;
import com.isles.channel.service.ChannelAccessService;
import com.isles.common.error.AppException;
import com.isles.common.error.ErrorCode;
import com.isles.common.id.UlidGenerator;
import com.isles.post.dto.PostReferenceResponse;
import com.isles.post.entity.Post;
import com.isles.post.entity.PostFollowUpReference;
import com.isles.post.entity.PostReference;
import com.isles.post.mapper.PostFollowUpReferenceMapper;
import com.isles.post.mapper.PostMapper;
import com.isles.post.mapper.PostReferenceMapper;
import lombok.RequiredArgsConstructor;
import org.jsoup.Jsoup;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 帖子引用（V22 / V23）：校验「只能引用当前可见的已发布帖子」，并批量组装响应。
 *
 * <p>两类引用分开存储、分开返回：
 * <ul>
 *   <li>{@code post_references} → {@code references}：作者手动选择，最多 10 条，按 sort 顺序；</li>
 *   <li>{@code post_follow_up_references} → {@code followUpReferences}：AI 后续帖系统追加，
 *       不占人工上限、不被普通编辑清除、事件到期删除后仍保留，按时间倒序。</li>
 * </ul>
 *
 * <p>列表/详情组装只读取一层引用：按当前页帖子 id 批量查两张引用表，再批量查被引用帖与频道可见性，
 * **不递归**查询被引用帖自身的引用，避免 N+1 与递归爆炸。
 *
 * <p>不可见引用只返回 {@code id + available=false}，标题与摘要一律为 null，不泄露私密/已删内容。
 */
@Service
@RequiredArgsConstructor
public class PostReferenceService {

    public static final int MAX_REFERENCES = 10;
    private static final int MAX_ID_LENGTH = 64;
    private static final int MAX_EXCERPT = 120;

    private final PostReferenceMapper referenceMapper;
    private final PostFollowUpReferenceMapper followUpReferenceMapper;
    private final PostMapper postMapper;
    private final ChannelMapper channelMapper;
    private final ChannelMemberMapper channelMemberMapper;
    private final ChannelAccessService accessService;

    // ------------------------------------------------------------------
    // 写入校验
    // ------------------------------------------------------------------

    /** 发帖时使用：null/空数组都表示不引用。 */
    public List<String> normalizeForCreate(List<String> raw) {
        return raw == null ? List.of() : normalize(raw);
    }

    /** 编辑时使用：null 表示保留现有引用；空数组表示清空。 */
    public List<String> normalizeForUpdate(List<String> raw) {
        return raw == null ? null : normalize(raw);
    }

    private List<String> normalize(List<String> raw) {
        if (raw == null || raw.isEmpty()) {
            return List.of();
        }
        if (raw.size() > MAX_REFERENCES) {
            throw new AppException(ErrorCode.VALIDATION_ERROR, "最多引用 " + MAX_REFERENCES + " 篇帖子");
        }
        Set<String> unique = new LinkedHashSet<>();
        for (String item : raw) {
            if (item == null || item.isBlank()) {
                throw new AppException(ErrorCode.VALIDATION_ERROR, "引用帖子 id 不能为空");
            }
            String id = item.trim();
            if (id.length() > MAX_ID_LENGTH) {
                throw new AppException(ErrorCode.VALIDATION_ERROR, "引用帖子 id 过长");
            }
            unique.add(id);
        }
        if (unique.size() > MAX_REFERENCES) {
            throw new AppException(ErrorCode.VALIDATION_ERROR, "最多引用 " + MAX_REFERENCES + " 篇帖子");
        }
        return List.copyOf(unique);
    }

    /**
     * 校验引用目标对作者可见：不存在/已删除/已下架/不可见统一返回 404，不泄露目标是否存在。
     */
    public void validateVisible(List<String> postIds, String viewerId, String selfPostId) {
        if (postIds == null || postIds.isEmpty()) {
            return;
        }
        for (String id : postIds) {
            if (selfPostId != null && selfPostId.equals(id)) {
                throw new AppException(ErrorCode.VALIDATION_ERROR, "不能引用自己的帖子");
            }
            Post target = postMapper.selectById(id);
            if (target == null || target.getDeletedAt() != null
                    || !Post.Status.PUBLISHED.name().equals(target.getStatus())) {
                throw new AppException(ErrorCode.POST_NOT_FOUND);
            }
            try {
                accessService.requireVisibleChannel(target.getChannelId(), viewerId);
            } catch (AppException ex) {
                // 不可见与不存在统一 404，避免通过引用探测私密频道帖子
                throw new AppException(ErrorCode.POST_NOT_FOUND);
            }
        }
    }

    /** 新建/整体替换人工引用（调用方保证 ids 已 normalize 且已校验可见性）。 */
    public void replaceReferences(String postId, List<String> ids, LocalDateTime now) {
        referenceMapper.delete(Wrappers.<PostReference>lambdaQuery().eq(PostReference::getPostId, postId));
        if (ids == null || ids.isEmpty()) {
            return;
        }
        for (int index = 0; index < ids.size(); index++) {
            PostReference reference = new PostReference();
            reference.setId(UlidGenerator.generate());
            reference.setPostId(postId);
            reference.setReferencedPostId(ids.get(index));
            reference.setSort(index);
            reference.setCreatedAt(now);
            referenceMapper.insert(reference);
        }
    }

    /**
     * 编辑时处理人工引用：{@code requestedIds == null} 保留现有；空数组清空；非空数组整体替换。
     *
     * <p>已经存在但后来变得不可见的旧引用允许原样保留（否则无法再编辑其它字段）；
     * 只有**新增**的引用才要求当前可见。系统追加的后续帖引用不在本表，不受普通编辑影响。
     *
     * @return 引用是否发生变化
     */
    public boolean replaceIfPresent(String postId, List<String> requestedIds, String viewerId, LocalDateTime now) {
        if (requestedIds == null) {
            return false;
        }
        List<String> desired = normalize(requestedIds);
        List<String> existing = loadReferenceIds(postId);
        if (existing.equals(desired)) {
            return false;
        }
        Set<String> existingSet = new HashSet<>(existing);
        List<String> added = desired.stream().filter(id -> !existingSet.contains(id)).toList();
        validateVisible(added, viewerId, postId);
        replaceReferences(postId, desired, now);
        return true;
    }

    /** 追加单条人工引用（兼容保留；AI 自动后续帖引用走 addFollowUpReferenceIfAbsent）。 */
    public boolean addReferenceIfAbsent(String postId, String referencedPostId, String viewerId,
                                        LocalDateTime now) {
        List<String> existing = loadReferenceIds(postId);
        if (existing.contains(referencedPostId)) {
            return false;
        }
        if (existing.size() >= MAX_REFERENCES) {
            // 旧入口同样不得绕过人工引用 10 条上限
            throw new AppException(ErrorCode.VALIDATION_ERROR, "最多引用 " + MAX_REFERENCES + " 篇帖子");
        }
        validateVisible(List.of(referencedPostId), viewerId, postId);
        PostReference reference = new PostReference();
        reference.setId(UlidGenerator.generate());
        reference.setPostId(postId);
        reference.setReferencedPostId(referencedPostId);
        reference.setSort(existing.size());
        reference.setCreatedAt(now);
        referenceMapper.insert(reference);
        return true;
    }

    public List<String> loadReferenceIds(String postId) {
        return referenceMapper.selectByPostId(postId).stream()
                .map(PostReference::getReferencedPostId)
                .toList();
    }

    /**
     * 追加系统后续帖引用（V23）：与人工引用分表，不占 10 条人工引用上限，
     * 不被普通编辑清除，事件到期删除后仍保留。
     */
    public boolean addFollowUpReferenceIfAbsent(String postId, String referencedPostId, String viewerId,
                                                LocalDateTime now) {
        if (postId == null || referencedPostId == null || postId.equals(referencedPostId)) {
            return false;
        }
        if (followUpReferenceMapper.selectByPair(postId, referencedPostId) != null) {
            return false;
        }
        validateVisible(List.of(referencedPostId), viewerId, postId);
        PostFollowUpReference reference = new PostFollowUpReference();
        reference.setId(UlidGenerator.generate());
        reference.setPostId(postId);
        reference.setReferencedPostId(referencedPostId);
        reference.setCreatedAt(now);
        followUpReferenceMapper.insert(reference);
        return true;
    }

    // ------------------------------------------------------------------
    // 批量组装响应（列表/详情共用）
    // ------------------------------------------------------------------

    /** 一页帖子的两类引用：人工手动引用（保持 sort 顺序）与系统自动后续帖引用（时间倒序）。 */
    public record ReferenceBundle(Map<String, List<PostReferenceResponse>> manual,
                                  Map<String, List<PostReferenceResponse>> followUp) {

        public ReferenceBundle {
            manual = manual == null ? Map.of() : manual;
            followUp = followUp == null ? Map.of() : followUp;
        }

        public static ReferenceBundle empty() {
            return new ReferenceBundle(Map.of(), Map.of());
        }
    }

    /**
     * 批量组装当前页帖子的人工引用。查询次数固定，不随帖子数增长，也不递归展开。
     */
    public Map<String, List<PostReferenceResponse>> loadForPosts(List<String> postIds, String viewerId) {
        return loadAllForPosts(postIds, viewerId).manual();
    }

    public Map<String, List<PostReferenceResponse>> loadFollowUpForPosts(List<String> postIds, String viewerId) {
        return loadAllForPosts(postIds, viewerId).followUp();
    }

    /**
     * 一次批量查询人工引用 + 自动后续帖引用，共用被引用帖/频道/成员关系批量查询，不递归。
     */
    public ReferenceBundle loadAllForPosts(List<String> postIds, String viewerId) {
        if (postIds == null || postIds.isEmpty()) {
            return ReferenceBundle.empty();
        }
        List<PostReference> manualRows = referenceMapper.selectByPostIds(postIds);
        List<PostFollowUpReference> followUpRows = followUpReferenceMapper.selectByPostIds(postIds);
        if (manualRows.isEmpty() && followUpRows.isEmpty()) {
            return ReferenceBundle.empty();
        }
        Set<String> referencedIds = new LinkedHashSet<>();
        manualRows.forEach(row -> referencedIds.add(row.getReferencedPostId()));
        followUpRows.forEach(row -> referencedIds.add(row.getReferencedPostId()));
        Map<String, Post> referencedPosts = new HashMap<>();
        if (!referencedIds.isEmpty()) {
            for (Post post : postMapper.selectBatchIds(referencedIds)) {
                referencedPosts.put(post.getId(), post);
            }
        }
        Set<String> channelIds = referencedPosts.values().stream()
                .map(Post::getChannelId)
                .filter(id -> id != null && !id.isBlank())
                .collect(Collectors.toCollection(LinkedHashSet::new));
        Map<String, Channel> channels = new HashMap<>();
        if (!channelIds.isEmpty()) {
            for (Channel channel : channelMapper.selectBatchIds(channelIds)) {
                channels.put(channel.getId(), channel);
            }
        }
        Set<String> memberChannels = visiblePrivateChannels(channelIds, channels, viewerId);

        Map<String, List<PostReferenceResponse>> manualResult = new LinkedHashMap<>();
        for (PostReference ref : manualRows) {
            manualResult.computeIfAbsent(ref.getPostId(), key -> new ArrayList<>())
                    .add(toReference(ref.getReferencedPostId(), referencedPosts.get(ref.getReferencedPostId()),
                            channels, memberChannels));
        }
        Map<String, List<PostReferenceResponse>> followUpResult = new LinkedHashMap<>();
        for (PostFollowUpReference ref : followUpRows) {
            followUpResult.computeIfAbsent(ref.getPostId(), key -> new ArrayList<>())
                    .add(toReference(ref.getReferencedPostId(), referencedPosts.get(ref.getReferencedPostId()),
                            channels, memberChannels));
        }
        return new ReferenceBundle(manualResult, followUpResult);
    }

    private PostReferenceResponse toReference(String referencedId, Post target, Map<String, Channel> channels,
                                              Set<String> memberChannels) {
        boolean available = target != null
                && target.getDeletedAt() == null
                && Post.Status.PUBLISHED.name().equals(target.getStatus())
                && isChannelVisible(target.getChannelId(), channels, memberChannels);
        if (available) {
            return new PostReferenceResponse(target.getId(), blankToNull(target.getTitle()),
                    excerpt(target.getContent()), true);
        }
        return new PostReferenceResponse(referencedId, null, null, false);
    }

    private Set<String> visiblePrivateChannels(Set<String> channelIds, Map<String, Channel> channels,
                                               String viewerId) {
        if (channelIds.isEmpty()) {
            return Set.of();
        }
        List<String> privateIds = new ArrayList<>();
        for (String channelId : channelIds) {
            Channel channel = channels.get(channelId);
            if (channel == null || channel.getDeletedAt() != null
                    || !Channel.Status.ACTIVE.name().equals(channel.getStatus())) {
                continue;
            }
            if (!accessService.isPubliclyVisible(channel)) {
                privateIds.add(channelId);
            }
        }
        if (privateIds.isEmpty() || viewerId == null) {
            return Set.of();
        }
        return channelMemberMapper.selectList(Wrappers.<ChannelMember>lambdaQuery()
                        .in(ChannelMember::getChannelId, privateIds)
                        .eq(ChannelMember::getUserId, viewerId)
                        .in(ChannelMember::getStatus, ChannelMember.Status.ACTIVE.name(),
                                ChannelMember.Status.MUTED.name()))
                .stream()
                .map(ChannelMember::getChannelId)
                .collect(Collectors.toSet());
    }

    private boolean isChannelVisible(String channelId, Map<String, Channel> channels, Set<String> memberChannels) {
        Channel channel = channels.get(channelId);
        if (channel == null || channel.getDeletedAt() != null
                || !Channel.Status.ACTIVE.name().equals(channel.getStatus())) {
            return false;
        }
        return accessService.isPubliclyVisible(channel) || memberChannels.contains(channelId);
    }

    static String excerpt(String content) {
        if (content == null || content.isBlank()) {
            return "";
        }
        String plain = Jsoup.parseBodyFragment(content).text().replaceAll("\\s+", " ").trim();
        if (plain.length() <= MAX_EXCERPT) {
            return plain;
        }
        return plain.substring(0, MAX_EXCERPT) + "…";
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
