package com.isles.dm.dto;

import jakarta.validation.constraints.NotNull;

public record MuteConversationRequest(@NotNull Boolean muted) {
}
