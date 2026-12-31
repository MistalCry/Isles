package com.isles.post.dto;

import com.isles.common.dto.MediaItem;

import java.time.Instant;
import java.util.List;

/**
 * 帖子响应（列表卡片与详情共用，docs/05 §2.3）。
 *
 * <p>AI 标识（docs/12 §6，合规硬性要求）：
 * <ul>
 *   <li>{@code isAiGenerated}：这条内容由 AI 代理生成；</li>
 *   <li>{@code authorIsAgent}：作者本身是 AI 代理账号（用户卡片/作者行展示「AI 代理」）。</li>
 * </ul>
 * 两者都由已批量加载的作者映射得出，**不额外查库**（列表场景无 N+1）。
 */
public record PostResponse(
        String id,
        String channelId,
        String channelName,
        String channelAvatarUrl,
        String boardId,
        String boardName,
        String authorId,
        String authorNickname,
        String authorAvatarUrl,
        String title,
        String content,
        String contentFormat,
        String coverUrl,
        List<MediaItem> media,
        long viewCount,
        long recordedViewCount,
        long likeCount,
        long commentCount,
        long shareCount,
        boolean liked,
        boolean pinned,
        boolean essence,
        String status,
        Instant createdAt,
        TopCommentResponse topComment,
        boolean isAiGenerated,
        boolean authorIsAgent,
        /** 作者最近一次实际编辑时间（V22）；未编辑过为 null。 */
        Instant editedAt,
        /** 内容版本号（V22）：编辑时随 PATCH 回传，冲突返回 409。 */
        int contentVersion,
        /** 作者手动引用（V22）：不可见引用只返回 id + available=false。 */
        List<PostReferenceResponse> references,
        /** 系统追加的后续帖引用（V23）：时间倒序，独立于人工引用，不可见仅 id+available=false。 */
        List<PostReferenceResponse> followUpReferences,
        /** 下架/驳回原因（V26）：仅作者本人可见，其他人恒为 null。 */
        String moderationReason,
        /** 最近一轮二次审核状态（V26）：PENDING/APPROVED/REJECTED/CANCELLED，仅作者可见。 */
        String reviewStatus,
        /** 作者当前是否可申请二次审核（V26）：下架中、无待审、驳回后已编辑。 */
        boolean canRequestReview) {

    public PostResponse {
        references = references == null ? List.of() : List.copyOf(references);
        followUpReferences = followUpReferences == null ? List.of() : List.copyOf(followUpReferences);
    }
}
