package com.github.harisherdiansyah.taskflowapi.project.dto;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record InvitationResponse(
    @NotNull UUID id,
    @NotNull UUID projectId,
    @NotNull String email,
    @NotNull String invitedBy, // fallback ke username yg invite
    @NotNull String status) {
}
