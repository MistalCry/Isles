package com.isles.realtime.controller;

import com.isles.common.error.AppException;
import com.isles.common.error.ErrorCode;
import com.isles.common.security.CurrentUserProvider;
import com.isles.realtime.dto.RealtimeEvent;
import com.isles.realtime.dto.RealtimeEventsResponse;
import com.isles.realtime.service.RealtimeEventLog;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 断线恢复事件补拉接口（优化 2）。
 *
 * <p>不带 {@code after} 时只返回当前最新游标，用于首次连接初始化；
 * 带 {@code after} 时返回该游标之后属于当前用户的事件，客户端按事件 id 去重、按 seq 推进游标。
 */
@RestController
@RequestMapping("/api/v1/realtime")
@RequiredArgsConstructor
public class RealtimeEventsController {

    private static final int DEFAULT_LIMIT = 100;
    private static final int MAX_LIMIT = 200;

    private final RealtimeEventLog eventLog;
    private final CurrentUserProvider currentUserProvider;

    @GetMapping("/events")
    public RealtimeEventsResponse events(@RequestParam(required = false) Long after,
                                         @RequestParam(required = false) Integer limit) {
        String userId = currentUserProvider.requireUserId();
        if (after == null) {
            long latest = eventLog.latestSeq();
            return new RealtimeEventsResponse(List.of(), latest, false, false);
        }
        if (after < 0) {
            throw new AppException(ErrorCode.VALIDATION_ERROR, "after 不能为负数");
        }
        int pageSize = limit == null ? DEFAULT_LIMIT : Math.max(1, Math.min(limit, MAX_LIMIT));
        if (eventLog.isExpired(after)) {
            return new RealtimeEventsResponse(List.of(), eventLog.latestSeq(), false, true);
        }
        List<RealtimeEvent> rows = eventLog.after(userId, after, pageSize + 1);
        boolean hasMore = rows.size() > pageSize;
        List<RealtimeEvent> page = hasMore ? rows.subList(0, pageSize) : rows;
        long nextCursor = page.isEmpty() ? after : page.get(page.size() - 1).seq();
        return new RealtimeEventsResponse(page, nextCursor, hasMore, false);
    }
}
