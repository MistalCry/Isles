package com.isles.post.service;

import com.isles.post.entity.Post;
import com.isles.post.mapper.PostMapper;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 快速评论不必打开详情页。只给界面提供人数下限，不能把评论当作额外 PV，
 * 也不改变热度游标、数据库累计计数或访问日志。按当前页一次性聚合，避免逐帖查询。
 *
 * <p>展示浏览量 = max(已记录浏览量, 去重评论参与人数, 有点赞或有分享时至少 1)。
 * 分享只有 {@code posts.share_count} 累计计数、没有分享记录表，拿不到去重分享人数，
 * 因此与点赞同口径只取下限 1，不用 share_count 本身充当人数。
 */
public record PostViews(long recorded, long displayed) {

    public static Map<String, Long> participants(PostMapper mapper, List<String> postIds) {
        if (postIds.isEmpty()) {
            return Map.of();
        }
        return mapper.countCommentParticipants(postIds).stream()
                .collect(Collectors.toMap(PostMapper.CommentParticipants::postId,
                        PostMapper.CommentParticipants::participantCount));
    }

    public static PostViews of(Post post, Map<String, Long> participants) {
        long recorded = post.getViewCount() == null ? 0 : post.getViewCount();
        long floor = participants.getOrDefault(post.getId(), 0L);
        // 点赞、分享同样意味着有人看过；没有评论时也不能显示「0 浏览 · 有赞/有分享」。
        long interactionFloor = (post.getLikeCount() != null && post.getLikeCount() > 0)
                || (post.getShareCount() != null && post.getShareCount() > 0) ? 1L : 0L;
        return new PostViews(recorded, Math.max(recorded, Math.max(floor, interactionFloor)));
    }
}
