package com.isles.ai.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class AiStreamRegistryTest {
    @Test
    void only_owner_can_cancel_an_active_stream() {
        AiStreamRegistry streams = new AiStreamRegistry();
        streams.register("message", "owner");
        assertThat(streams.cancel("message", "other")).isFalse();
        assertThat(streams.cancel("message", null)).isFalse();
        assertThat(streams.isCancelled("message")).isFalse();
        assertThat(streams.cancel("message", "owner")).isTrue();
        assertThat(streams.isCancelled("message")).isTrue();
        streams.remove("message");
        assertThat(streams.cancel("message", "owner")).isFalse();
        assertThat(streams.isCancelled("message")).isFalse();
    }
}
