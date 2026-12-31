package com.isles.admin.service;

import com.isles.admin.dto.AdminContentRow;
import com.isles.admin.mapper.AdminContentMapper;
import com.isles.common.error.AppException;
import com.isles.common.error.ErrorCode;
import com.isles.notification.service.NotificationService;
import com.isles.platform.audit.PlatformAuditService;
import com.isles.post.entity.PostReviewRequest;
import com.isles.post.mapper.PostReviewRequestMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 平台内容治理：下架存原因、复审通过/驳回（V26）。 */
class AdminModerationServiceTest {

    private AdminContentMapper contentMapper;
    private NotificationService notificationService;
    private PostReviewRequestMapper reviewMapper;
    private AdminModerationService service;

    @BeforeEach
    void setUp() {
        contentMapper = mock(AdminContentMapper.class);
        notificationService = mock(NotificationService.class);
        reviewMapper = mock(PostReviewRequestMapper.class);
        service = new AdminModerationService(contentMapper, notificationService,
                mock(PlatformAuditService.class), reviewMapper);
    }

    private AdminContentRow row(String status) {
        AdminContentRow row = new AdminContentRow();
        row.setId("post-1");
        row.setTargetType("POST");
        row.setChannelId("ch-1");
        row.setAuthorId("user-1");
        row.setStatus(status);
        return row;
    }

    private PostReviewRequest pending() {
        PostReviewRequest request = new PostReviewRequest();
        request.setId("review-1");
        request.setPostId("post-1");
        request.setAuthorId("user-1");
        request.setStatus("PENDING");
        request.setContentVersion(2);
        return request;
    }

    @Test
    void takedown_stores_reason_on_post() {
        when(contentMapper.selectPost("post-1")).thenReturn(row("PUBLISHED"));
        service.takedownPost("post-1", "含违规内容", "admin-1");
        verify(contentMapper).takedownPostWithReason("post-1", "含违规内容");
        verify(notificationService).notifySystem(eq("user-1"), any(), eq("ch-1"), eq("post-1"),
                any(), any(), any(), any());
    }

    @Test
    void approve_restores_post_and_notifies() {
        when(reviewMapper.selectById("review-1")).thenReturn(pending());
        when(contentMapper.selectPost("post-1")).thenReturn(row("HIDDEN"));
        when(reviewMapper.decide(eq("review-1"), eq("APPROVED"), any(), any(), eq("admin-1"))).thenReturn(1);

        var response = service.approvePostReview("review-1", "admin-1");

        assertThat(response.status()).isEqualTo("PUBLISHED");
        verify(contentMapper).restorePostClearReason("post-1");
        verify(notificationService).notifySystem(eq("user-1"), any(), any(), eq("post-1"),
                any(), any(), any(), any());
    }

    @Test
    void reject_keeps_hidden_and_stores_reason() {
        when(reviewMapper.selectById("review-1")).thenReturn(pending());
        when(contentMapper.selectPost("post-1")).thenReturn(row("HIDDEN"));
        when(reviewMapper.decide(eq("review-1"), eq("REJECTED"), eq("仍有违规"), any(), eq("admin-1")))
                .thenReturn(1);

        var response = service.rejectPostReview("review-1", "仍有违规", "admin-1");

        assertThat(response.status()).isEqualTo("HIDDEN");
        verify(contentMapper).updateModerationReason("post-1", "仍有违规");
    }

    @Test
    void already_decided_request_conflicts() {
        PostReviewRequest done = pending();
        done.setStatus("APPROVED");
        when(reviewMapper.selectById("review-1")).thenReturn(done);
        assertThatThrownBy(() -> service.approvePostReview("review-1", "admin-1"))
                .isInstanceOfSatisfying(AppException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.CONFLICT));
    }

    @Test
    void direct_restore_cancels_pending_review() {
        when(contentMapper.selectPost("post-1")).thenReturn(row("HIDDEN"));
        service.restorePost("post-1", "admin-1");
        verify(contentMapper).restorePostClearReason("post-1");
        verify(reviewMapper).cancelPendingByPostId(eq("post-1"), any(), eq("admin-1"));
    }
}
