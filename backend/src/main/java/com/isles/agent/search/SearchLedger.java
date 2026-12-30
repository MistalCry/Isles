package com.isles.agent.search;

import com.isles.common.id.UlidGenerator;
import com.isles.platform.setting.PlatformSettingService;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

/** 先提交预算预留再发出请求。网络超时无法确认是否已扣费，保守保留预估费用。 */
@Service
@RequiredArgsConstructor
public class SearchLedger {
    private final JdbcTemplate db;
    private final PlatformSettingService settings;

    public record Ticket(String id, int unit) {}

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public Ticket reserve(String actor, String origin, String model, String strategy, String route) {
        int unit = "max".equals(strategy) ? 4 : 3;
        db.queryForObject("SELECT id FROM ai_search_lock WHERE id=1 FOR UPDATE", Integer.class);
        var day = LocalDate.now(ZoneOffset.UTC);
        var totals = totals(day);
        if (totals.today() >= settings.getInt("agent.search.paidDaily")
                || totals.milli() + unit > 1000L * settings.getInt("agent.search.monthlyYuan")
                || db.queryForObject("SELECT COUNT(*) FROM ai_search_calls WHERE actor_id=? AND started_at>=? AND fee_milli>0",
                    Long.class, actor, day) >= settings.getInt("agent.search.perActor")) return null;
        var ticket = new Ticket(UlidGenerator.generate(), unit);
        db.update("""
                INSERT INTO ai_search_calls(id,started_at,actor_id,origin,model,strategy,route,outcome,fee_milli)
                VALUES (?,UTC_TIMESTAMP(3),?,?,?,?,?,'PENDING',?)
                """, ticket.id(), actor, origin, model, strategy, route, unit);
        return ticket;
    }

    public void finish(Ticket ticket, String outcome, BailianSearch.Response response) {
        db.update("""
                UPDATE ai_search_calls SET outcome=?, result_count=?, fee_milli=?, input_tokens=?, output_tokens=?
                  WHERE id=?
                """, outcome, response == null ? 0 : response.results().size(),
                ticket.unit() * (response == null ? 1 : Math.max(1, response.count())),
                response == null ? 0 : response.input(), response == null ? 0 : response.output(), ticket.id());
    }

    public void local(String actor, String origin, String route, String outcome, int count) {
        db.update("""
                INSERT INTO ai_search_calls(id,started_at,actor_id,origin,route,outcome,result_count)
                VALUES (?,UTC_TIMESTAMP(3),?,?,?,?,?)
                """, UlidGenerator.generate(), actor, origin, route, outcome, count);
    }

    public record Totals(long today, long milli, long input, long output) {}

    Totals totals(LocalDate day) {
        return db.queryForObject("""
                SELECT COUNT(CASE WHEN started_at>=? THEN 1 END),SUM(fee_milli),SUM(input_tokens),SUM(output_tokens)
                FROM ai_search_calls WHERE started_at>=? AND fee_milli>0
                """, (r, i) -> new Totals(r.getLong(1), r.getLong(2), r.getLong(3), r.getLong(4)),
                day, day.withDayOfMonth(1));
    }

    public Map<String, Object> report() {
        List<Map<String,Object>> recent = db.queryForList("""
                SELECT DATE_FORMAT(started_at,'%m-%d %H:%i') AS time,origin,route,model,strategy,outcome,
                       result_count AS hits,fee_milli AS milli,input_tokens AS input,output_tokens AS output
                FROM ai_search_calls ORDER BY started_at DESC,id DESC LIMIT 20
                """);
        return Map.of("totals", totals(LocalDate.now(ZoneOffset.UTC)), "recent", recent,
                "daily", settings.getInt("agent.search.paidDaily"),
                "monthly", settings.getInt("agent.search.monthlyYuan"),
                "provider", settings.getString("agent.search.provider"));
    }
}
