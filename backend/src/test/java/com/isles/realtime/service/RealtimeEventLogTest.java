package com.isles.realtime.service;

import com.isles.common.json.JsonSupport;
import com.isles.realtime.dto.RealtimeEvent;
import com.isles.realtime.entity.RealtimeEventRow;
import com.isles.realtime.mapper.RealtimeEventMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class RealtimeEventLogTest {

    private RealtimeEventMapper mapper;
    private RealtimeEventLog log;

    @BeforeEach
    void setUp() {
        mapper = mock(RealtimeEventMapper.class);
        log = new RealtimeEventLog(mapper, new JsonSupport());
    }

    @Test
    void append_assigns_seq_and_serializes_data() {
        doAnswer(invocation -> {
            RealtimeEventRow row = invocation.getArgument(0);
            row.setSeq(42L);
            return 1;
        }).when(mapper).insert(any(RealtimeEventRow.class));

        long seq = log.append("u1", RealtimeEvent.of("DM_MESSAGE", Map.of("text", "你好")));

        assertThat(seq).isEqualTo(42L);
        org.mockito.ArgumentCaptor<RealtimeEventRow> captor =
                org.mockito.ArgumentCaptor.forClass(RealtimeEventRow.class);
        org.mockito.Mockito.verify(mapper).insert(captor.capture());
        assertThat(captor.getValue().getUserId()).isEqualTo("u1");
        assertThat(captor.getValue().getType()).isEqualTo("DM_MESSAGE");
        assertThat(captor.getValue().getPayload()).contains("\"text\"").contains("你好");
    }

    @Test
    void after_maps_rows_to_events_in_seq_order() {
        RealtimeEventRow row = new RealtimeEventRow();
        row.setSeq(7L);
        row.setEventId("evt-7");
        row.setType("NOTIFICATION");
        row.setVersion(1);
        row.setTs(LocalDateTime.of(2026, 12, 30, 10, 0, 0));
        row.setPayload("{\"title\":\"新消息\"}");
        when(mapper.selectAfter("u1", 5L, 10)).thenReturn(List.of(row));

        List<RealtimeEvent> events = log.after("u1", 5L, 10);

        assertThat(events).hasSize(1);
        RealtimeEvent event = events.get(0);
        assertThat(event.id()).isEqualTo("evt-7");
        assertThat(event.type()).isEqualTo("NOTIFICATION");
        assertThat(event.seq()).isEqualTo(7L);
        assertThat(event.ts()).isEqualTo(Instant.parse("2026-12-30T10:00:00Z"));
        assertThat(event.data()).isInstanceOf(Map.class);
    }

    @Test
    void expired_when_cursor_is_before_retained_min_seq() {
        when(mapper.selectMinSeq()).thenReturn(10L);

        assertThat(log.isExpired(0L)).isFalse();
        assertThat(log.isExpired(5L)).isTrue();
        assertThat(log.isExpired(9L)).isFalse();
        assertThat(log.isExpired(12L)).isFalse();
    }

    @Test
    void latest_seq_uses_mapper_max() {
        when(mapper.selectMaxSeq()).thenReturn(123L);
        assertThat(log.latestSeq()).isEqualTo(123L);
    }
}
