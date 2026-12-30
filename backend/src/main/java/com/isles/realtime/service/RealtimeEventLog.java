package com.isles.realtime.service;

import com.isles.common.json.JsonSupport;
import com.isles.common.time.ClockTimes;
import com.isles.realtime.dto.RealtimeEvent;
import com.isles.realtime.entity.RealtimeEventRow;
import com.isles.realtime.mapper.RealtimeEventMapper;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

/**
 * 实时事件日志（优化 2，Zulip 风格事件游标）。
 *
 * <p>私信、已读回执、通知在业务事务内先追加事件，事务提交后再通过 WebSocket 尽力推送；
 * 推送丢失或客户端断线时，重连后按上次处理的 {@code seq} 调用
 * {@code GET /api/v1/realtime/events?after=<seq>} 增量补拉。事件按 seq 全局递增，不要求连续。
 */
@Service
@RequiredArgsConstructor
public class RealtimeEventLog {

    private static final Logger log = LoggerFactory.getLogger(RealtimeEventLog.class);
    private static final int CLEANUP_BATCH = 1000;

    private final RealtimeEventMapper mapper;
    private final JsonSupport jsonSupport;

    @Value("${app.realtime.event-retention-hours:168}")
    private long retentionHours;

    /**
     * 追加事件，返回分配到的 seq。调用方应处于业务事务内，保证事件与业务数据同提交/回滚。
     */
    public long append(String userId, RealtimeEvent event) {
        if (userId == null || event == null) {
            return 0L;
        }
        RealtimeEventRow row = new RealtimeEventRow();
        row.setUserId(userId);
        row.setEventId(event.id());
        row.setType(event.type());
        row.setVersion(event.version());
        row.setTs(LocalDateTime.ofInstant(event.ts(), ZoneOffset.UTC));
        row.setPayload(jsonSupport.toJson(event.data()));
        row.setCreatedAt(ClockTimes.nowUtc());
        mapper.insert(row);
        return row.getSeq() == null ? 0L : row.getSeq();
    }

    /**
     * 查询该用户 seq 大于 afterSeq 的事件（按 seq 升序）。
     */
    public List<RealtimeEvent> after(String userId, long afterSeq, int limit) {
        if (userId == null || limit <= 0) {
            return List.of();
        }
        List<RealtimeEventRow> rows = mapper.selectAfter(userId, afterSeq, limit);
        List<RealtimeEvent> events = new ArrayList<>(rows.size());
        for (RealtimeEventRow row : rows) {
            events.add(new RealtimeEvent(
                    row.getEventId(),
                    row.getType(),
                    toInstant(row.getTs()),
                    row.getVersion() == null ? RealtimeEvent.CURRENT_VERSION : row.getVersion(),
                    jsonSupport.fromJson(row.getPayload(), Object.class),
                    row.getSeq()));
        }
        return events;
    }

    public long latestSeq() {
        return mapper.selectMaxSeq();
    }

    /**
     * 游标是否已早于保留窗口：全局最小 seq 大于游标 + 1 说明中间已有事件被清理。
     */
    public boolean isExpired(long afterSeq) {
        if (afterSeq <= 0) {
            return false;
        }
        long min = mapper.selectMinSeq();
        return min > 0 && afterSeq < min - 1;
    }

    /**
     * 每日清理超过保留期的事件；清理后过旧游标会被判定为 expired，客户端改走全量刷新。
     */
    @Scheduled(cron = "${app.realtime.event-cleanup-cron:0 30 3 * * *}", zone = "UTC")
    public int purgeExpired() {
        long hours = Math.max(retentionHours, 1);
        LocalDateTime cutoff = ClockTimes.nowUtc().minusHours(hours);
        int total = 0;
        int deleted;
        do {
            deleted = mapper.deleteBefore(cutoff, CLEANUP_BATCH);
            total += deleted;
        } while (deleted == CLEANUP_BATCH);
        if (total > 0) {
            log.info("实时事件日志清理完成 deleted={} cutoff={}", total, cutoff);
        }
        return total;
    }

    private Instant toInstant(LocalDateTime value) {
        return value == null ? Instant.EPOCH : value.toInstant(ZoneOffset.UTC);
    }
}
