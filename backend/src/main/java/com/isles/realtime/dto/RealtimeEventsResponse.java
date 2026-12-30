package com.isles.realtime.dto;

import java.util.List;

/**
 * 事件补拉响应：{@code nextCursor} 是本次处理后的游标（最后一条事件的 seq，或原游标）。
 * {@code expired=true} 表示游标已早于事件保留窗口，客户端应做全量刷新。
 */
public record RealtimeEventsResponse(
        List<RealtimeEvent> events,
        long nextCursor,
        boolean hasMore,
        boolean expired) {
}
