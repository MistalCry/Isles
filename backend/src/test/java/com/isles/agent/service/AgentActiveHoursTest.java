package com.isles.agent.service;

import com.isles.agent.entity.AgentProfile;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

class AgentActiveHoursTest {

    @Test
    void supports_cross_midnight_ranges_and_empty_means_all_day() {
        assertThat(AgentActiveHours.inActiveHours(null, 12)).isTrue();
        assertThat(AgentActiveHours.inActiveHours("[]", 12)).isTrue();
        assertThat(AgentActiveHours.inActiveHours("[[20,24],[0,1]]", 21)).isTrue();
        assertThat(AgentActiveHours.inActiveHours("[[20,24],[0,1]]", 0)).isTrue();
        assertThat(AgentActiveHours.inActiveHours("[[20,24],[0,1]]", 1)).isFalse();
        assertThat(AgentActiveHours.inActiveHours("[[20,24],[0,1]]", 12)).isFalse();
        assertThat(AgentActiveHours.inActiveHours("[[22,2]]", 1)).isTrue();
        assertThat(AgentActiveHours.inActiveHours("[[22,2]]", 2)).isFalse();
    }

    @Test
    void active_window_uses_ai_timezone() {
        AgentProfile profile = new AgentProfile();
        profile.setActiveHours("[[20,24]]");
        profile.setTimezone("Asia/Shanghai");

        // 2026-01-01 12:00 UTC = 20:00 Asia/Shanghai
        assertThat(AgentActiveHours.isActive(profile, LocalDateTime.of(2026, 1, 1, 12, 0))).isTrue();
        // 11:00 UTC = 19:00 local
        assertThat(AgentActiveHours.isActive(profile, LocalDateTime.of(2026, 1, 1, 11, 0))).isFalse();
        // 16:00 UTC = 次日 00:00 local，不在 [20,24)
        assertThat(AgentActiveHours.isActive(profile, LocalDateTime.of(2026, 1, 1, 16, 0))).isFalse();
    }

    @Test
    void next_daily_check_is_next_local_day_active_window_start() {
        // 本地 2026-01-01 20:00，活跃 [20,24] -> 下一天本地 20:00 = 2026-01-02 12:00 UTC
        assertThat(AgentActiveHours.nextDailyCheck("[[20,24]]", "Asia/Shanghai",
                LocalDateTime.of(2026, 1, 1, 12, 0)))
                .isEqualTo(LocalDateTime.of(2026, 1, 2, 12, 0));
        // 本地 2026-01-02 07:00（UTC 2026-01-01 23:00，窗口外）-> 最近的下一个窗口起点：本地 2026-01-02 20:00
        assertThat(AgentActiveHours.nextDailyCheck("[[20,24]]", "Asia/Shanghai",
                LocalDateTime.of(2026, 1, 1, 23, 0)))
                .isEqualTo(LocalDateTime.of(2026, 1, 2, 12, 0));
        // 空活跃时段 -> 下一天本地零点：本地 2026-01-02 00:00 = 2026-01-01 16:00 UTC
        assertThat(AgentActiveHours.nextDailyCheck(null, "Asia/Shanghai",
                LocalDateTime.of(2026, 1, 1, 12, 0)))
                .isEqualTo(LocalDateTime.of(2026, 1, 1, 16, 0));
    }

    @Test
    void cross_midnight_continuous_window_does_not_schedule_adjacent_check() {
        // 活跃 [[20,24],[0,1]] 是连续窗口 20:00-次日 01:00
        assertThat(AgentActiveHours.nextDailyCheck("[[20,24],[0,1]]", "UTC",
                LocalDateTime.of(2026, 1, 1, 21, 0)))
                .isEqualTo(LocalDateTime.of(2026, 1, 2, 20, 0));
        assertThat(AgentActiveHours.nextDailyCheck("[[20,24],[0,1]]", "UTC",
                LocalDateTime.of(2026, 1, 2, 0, 30)))
                .isEqualTo(LocalDateTime.of(2026, 1, 2, 20, 0));
        // 窗口外则取最近的下一个窗口起点（同一天 20:00）
        assertThat(AgentActiveHours.nextDailyCheck("[[20,24],[0,1]]", "UTC",
                LocalDateTime.of(2026, 1, 1, 12, 0)))
                .isEqualTo(LocalDateTime.of(2026, 1, 1, 20, 0));
        // 跨零点单段 [[22,2]]：01:00 在窗口内 -> 下一次为同日 22:00
        assertThat(AgentActiveHours.nextDailyCheck("[[22,2]]", "UTC",
                LocalDateTime.of(2026, 1, 2, 1, 0)))
                .isEqualTo(LocalDateTime.of(2026, 1, 2, 22, 0));
    }

    @Test
    void invalid_timezone_falls_back_to_utc_without_crashing() {
        AgentProfile profile = new AgentProfile();
        profile.setActiveHours("[[20,24]]");
        profile.setTimezone("Not/AZone");
        assertThat(AgentActiveHours.isActive(profile, LocalDateTime.of(2026, 1, 1, 20, 0))).isTrue();
        assertThat(AgentActiveHours.isActive(profile, LocalDateTime.of(2026, 1, 1, 19, 0))).isFalse();
    }
}
