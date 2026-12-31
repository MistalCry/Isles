package com.isles.post.dto;

import java.time.Instant;

/**
 * 下架帖二次审核申请响应（作者视角）。
 */
public record PostReviewResponse(
        String id,
        String postId,
        String status,
        String rejectReason,
        Instant requestedAt,
        Instant decidedAt) {
}
