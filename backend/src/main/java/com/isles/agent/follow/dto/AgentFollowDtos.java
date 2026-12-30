package com.isles.agent.follow.dto;

import java.time.Instant;
import java.util.List;

/**
 * AI 事件跟进后台视图（V22 / 管理端只读接口）。
 */
public final class AgentFollowDtos {

    private AgentFollowDtos() {
    }

    public record SourceView(
            String url,
            String title,
            String publisher,
            Instant firstSeenAt,
            Instant lastSeenAt,
            Instant lastUsedAt,
            int usedCount) {
    }

    public record PostLinkView(String postId, String kind, Instant createdAt) {
    }

    public record CheckView(
            String id,
            Instant checkedAt,
            String localDate,
            String outcome,
            String followPostId,
            String summary,
            String error,
            int tokensIn,
            int tokensOut) {
    }

    public record TaskView(
            String id,
            String agentId,
            String channelId,
            String boardId,
            String rootPostId,
            String title,
            String searchTopic,
            String horizon,
            String status,
            Instant expiresAt,
            Instant nextCheckAt,
            Instant lastCheckedAt,
            String lastCheckOutcome,
            String lastCheckError,
            int progressCount,
            Instant lastProgressAt,
            String lastFollowPostId,
            List<SourceView> sources,
            List<PostLinkView> posts,
            List<CheckView> recentChecks) {
    }
}
