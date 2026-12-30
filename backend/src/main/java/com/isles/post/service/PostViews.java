package com.isles.post.service;

import com.isles.post.entity.Post;
import com.isles.post.mapper.PostMapper;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 快速评论不必打开详情页。只给界面提供人数下限，不能把评论当作额外 PV，
 * 也不改变热度游标、数据库累计计数或访问日志。按当前页一次性聚合，避免逐帖查询。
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
        // 点赞同样意味着有人看过；没有评论时也不能显示「0 浏览 · 有赞」。
        long likeFloor = post.getLikeCount() != null && post.getLikeCount() > 0 ? 1L : 0L;
        return new PostViews(recorded, Math.max(recorded, Math.max(floor, likeFloor)));
    }
}
