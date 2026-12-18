package com.github.harisherdiansyah.taskflowapi.user.dto;

import java.time.OffsetDateTime;
import java.util.UUID;

import jakarta.validation.constraints.NotNull;

public record UserProfileResponse(
    @NotNull UUID id,
    @NotNull String username,
    @NotNull String email,
    @NotNull String firstName,
    @NotNull String lastName,
    boolean isVerified,
    @NotNull OffsetDateTime createdAt) {
}
