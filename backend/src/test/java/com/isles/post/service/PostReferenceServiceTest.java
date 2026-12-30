package com.isles.post.service;

import com.isles.channel.entity.Channel;
import com.isles.channel.entity.ChannelMember;
import com.isles.channel.mapper.ChannelMapper;
import com.isles.channel.mapper.ChannelMemberMapper;
import com.isles.channel.service.ChannelAccessService;
import com.isles.common.error.AppException;
import com.isles.common.error.ErrorCode;
import com.isles.post.dto.PostReferenceResponse;
import com.isles.post.entity.Post;
import com.isles.post.entity.PostFollowUpReference;
import com.isles.post.entity.PostReference;
import com.isles.post.mapper.PostFollowUpReferenceMapper;
import com.isles.post.mapper.PostMapper;
import com.isles.post.mapper.PostReferenceMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PostReferenceServiceTest {

    private PostReferenceMapper referenceMapper;
    private PostFollowUpReferenceMapper followUpReferenceMapper;
    private PostMapper postMapper;
    private ChannelMapper channelMapper;
    private ChannelMemberMapper channelMemberMapper;
    private ChannelAccessService accessService;
    private PostReferenceService service;

    @BeforeEach
    void setUp() {
        referenceMapper = mock(PostReferenceMapper.class);
        followUpReferenceMapper = mock(PostFollowUpReferenceMapper.class);
        when(followUpReferenceMapper.selectByPostIds(anyList())).thenReturn(List.of());
        postMapper = mock(PostMapper.class);
        channelMapper = mock(ChannelMapper.class);
        channelMemberMapper = mock(ChannelMemberMapper.class);
        accessService = mock(ChannelAccessService.class);
        when(accessService.isPubliclyVisible(any())).thenAnswer(invocation -> {
            Channel channel = invocation.getArgument(0);
            return "PUBLIC".equals(channel.getType()) || "PUBLIC_VISIBLE".equals(channel.getVisibility());
        });
        service = new PostReferenceService(referenceMapper, followUpReferenceMapper, postMapper, channelMapper,
                channelMemberMapper, accessService);
    }

    @Test
    void normalizes_ids_and_enforces_limit_and_non_blank() {
        assertThat(service.normalizeForCreate(null)).isEmpty();
        assertThat(service.normalizeForCreate(List.of())).isEmpty();
        assertThat(service.normalizeForCreate(List.of(" p2 ", "p1", "p2"))).containsExactly("p2", "p1");
        assertThat(service.normalizeForUpdate(null)).isNull();
        assertThat(service.normalizeForUpdate(List.of())).isEmpty();
        assertThatThrownBy(() -> service.normalizeForCreate(List.of(" ")))
                .isInstanceOf(AppException.class);
        assertThatThrownBy(() -> service.normalizeForCreate(
                List.of("1", "2", "3", "4", "5", "6", "7", "8", "9", "10", "11")))
                .isInstanceOf(AppException.class);
    }

    @Test
    void rejects_self_deleted_and_invisible_references_without_leaking_existence() {
        assertThatThrownBy(() -> service.validateVisible(List.of("self"), "u1", "self"))
                .isInstanceOfSatisfying(AppException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.VALIDATION_ERROR));

        when(postMapper.selectById("deleted")).thenReturn(post("deleted", "c1", true, "PUBLISHED"));
        assertThatThrownBy(() -> service.validateVisible(List.of("deleted"), "u1", "self"))
                .isInstanceOfSatisfying(AppException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.POST_NOT_FOUND));

        when(postMapper.selectById("private")).thenReturn(post("private", "c-private", false, "PUBLISHED"));
        when(accessService.requireVisibleChannel("c-private", "u1"))
                .thenThrow(new AppException(ErrorCode.CHANNEL_NOT_FOUND));
        assertThatThrownBy(() -> service.validateVisible(List.of("private"), "u1", "self"))
                .isInstanceOfSatisfying(AppException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.POST_NOT_FOUND));
    }

    @Test
    void edit_semantics_null_keeps_empty_clears_and_only_new_refs_require_visibility() {
        when(referenceMapper.selectByPostId("p1")).thenReturn(List.of(ref("p1", "old", 0)));
        // null：保留，不写库
        assertThat(service.replaceIfPresent("p1", null, "u1", LocalDateTime.now())).isFalse();
        verify(referenceMapper, never()).delete(any());
        // 相同列表：无变化
        assertThat(service.replaceIfPresent("p1", List.of("old"), "u1", LocalDateTime.now())).isFalse();
        verify(referenceMapper, never()).delete(any());
        // 空数组：清除
        assertThat(service.replaceIfPresent("p1", List.of(), "u1", LocalDateTime.now())).isTrue();
        verify(referenceMapper).delete(any());
    }

    @Test
    void load_batch_marks_invisible_and_deleted_references_unavailable_without_content_leak() {
        Post pagePost = post("p1", "c1", false, "PUBLISHED");
        Post publicRef = post("r-public", "c-public", false, "PUBLISHED");
        publicRef.setTitle("公开标题");
        publicRef.setContent("公开正文".repeat(40));
        Post privateRef = post("r-private", "c-private", false, "PUBLISHED");
        privateRef.setTitle("私密标题");
        privateRef.setContent("私密正文");
        Post deletedRef = post("r-deleted", "c-public", true, "PUBLISHED");
        deletedRef.setTitle("已删标题");

        when(referenceMapper.selectByPostIds(List.of("p1"))).thenReturn(List.of(
                ref("p1", "r-public", 0), ref("p1", "r-private", 1), ref("p1", "r-deleted", 2)));
        when(postMapper.selectBatchIds(anyCollection())).thenReturn(List.of(publicRef, privateRef, deletedRef));
        Channel publicChannel = channel("c-public", "PUBLIC", "PUBLIC_VISIBLE");
        Channel privateChannel = channel("c-private", "PRIVATE", "MEMBERS_ONLY");
        when(channelMapper.selectBatchIds(anyCollection())).thenReturn(List.of(publicChannel, privateChannel));
        when(channelMemberMapper.selectList(any())).thenReturn(List.of());

        Map<String, List<PostReferenceResponse>> result = service.loadForPosts(List.of("p1"), "viewer-1");

        List<PostReferenceResponse> refs = result.get("p1");
        assertThat(refs).hasSize(3);
        assertThat(refs.get(0).id()).isEqualTo("r-public");
        assertThat(refs.get(0).available()).isTrue();
        assertThat(refs.get(0).title()).isEqualTo("公开标题");
        assertThat(refs.get(0).excerpt()).hasSizeLessThanOrEqualTo(121);
        assertThat(refs.get(1).available()).isFalse();
        assertThat(refs.get(1).title()).isNull();
        assertThat(refs.get(1).excerpt()).isNull();
        assertThat(refs.get(2).available()).isFalse();
        assertThat(refs.get(2).title()).isNull();
        assertThat(refs.get(2).excerpt()).isNull();
        // 只查询当前页帖子的引用，不递归查询被引用帖的引用
        verify(referenceMapper, times(1)).selectByPostIds(List.of("p1"));
        verify(referenceMapper, never()).selectByPostIds(List.of("r-public", "r-private", "r-deleted"));
    }

    @Test
    void member_can_see_private_reference() {
        Post privateRef = post("r-private", "c-private", false, "PUBLISHED");
        privateRef.setTitle("成员可见标题");
        when(referenceMapper.selectByPostIds(List.of("p1"))).thenReturn(List.of(ref("p1", "r-private", 0)));
        when(postMapper.selectBatchIds(anyCollection())).thenReturn(List.of(privateRef));
        when(channelMapper.selectBatchIds(anyCollection()))
                .thenReturn(List.of(channel("c-private", "PRIVATE", "MEMBERS_ONLY")));
        ChannelMember member = new ChannelMember();
        member.setChannelId("c-private");
        member.setUserId("member-1");
        member.setStatus(ChannelMember.Status.ACTIVE.name());
        when(channelMemberMapper.selectList(any())).thenReturn(List.of(member));

        List<PostReferenceResponse> refs = service.loadForPosts(List.of("p1"), "member-1").get("p1");

        assertThat(refs).hasSize(1);
        assertThat(refs.get(0).available()).isTrue();
        assertThat(refs.get(0).title()).isEqualTo("成员可见标题");
    }

    @Test
    void append_reference_keeps_existing_order_and_validates_new_target() {
        when(referenceMapper.selectByPostId("p1")).thenReturn(List.of(ref("p1", "old", 0)));
        when(postMapper.selectById("new-ref")).thenReturn(post("new-ref", "c-public", false, "PUBLISHED"));
        when(accessService.requireVisibleChannel("c-public", "u1"))
                .thenReturn(channel("c-public", "PUBLIC", "PUBLIC_VISIBLE"));

        boolean added = service.addReferenceIfAbsent("p1", "new-ref", "u1", LocalDateTime.now());

        assertThat(added).isTrue();
        org.mockito.ArgumentCaptor<PostReference> captor = org.mockito.ArgumentCaptor.forClass(PostReference.class);
        verify(referenceMapper).insert(captor.capture());
        assertThat(captor.getValue().getPostId()).isEqualTo("p1");
        assertThat(captor.getValue().getReferencedPostId()).isEqualTo("new-ref");
        assertThat(captor.getValue().getSort()).isEqualTo(1);
        // 已存在则跳过
        assertThat(service.addReferenceIfAbsent("p1", "old", "u1", LocalDateTime.now())).isFalse();
    }

    @Test
    void legacy_append_reference_cannot_bypass_manual_cap() {
        List<PostReference> existing = new ArrayList<>();
        for (int i = 0; i < PostReferenceService.MAX_REFERENCES; i++) {
            existing.add(ref("p1", "r" + i, i));
        }
        when(referenceMapper.selectByPostId("p1")).thenReturn(existing);

        assertThatThrownBy(() -> service.addReferenceIfAbsent("p1", "new-ref", "u1", LocalDateTime.now()))
                .isInstanceOfSatisfying(AppException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.VALIDATION_ERROR));
        verify(referenceMapper, never()).insert(any(PostReference.class));
    }

    @Test
    void existing_unavailable_reference_can_be_kept_but_removed_target_cannot_be_readded_when_invisible() {
        when(referenceMapper.selectByPostId("p1")).thenReturn(List.of(ref("p1", "old-private", 0)));
        // 未修改（与现有完全一致）：允许保留，不重新校验可见性
        assertThat(service.replaceIfPresent("p1", List.of("old-private"), "u1", LocalDateTime.now())).isFalse();
        // 新增一个可见引用、同时保留旧不可见引用：只校验新增目标
        when(postMapper.selectById("new-public")).thenReturn(post("new-public", "c-public", false, "PUBLISHED"));
        when(accessService.requireVisibleChannel("c-public", "u1"))
                .thenReturn(channel("c-public", "PUBLIC", "PUBLIC_VISIBLE"));
        assertThat(service.replaceIfPresent("p1", List.of("old-private", "new-public"), "u1",
                LocalDateTime.now())).isTrue();
        // 先移除旧引用后，再想重新加回（已不在现有列表且不可见）会被拒绝
        when(referenceMapper.selectByPostId("p1")).thenReturn(List.of());
        when(postMapper.selectById("old-private")).thenReturn(post("old-private", "c-private", false, "PUBLISHED"));
        when(accessService.requireVisibleChannel("c-private", "u1"))
                .thenThrow(new AppException(ErrorCode.CHANNEL_NOT_FOUND));
        assertThatThrownBy(() -> service.replaceIfPresent("p1", List.of("old-private"), "u1",
                LocalDateTime.now()))
                .isInstanceOfSatisfying(AppException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.POST_NOT_FOUND));
    }

    @Test
    void load_all_separates_manual_and_follow_up_references_and_orders_follow_up_desc() {
        Post manualTarget = post("r-manual", "c-public", false, "PUBLISHED");
        manualTarget.setTitle("人工引用");
        Post newer = post("f-new", "c-public", false, "PUBLISHED");
        newer.setTitle("最新进展");
        Post older = post("f-old", "c-private", false, "PUBLISHED");
        older.setTitle("私密进展");
        when(referenceMapper.selectByPostIds(List.of("p1"))).thenReturn(List.of(ref("p1", "r-manual", 0)));
        when(followUpReferenceMapper.selectByPostIds(List.of("p1"))).thenReturn(List.of(
                followUpRef("p1", "f-new", LocalDateTime.of(2026, 1, 3, 12, 0)),
                followUpRef("p1", "f-old", LocalDateTime.of(2026, 1, 2, 12, 0))));
        when(postMapper.selectBatchIds(anyCollection())).thenReturn(List.of(manualTarget, newer, older));
        when(channelMapper.selectBatchIds(anyCollection())).thenReturn(List.of(
                channel("c-public", "PUBLIC", "PUBLIC_VISIBLE"),
                channel("c-private", "PRIVATE", "MEMBERS_ONLY")));
        when(channelMemberMapper.selectList(any())).thenReturn(List.of());

        PostReferenceService.ReferenceBundle bundle = service.loadAllForPosts(List.of("p1"), "viewer-1");

        assertThat(bundle.manual().get("p1")).extracting(PostReferenceResponse::id).containsExactly("r-manual");
        assertThat(bundle.followUp().get("p1")).extracting(PostReferenceResponse::id)
                .containsExactly("f-new", "f-old");
        PostReferenceResponse hidden = bundle.followUp().get("p1").get(1);
        assertThat(hidden.available()).isFalse();
        assertThat(hidden.title()).isNull();
        assertThat(hidden.excerpt()).isNull();
    }

    @Test
    void follow_up_reference_is_stored_in_separate_table_and_idempotent() {
        when(postMapper.selectById("f1")).thenReturn(post("f1", "c-public", false, "PUBLISHED"));
        when(accessService.requireVisibleChannel("c-public", "u1"))
                .thenReturn(channel("c-public", "PUBLIC", "PUBLIC_VISIBLE"));

        assertThat(service.addFollowUpReferenceIfAbsent("p1", "f1", "u1", LocalDateTime.now())).isTrue();
        org.mockito.ArgumentCaptor<PostFollowUpReference> captor =
                org.mockito.ArgumentCaptor.forClass(PostFollowUpReference.class);
        verify(followUpReferenceMapper).insert(captor.capture());
        assertThat(captor.getValue().getPostId()).isEqualTo("p1");
        assertThat(captor.getValue().getReferencedPostId()).isEqualTo("f1");
        verify(referenceMapper, never()).insert(any(PostReference.class));

        when(followUpReferenceMapper.selectByPair("p1", "f1"))
                .thenReturn(captor.getValue());
        assertThat(service.addFollowUpReferenceIfAbsent("p1", "f1", "u1", LocalDateTime.now())).isFalse();
    }

    @Test
    void replacing_manual_references_never_deletes_or_rewrites_follow_up_references() {
        when(referenceMapper.selectByPostId("p1")).thenReturn(List.of(ref("p1", "old", 0)));

        assertThat(service.replaceIfPresent("p1", List.of(), "u1", LocalDateTime.now())).isTrue();

        verify(followUpReferenceMapper, never()).delete(any());
        verify(followUpReferenceMapper, never()).insert(any(PostFollowUpReference.class));
    }

    private PostReference ref(String postId, String referencedId, int sort) {
        PostReference reference = new PostReference();
        reference.setId(postId + "-" + referencedId);
        reference.setPostId(postId);
        reference.setReferencedPostId(referencedId);
        reference.setSort(sort);
        return reference;
    }

    private PostFollowUpReference followUpRef(String postId, String referencedId, LocalDateTime createdAt) {
        PostFollowUpReference reference = new PostFollowUpReference();
        reference.setId(postId + "-" + referencedId);
        reference.setPostId(postId);
        reference.setReferencedPostId(referencedId);
        reference.setCreatedAt(createdAt);
        return reference;
    }

    private Post post(String id, String channelId, boolean deleted, String status) {
        Post post = new Post();
        post.setId(id);
        post.setChannelId(channelId);
        post.setAuthorId("u1");
        post.setStatus(status);
        post.setDeletedAt(deleted ? LocalDateTime.now() : null);
        return post;
    }

    private Channel channel(String id, String type, String visibility) {
        Channel channel = new Channel();
        channel.setId(id);
        channel.setType(type);
        channel.setVisibility(visibility);
        channel.setStatus(Channel.Status.ACTIVE.name());
        return channel;
    }
}
