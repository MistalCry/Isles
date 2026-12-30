package com.isles.post.dto;

/**
 * 帖子引用响应（V22）。
 *
 * <p>{@code available=false} 表示被引用帖对当前查看者不可见（已删除、已下架、私密频道无权限等）；
 * 此时 {@code title}/{@code excerpt} 必须为 null，只给不可用提示，不泄露原帖任何内容。
 */
public record PostReferenceResponse(
        String id,
        String title,
        String excerpt,
        boolean available) {
}
