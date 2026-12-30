package com.isles.realtime.controller;

import com.isles.common.error.AppException;
import com.isles.common.security.CurrentUserProvider;
import com.isles.realtime.dto.RealtimeEvent;
import com.isles.realtime.dto.RealtimeEventsResponse;
import com.isles.realtime.service.RealtimeEventLog;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class RealtimeEventsControllerTest {

    private RealtimeEventLog eventLog;
    private CurrentUserProvider currentUserProvider;
    private RealtimeEventsController controller;

    @BeforeEach
    void setUp() {
        eventLog = mock(RealtimeEventLog.class);
        currentUserProvider = mock(CurrentUserProvider.class);
        controller = new RealtimeEventsController(eventLog, currentUserProvider);
        when(currentUserProvider.requireUserId()).thenReturn("u1");
    }

    @Test
    void initial_request_returns_latest_cursor_without_events() {
        when(eventLog.latestSeq()).thenReturn(25L);

        RealtimeEventsResponse response = controller.events(null, null);

        assertThat(response.events()).isEmpty();
        assertThat(response.nextCursor()).isEqualTo(25L);
        assertThat(response.expired()).isFalse();
        assertThat(response.hasMore()).isFalse();
    }

    @Test
    void incremental_request_pages_events_after_cursor() {
        RealtimeEvent first = new RealtimeEvent("e1", "DM_MESSAGE", Instant.now(), 1, "a", 11L);
        RealtimeEvent second = new RealtimeEvent("e2", "DM_MESSAGE", Instant.now(), 1, "b", 12L);
        RealtimeEvent extra = new RealtimeEvent("e3", "NOTIFICATION", Instant.now(), 1, "c", 13L);
        when(eventLog.isExpired(10L)).thenReturn(false);
        when(eventLog.after("u1", 10L, 3)).thenReturn(List.of(first, second, extra));

        RealtimeEventsResponse response = controller.events(10L, 2);

        assertThat(response.events()).hasSize(2);
        assertThat(response.nextCursor()).isEqualTo(12L);
        assertThat(response.hasMore()).isTrue();
        assertThat(response.expired()).isFalse();
    }

    @Test
    void expired_cursor_returns_empty_and_latest_cursor() {
        when(eventLog.isExpired(2L)).thenReturn(true);
        when(eventLog.latestSeq()).thenReturn(99L);

        RealtimeEventsResponse response = controller.events(2L, 20);

        assertThat(response.events()).isEmpty();
        assertThat(response.nextCursor()).isEqualTo(99L);
        assertThat(response.expired()).isTrue();
    }

    @Test
    void negative_cursor_is_rejected() {
        assertThatThrownBy(() -> controller.events(-1L, 20))
                .isInstanceOf(AppException.class);
    }
}
