package com.github.harisherdiansyah.taskflowapi.auth.dto;

import java.time.OffsetDateTime;

import jakarta.validation.constraints.NotNull;

public record ActiveSessionResponse(
    @NotNull String sessionId,
    @NotNull String device,
    @NotNull String ipAddress,
    @NotNull OffsetDateTime lastActive,
    boolean current,
    boolean mobile) {
}
