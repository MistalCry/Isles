package com.isles.search.service;

import com.isles.channel.entity.Board;
import com.isles.channel.entity.Channel;
import com.isles.channel.mapper.BoardMapper;
import com.isles.channel.mapper.ChannelMapper;
import com.isles.channel.service.ChannelAccessService;
import com.isles.common.pagination.PageResult;
import com.isles.post.entity.Post;
import com.isles.post.entity.PostMedia;
import com.isles.post.mapper.PostMapper;
import com.isles.post.mapper.PostMediaMapper;
import com.isles.post.service.PostService;
import com.isles.search.dto.SearchItemResponse;
import com.isles.search.mapper.SearchHistoryMapper;
import com.isles.search.mapper.SearchLogMapper;
import com.isles.user.entity.User;
import com.isles.user.mapper.UserMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 搜索服务单元测试（docs/03 §4.10）：结果补首图与封面，且媒体/关联数据批量查询（无 N+1）。
 */
class SearchServiceTest {

    private ChannelMapper channelMapper;
    private PostMapper postMapper;
    private PostMediaMapper postMediaMapper;
    private UserMapper userMapper;
    private BoardMapper boardMapper;
    private SearchHistoryMapper searchHistoryMapper;
    private SearchLogMapper searchLogMapper;
    private PostService postService;
    private ChannelAccessService accessService;
    private SearchService searchService;

    @BeforeEach
    void setUp() {
        channelMapper = mock(ChannelMapper.class);
        postMapper = mock(PostMapper.class);
        postMediaMapper = mock(PostMediaMapper.class);
        userMapper = mock(UserMapper.class);
        boardMapper = mock(BoardMapper.class);
        searchHistoryMapper = mock(SearchHistoryMapper.class);
        searchLogMapper = mock(SearchLogMapper.class);
        postService = mock(PostService.class);
        accessService = mock(ChannelAccessService.class);
        searchService = new SearchService(channelMapper, postMapper, postMediaMapper, userMapper, boardMapper,
                searchHistoryMapper, searchLogMapper, mock(SearchHotwordService.class),
                accessService, postService);
        when(channelMapper.selectPublicVisibleIds()).thenReturn(List.of("ch-1"));
    }

    @Test
    void should_expose_published_channel_total_in_channel_and_mixed_search() {
        Channel channel = channel("ch-1");
        channel.setPostCount(3L);
        when(channelMapper.searchVisible("%camping%", null, 11)).thenReturn(List.of(channel));
        for (String type : List.of("all", "channel")) {
            var result = searchService.search("camping", type, "latest", null, 10, null);
            var item = result.items().get(0);
            assertThat(item.postCount()).isEqualTo(3L);
            assertThat(item.viewCount()).isNull();
        }
    }

    @Test
    void should_return_result_total_for_search_tab_counts() {
        when(channelMapper.searchVisibleByRelevance("%camping%", 0, 11)).thenReturn(List.of(channel("ch-1")));
        when(channelMapper.countSearchVisible("%camping%")).thenReturn(7L);
        when(postMapper.countSearchVisiblePosts("%camping%")).thenReturn(5L);

        var channelPage = searchService.search("camping", "channel", "relevance", null, 10, null);
        assertThat(channelPage.total()).isEqualTo(7L);

        when(postMapper.searchVisiblePostsByRelevance("%camping%", 0, 11)).thenReturn(List.of());
        var postPage = searchService.search("camping", "post", "relevance", null, 10, null);
        assertThat(postPage.total()).isEqualTo(5L);
    }

    @Test
    void should_return_cover_and_first_media_without_n_plus_one() {
        Post withMedia = post("p1", "/uploads/cover-p1.jpg");
        Post withoutMedia = post("p2", null);
        withMedia.setViewCount(120L);
        withMedia.setShareCount(8L);
        withoutMedia.setViewCount(0L);
        withoutMedia.setCommentCount(12L);
        when(postMapper.countCommentParticipants(List.of("p1", "p2"))).thenReturn(List.of(
                new PostMapper.CommentParticipants("p2", 3L)));
        when(postMapper.searchVisiblePostsInChannels("%camping%", List.of("ch-1"), null, 11))
                .thenReturn(List.of(withMedia, withoutMedia));
        when(channelMapper.selectBatchIds(anyCollection())).thenReturn(List.of(channel("ch-1")));
        when(userMapper.selectBatchIds(anyCollection())).thenReturn(List.of(author("u-1")));
        when(boardMapper.selectBatchIds(anyCollection())).thenReturn(List.of(board("b-1", "ch-1")));
        // 已按 sort 升序返回：p1 的首图是 sort=0，p2 没有媒体
        when(postMediaMapper.selectByPostIds(anyCollection())).thenReturn(List.of(
                media("p1", 0, "/uploads/p1-0.jpg"),
                media("p1", 1, "/uploads/p1-1.jpg")));

        PageResult<SearchItemResponse> page = searchService.search("camping", "post", "latest", null, 10, "u-2");

        assertThat(page.items()).hasSize(2);
        SearchItemResponse first = page.items().get(0);
        assertThat(first.viewCount()).isEqualTo(120L);
        assertThat(first.recordedViewCount()).isEqualTo(120L);
        assertThat(first.shareCount()).isEqualTo(8L);
        assertThat(first.coverUrl()).isEqualTo("/uploads/cover-p1.jpg");
        assertThat(first.media()).hasSize(1);
        assertThat(first.media().get(0).url()).isEqualTo("/uploads/p1-0.jpg");
        assertThat(first.media().get(0).thumbUrl()).isEqualTo("/uploads/p1-0-thumb.jpg");
        assertThat(first.channelName()).isEqualTo("露营岛");
        assertThat(first.authorNickname()).isEqualTo("岛民");

        SearchItemResponse second = page.items().get(1);
        assertThat(second.viewCount()).isEqualTo(3L);
        assertThat(second.recordedViewCount()).isZero();
        verify(postMapper, times(1)).countCommentParticipants(any());
        assertThat(second.coverUrl()).isNull();
        assertThat(second.media()).isEmpty();

        // 批量：三个关联查询各一次 + 媒体一次，而不是每个帖子各查一次
        verify(postMediaMapper, times(1)).selectByPostIds(anyCollection());
        verify(channelMapper, times(1)).selectBatchIds(anyCollection());
        verify(userMapper, times(1)).selectBatchIds(anyCollection());
        verify(boardMapper, times(1)).selectBatchIds(anyCollection());
    }

    @Test
    void should_not_query_media_when_page_empty() {
        when(postMapper.searchVisiblePostsInChannels("%nothing%", List.of("ch-1"), null, 11))
                .thenReturn(List.of());

        PageResult<SearchItemResponse> page = searchService.search("nothing", "post", "latest", null, 10, null);

        assertThat(page.items()).isEmpty();
        verify(postMediaMapper, org.mockito.Mockito.never()).selectByPostIds(any());
        verify(searchLogMapper).insert(org.mockito.ArgumentMatchers.<com.isles.search.entity.SearchLog>any());
    }

    @Test
    void should_search_posts_by_preloaded_visible_channel_ids() {
        Post post = post("p1", null);
        when(channelMapper.selectPublicVisibleIds()).thenReturn(List.of("ch-1"));
        when(postMapper.searchVisiblePostsInChannels("%camping%", List.of("ch-1"), null, 11))
                .thenReturn(List.of(post));
        when(channelMapper.selectBatchIds(anyCollection())).thenReturn(List.of(channel("ch-1")));
        when(userMapper.selectBatchIds(anyCollection())).thenReturn(List.of(author("u-1")));
        when(boardMapper.selectBatchIds(anyCollection())).thenReturn(List.of(board("b-1", "ch-1")));
        when(postMediaMapper.selectByPostIds(anyCollection())).thenReturn(List.of());

        PageResult<SearchItemResponse> page = searchService.search("camping", "post", "latest", null, 10, null);

        assertThat(page.items()).hasSize(1);
        verify(postMapper).searchVisiblePostsInChannels("%camping%", List.of("ch-1"), null, 11);
        verify(postMapper, never()).searchVisiblePosts(any(), any(), anyInt());
    }

    @Test
    void should_skip_post_query_when_there_is_no_visible_channel() {
        when(channelMapper.selectPublicVisibleIds()).thenReturn(List.of());

        PageResult<SearchItemResponse> page = searchService.search("camping", "post", "latest", null, 10, null);

        assertThat(page.items()).isEmpty();
        verify(postMapper, never()).searchVisiblePosts(any(), any(), anyInt());
        verify(postMapper, never()).searchVisiblePostsInChannels(any(), any(), any(), anyInt());
    }

    // ------------------------------------------------------------------
    // 构造
    // ------------------------------------------------------------------


    /** 搜索结果也是帖子卡片：AI 标识必须与 PostResponse 一致。 */
    @Test
    void should_expose_ai_flags_in_search_items() {
        Post agentPost = post("p1", null);
        agentPost.setIsAiGenerated(true);
        when(postMapper.searchVisiblePostsInChannels("%camping%", List.of("ch-1"), null, 11))
                .thenReturn(List.of(agentPost));
        when(channelMapper.selectBatchIds(anyCollection())).thenReturn(List.of(channel("ch-1")));
        User agent = author("u-1");
        agent.setIsAgent(true);
        when(userMapper.selectBatchIds(anyCollection())).thenReturn(List.of(agent));
        when(boardMapper.selectBatchIds(anyCollection())).thenReturn(List.of(board("b-1", "ch-1")));
        when(postMediaMapper.selectByPostIds(anyCollection())).thenReturn(List.of());

        PageResult<SearchItemResponse> page = searchService.search("camping", "post", "latest", null, 10, "u-2");

        assertThat(page.items().get(0).isAiGenerated()).isTrue();
        assertThat(page.items().get(0).authorIsAgent()).isTrue();
    }

    @Test
    void should_expose_edited_at_and_batch_references_in_search_items() {
        Post post = post("p1", null);
        post.setEditedAt(LocalDateTime.of(2026, 1, 2, 12, 0));
        when(postMapper.searchVisiblePostsInChannels("%camping%", List.of("ch-1"), null, 11))
                .thenReturn(List.of(post));
        when(channelMapper.selectBatchIds(anyCollection())).thenReturn(List.of(channel("ch-1")));
        when(userMapper.selectBatchIds(anyCollection())).thenReturn(List.of(author("u-1")));
        when(boardMapper.selectBatchIds(anyCollection())).thenReturn(List.of(board("b-1", "ch-1")));
        when(postMediaMapper.selectByPostIds(anyCollection())).thenReturn(List.of());
        when(postService.referenceBundleFor(List.of("p1"), "u-2"))
                .thenReturn(new com.isles.post.service.PostReferenceService.ReferenceBundle(
                        java.util.Map.of("p1", List.of(
                                new com.isles.post.dto.PostReferenceResponse("r1", "被引用标题", "摘要", true))),
                        java.util.Map.of("p1", List.of(
                                new com.isles.post.dto.PostReferenceResponse("f1", "后续帖", "进展", true)))));

        PageResult<SearchItemResponse> page = searchService.search("camping", "post", "latest", null, 10, "u-2");

        SearchItemResponse item = page.items().get(0);
        assertThat(item.editedAt()).isEqualTo(java.time.Instant.parse("2026-01-02T12:00:00Z"));
        assertThat(item.references()).extracting(com.isles.post.dto.PostReferenceResponse::id)
                .containsExactly("r1");
        assertThat(item.followUpReferences()).extracting(com.isles.post.dto.PostReferenceResponse::id)
                .containsExactly("f1");
        verify(postService).referenceBundleFor(List.of("p1"), "u-2");
    }

    @Test
    void should_search_only_within_channel_and_return_total() {
        Post post = post("p1", null);
        when(postMapper.searchInChannelByRelevance("ch-1", null, "%camping%", 0, 11))
                .thenReturn(List.of(post));
        when(postMapper.countSearchInChannel("ch-1", null, "%camping%")).thenReturn(9L);
        when(postService.toResponses(List.of(post), "u-2")).thenReturn(List.of());

        var page = searchService.channelSearch("ch-1", "camping", " ", null, null, 10, "u-2");

        verify(accessService).requireVisibleChannel("ch-1", "u-2");
        assertThat(page.total()).isEqualTo(9L);
        assertThat(page.nextCursor()).isNull();
    }

    @Test
    void should_reject_channel_search_when_channel_not_visible() {
        when(accessService.requireVisibleChannel("ch-private", null))
                .thenThrow(new com.isles.common.error.AppException(
                        com.isles.common.error.ErrorCode.CHANNEL_NOT_FOUND));

        org.assertj.core.api.Assertions.assertThatThrownBy(
                        () -> searchService.channelSearch("ch-private", "camping", null, null, null, 10, null))
                .isInstanceOf(com.isles.common.error.AppException.class);
        verify(postMapper, never()).searchInChannelByRelevance(any(), any(), any(), anyInt(), anyInt());
    }

    @Test
    void should_reject_unknown_sort_in_channel_search() {
        org.assertj.core.api.Assertions.assertThatThrownBy(
                        () -> searchService.channelSearch("ch-1", "camping", null, "members", null, 10, null))
                .isInstanceOf(com.isles.common.error.AppException.class);
    }

    private Post post(String id, String coverUrl) {
        Post post = new Post();
        post.setId(id);
        post.setChannelId("ch-1");
        post.setBoardId("b-1");
        post.setAuthorId("u-1");
        post.setTitle("露营装备");
        post.setContent("帐篷与睡袋");
        post.setContentFormat(Post.ContentFormat.PLAIN.name());
        post.setCoverUrl(coverUrl);
        post.setLikeCount(3L);
        post.setCommentCount(1L);
        post.setStatus(Post.Status.PUBLISHED.name());
        post.setCreatedAt(LocalDateTime.now());
        return post;
    }

    private PostMedia media(String postId, int sort, String url) {
        PostMedia media = new PostMedia();
        media.setId("m-" + postId + "-" + sort);
        media.setPostId(postId);
        media.setMediaType(PostMedia.MediaType.IMAGE.name());
        media.setUrl(url);
        media.setThumbUrl(url.replace(".jpg", "-thumb.jpg"));
        media.setWidth(800);
        media.setHeight(600);
        media.setSort(sort);
        return media;
    }

    private Channel channel(String id) {
        Channel channel = new Channel();
        channel.setId(id);
        channel.setName("露营岛");
        channel.setAvatarUrl("/uploads/ch.png");
        channel.setMemberCount(10L);
        channel.setCreatedAt(LocalDateTime.now());
        return channel;
    }

    private User author(String id) {
        User user = new User();
        user.setId(id);
        user.setUsername("islander");
        user.setNickname("岛民");
        user.setStatus(User.Status.ACTIVE.name());
        return user;
    }

    private Board board(String id, String channelId) {
        Board board = new Board();
        board.setId(id);
        board.setChannelId(channelId);
        board.setName("综合");
        return board;
    }
}
