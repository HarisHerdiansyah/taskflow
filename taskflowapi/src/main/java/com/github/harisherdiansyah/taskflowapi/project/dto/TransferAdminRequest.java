package com.github.harisherdiansyah.taskflowapi.project.dto;

import java.util.UUID;

import jakarta.validation.constraints.NotNull;

/** Request payload for transferring project admin ownership to another member. */
public record TransferAdminRequest(
    @NotNull(message = "Target user ID is required") UUID targetUserId) {
}
