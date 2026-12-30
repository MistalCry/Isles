package com.isles.agent.service;

import com.isles.agent.entity.AgentProfile;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * AI 活跃时段与 AI 时区工具（V22）。
 *
 * <p>{@code active_hours} 仍沿用原有 JSON 形状 {@code [[20,24],[0,1]]}，但小时按代理的
 * {@code timezone}（IANA，默认 UTC）解释。跨零点用两段表示；为空表示全天。
 */
public final class AgentActiveHours {

    private AgentActiveHours() {
    }

    public static ZoneId zoneOf(String timezone) {
        if (timezone == null || timezone.isBlank()) {
            return ZoneOffset.UTC;
        }
        try {
            return ZoneId.of(timezone.trim());
        } catch (RuntimeException ex) {
            return ZoneOffset.UTC;
        }
    }

    public static int localHour(String timezone, LocalDateTime utcNow) {
        return utcNow.atZone(ZoneOffset.UTC).withZoneSameInstant(zoneOf(timezone)).getHour();
    }

    public static LocalDate localDate(String timezone, LocalDateTime utcNow) {
        return utcNow.atZone(ZoneOffset.UTC).withZoneSameInstant(zoneOf(timezone)).toLocalDate();
    }

    public static boolean isActive(AgentProfile profile, LocalDateTime utcNow) {
        if (profile == null || utcNow == null) {
            return false;
        }
        return inActiveHours(profile.getActiveHours(), localHour(profile.getTimezone(), utcNow));
    }

    /**
     * 活跃时段判定：JSON 形如 [[20,24],[0,1]]；为空表示全天可活跃。
     */
    public static boolean inActiveHours(String activeHoursJson, int hour) {
        if (activeHoursJson == null || activeHoursJson.isBlank()) {
            return true;
        }
        List<List<Integer>> ranges = parseRanges(activeHoursJson);
        if (ranges.isEmpty()) {
            return true;
        }
        for (List<Integer> range : ranges) {
            if (range.size() < 2) {
                continue;
            }
            int start = range.get(0);
            int end = range.get(1);
            if (start <= end ? (hour >= start && hour < end) : (hour >= start || hour < end)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 下一个活跃窗口的起点（转成 UTC）。
     *
     * <p>用于每日检查排期：如果 {@code afterUtc} 正处于某个活跃窗口内，先等到该窗口结束，
     * 再取之后的第一个窗口起点——跨午夜连续窗口（如 {@code [[20,24],[0,1]]}）不会被拆成
     * 「同一天 20:00 与次日 00:00」两次相邻检查；如果不在窗口内，则取之后最近的窗口起点。
     * 没有配置活跃时段（全天）时返回下一天本地零点。
     */
    public static LocalDateTime nextDailyCheck(String activeHoursJson, String timezone, LocalDateTime afterUtc) {
        ZoneId zone = zoneOf(timezone);
        LocalDateTime afterLocal = afterUtc.atZone(ZoneOffset.UTC).withZoneSameInstant(zone).toLocalDateTime();
        List<List<Integer>> ranges = activeHoursJson == null || activeHoursJson.isBlank()
                ? List.of() : parseRanges(activeHoursJson);
        if (ranges.isEmpty()) {
            return toUtc(afterLocal.toLocalDate().plusDays(1).atStartOfDay(), zone);
        }
        List<Interval> merged = mergedIntervals(ranges, afterLocal.toLocalDate());
        Interval current = null;
        for (Interval interval : merged) {
            if (!afterLocal.isBefore(interval.start()) && afterLocal.isBefore(interval.end())) {
                current = interval;
                break;
            }
        }
        LocalDateTime nextStart = null;
        if (current != null) {
            for (Interval interval : merged) {
                if (interval.start().isAfter(current.end())) {
                    nextStart = interval.start();
                    break;
                }
            }
        } else {
            for (Interval interval : merged) {
                if (interval.start().isAfter(afterLocal)) {
                    nextStart = interval.start();
                    break;
                }
            }
        }
        if (nextStart == null) {
            // 兜底：至少推迟到下一个本地零点
            nextStart = afterLocal.toLocalDate().plusDays(1).atStartOfDay();
        }
        return toUtc(nextStart, zone);
    }

    private record Interval(LocalDateTime start, LocalDateTime end) {
    }

    /**
     * 生成 {@code afterLocal} 前后若干天的活跃区间并合并相邻/重叠区间，
     * 从而识别跨午夜的连续活跃窗口。
     */
    private static List<Interval> mergedIntervals(List<List<Integer>> ranges, LocalDate around) {
        List<Interval> raw = new ArrayList<>();
        for (int dayOffset = -1; dayOffset <= 8; dayOffset++) {
            LocalDate date = around.plusDays(dayOffset);
            for (List<Integer> range : ranges) {
                if (range.size() < 2) {
                    continue;
                }
                int start = range.get(0);
                int end = range.get(1);
                if (start == end) {
                    continue;
                }
                LocalDateTime startAt = date.atTime(Math.floorMod(start, 24), 0);
                LocalDate endDate = end == 24 || end < start ? date.plusDays(1) : date;
                LocalDateTime endAt = end == 24
                        ? date.plusDays(1).atStartOfDay()
                        : endDate.atTime(Math.floorMod(end, 24), 0);
                if (endAt.isAfter(startAt)) {
                    raw.add(new Interval(startAt, endAt));
                }
            }
        }
        raw.sort(java.util.Comparator.comparing(Interval::start));
        List<Interval> merged = new ArrayList<>();
        for (Interval interval : raw) {
            if (merged.isEmpty()) {
                merged.add(interval);
                continue;
            }
            Interval last = merged.get(merged.size() - 1);
            if (!interval.start().isAfter(last.end())) {
                if (interval.end().isAfter(last.end())) {
                    merged.set(merged.size() - 1, new Interval(last.start(), interval.end()));
                }
            } else {
                merged.add(interval);
            }
        }
        return merged;
    }

    public static LocalDateTime toUtc(LocalDateTime localDateTime, ZoneId zone) {
        ZonedDateTime zoned = localDateTime.atZone(zone);
        return zoned.withZoneSameInstant(ZoneOffset.UTC).toLocalDateTime();
    }

    public static List<List<Integer>> parseRanges(String json) {
        List<List<Integer>> ranges = new ArrayList<>();
        if (json == null || json.isBlank()) {
            return ranges;
        }
        try {
            String text = json.trim();
            // 轻量解析，避免把 JSON 解析器注入静态工具；格式仅接受 [[int,int],...]
            if (!text.startsWith("[") || !text.endsWith("]")) {
                return ranges;
            }
            String body = text.substring(1, text.length() - 1).trim();
            if (body.isEmpty()) {
                return ranges;
            }
            for (String part : body.split("\\],\\s*\\[")) {
                String cleaned = part.replace("[", "").replace("]", "").trim();
                if (cleaned.isEmpty()) {
                    continue;
                }
                String[] pieces = cleaned.split(",");
                if (pieces.length < 2) {
                    continue;
                }
                List<Integer> pair = new ArrayList<>(2);
                pair.add(Integer.parseInt(pieces[0].trim()));
                pair.add(Integer.parseInt(pieces[1].trim()));
                ranges.add(pair);
            }
        } catch (RuntimeException ex) {
            // 配置损坏时按全天处理，不能阻断调度
            return List.of();
        }
        return ranges;
    }
}
