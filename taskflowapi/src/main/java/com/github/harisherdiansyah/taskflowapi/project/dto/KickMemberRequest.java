package com.github.harisherdiansyah.taskflowapi.project.dto;

import java.util.UUID;

import jakarta.validation.constraints.NotNull;

/** Request payload for removing a member from a project. */
public record KickMemberRequest(
    @NotNull(message = "User ID is required") UUID userId) {
}
