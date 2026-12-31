package com.isles.post.service;

import com.isles.common.error.AppException;
import com.isles.common.error.ErrorCode;
import com.isles.common.id.UlidGenerator;
import com.isles.common.time.ClockTimes;
import com.isles.notification.entity.Notification;
import com.isles.notification.service.NotificationService;
import com.isles.post.dto.PostReviewResponse;
import com.isles.post.entity.Post;
import com.isles.post.entity.PostReviewRequest;
import com.isles.post.mapper.PostMapper;
import com.isles.post.mapper.PostReviewRequestMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * 下架帖自救（V26）：作者编辑被下架帖子后申请二次审核。
 *
 * <p>状态机：帖子 {@code HIDDEN} 不变，申请记录 PENDING → APPROVED（恢复）/ REJECTED（保持下架）。
 * 防滥用：同一帖已有 PENDING 不可重复申请；上一轮被驳回后，必须先编辑帖子
 * （{@code content_version} 大于驳回轮申请版本）才能再次申请。
 */
@Service
@RequiredArgsConstructor
public class PostReviewService {

    private final PostMapper postMapper;
    private final PostReviewRequestMapper reviewMapper;
    private final NotificationService notificationService;

    @Transactional
    public PostReviewResponse requestReview(String postId, String userId) {
        // 锁帖子行串行化同一帖的申请，防并发双 PENDING
        Post post = postMapper.selectByIdForUpdate(postId);
        if (post == null || post.getDeletedAt() != null || !userId.equals(post.getAuthorId())) {
            throw new AppException(ErrorCode.POST_NOT_FOUND);
        }
        if (!Post.Status.HIDDEN.name().equals(post.getStatus())) {
            throw new AppException(ErrorCode.BUSINESS_RULE_VIOLATION, "只有被下架的帖子可以申请二次审核");
        }
        int version = post.getContentVersion() == null ? 0 : post.getContentVersion();
        PostReviewRequest latest = reviewMapper.selectLatestByPostId(postId);
        if (latest != null && PostReviewRequest.Status.PENDING.name().equals(latest.getStatus())) {
            throw new AppException(ErrorCode.CONFLICT, "已提交二次审核申请，请等待管理员处理");
        }
        if (latest != null && PostReviewRequest.Status.REJECTED.name().equals(latest.getStatus())
                && latest.getContentVersion() != null && version <= latest.getContentVersion()) {
            throw new AppException(ErrorCode.BUSINESS_RULE_VIOLATION,
                    "上次申请已被驳回，请先修改帖子内容后再申请");
        }
        LocalDateTime now = ClockTimes.nowUtc();
        PostReviewRequest request = new PostReviewRequest();
        request.setId(UlidGenerator.generate());
        request.setPostId(postId);
        request.setAuthorId(userId);
        request.setStatus(PostReviewRequest.Status.PENDING.name());
        request.setContentVersion(version);
        request.setRequestedAt(now);
        reviewMapper.insert(request);
        notificationService.notifySystem(userId, Notification.Type.SYSTEM, post.getChannelId(), postId, null,
                "二次审核申请已提交", "管理员审核后会通知你结果，审核期间帖子保持下架状态",
                Map.of("postId", postId, "reviewRequestId", request.getId()));
        return toResponse(request);
    }

    public static PostReviewResponse toResponse(PostReviewRequest request) {
        return new PostReviewResponse(request.getId(), request.getPostId(), request.getStatus(),
                request.getRejectReason(), ClockTimes.toInstant(request.getRequestedAt()),
                ClockTimes.toInstant(request.getDecidedAt()));
    }
}
