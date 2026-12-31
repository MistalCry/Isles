package com.isles.post.service;

import com.isles.common.error.AppException;
import com.isles.common.error.ErrorCode;
import com.isles.notification.service.NotificationService;
import com.isles.post.entity.Post;
import com.isles.post.entity.PostReviewRequest;
import com.isles.post.mapper.PostMapper;
import com.isles.post.mapper.PostReviewRequestMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 下架帖申请二次审核：权限、状态与防滥用规则（V26）。 */
class PostReviewServiceTest {

    private PostMapper postMapper;
    private PostReviewRequestMapper reviewMapper;
    private NotificationService notificationService;
    private PostReviewService service;

    @BeforeEach
    void setUp() {
        postMapper = mock(PostMapper.class);
        reviewMapper = mock(PostReviewRequestMapper.class);
        notificationService = mock(NotificationService.class);
        service = new PostReviewService(postMapper, reviewMapper, notificationService);
    }

    private Post hiddenPost(int version) {
        Post post = new Post();
        post.setId("post-1");
        post.setChannelId("ch-1");
        post.setAuthorId("user-1");
        post.setStatus(Post.Status.HIDDEN.name());
        post.setContentVersion(version);
        return post;
    }

    private PostReviewRequest latest(String status, int version) {
        PostReviewRequest request = new PostReviewRequest();
        request.setId("review-0");
        request.setPostId("post-1");
        request.setStatus(status);
        request.setContentVersion(version);
        return request;
    }

    @Test
    void author_can_request_review_for_hidden_post() {
        when(postMapper.selectByIdForUpdate("post-1")).thenReturn(hiddenPost(3));
        when(reviewMapper.selectLatestByPostId("post-1")).thenReturn(null);

        var response = service.requestReview("post-1", "user-1");

        assertThat(response.status()).isEqualTo("PENDING");
        ArgumentCaptor<PostReviewRequest> captor = ArgumentCaptor.forClass(PostReviewRequest.class);
        verify(reviewMapper).insert(captor.capture());
        assertThat(captor.getValue().getContentVersion()).isEqualTo(3);
        verify(notificationService).notifySystem(any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void non_author_gets_not_found() {
        when(postMapper.selectByIdForUpdate("post-1")).thenReturn(hiddenPost(1));
        assertThatThrownBy(() -> service.requestReview("post-1", "user-2"))
                .isInstanceOfSatisfying(AppException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.POST_NOT_FOUND));
        verify(reviewMapper, never()).insert(any(PostReviewRequest.class));
    }

    @Test
    void published_post_cannot_request_review() {
        Post post = hiddenPost(1);
        post.setStatus(Post.Status.PUBLISHED.name());
        when(postMapper.selectByIdForUpdate("post-1")).thenReturn(post);
        assertThatThrownBy(() -> service.requestReview("post-1", "user-1"))
                .isInstanceOfSatisfying(AppException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.BUSINESS_RULE_VIOLATION));
    }

    @Test
    void pending_request_blocks_duplicate() {
        when(postMapper.selectByIdForUpdate("post-1")).thenReturn(hiddenPost(2));
        when(reviewMapper.selectLatestByPostId("post-1")).thenReturn(latest("PENDING", 2));
        assertThatThrownBy(() -> service.requestReview("post-1", "user-1"))
                .isInstanceOfSatisfying(AppException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.CONFLICT));
        verify(reviewMapper, never()).insert(any(PostReviewRequest.class));
    }

    @Test
    void rejected_requires_edit_before_reapplying() {
        when(postMapper.selectByIdForUpdate("post-1")).thenReturn(hiddenPost(2));
        when(reviewMapper.selectLatestByPostId("post-1")).thenReturn(latest("REJECTED", 2));
        assertThatThrownBy(() -> service.requestReview("post-1", "user-1"))
                .isInstanceOfSatisfying(AppException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.BUSINESS_RULE_VIOLATION));
    }

    @Test
    void rejected_then_edited_can_reapply() {
        when(postMapper.selectByIdForUpdate("post-1")).thenReturn(hiddenPost(3));
        when(reviewMapper.selectLatestByPostId("post-1")).thenReturn(latest("REJECTED", 2));
        assertThat(service.requestReview("post-1", "user-1").status()).isEqualTo("PENDING");
    }
}
