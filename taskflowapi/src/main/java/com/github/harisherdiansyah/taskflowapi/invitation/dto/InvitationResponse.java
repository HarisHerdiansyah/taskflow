package com.github.harisherdiansyah.taskflowapi.invitation.dto;

import java.util.UUID;

import jakarta.validation.constraints.NotNull;

/**
 * Summary item returned when listing invitations for a project.
 */
public record InvitationResponse(
    @NotNull UUID id,
    @NotNull UUID projectId,
    @NotNull String email,
    @NotNull String invitedBy, // fallback ke username yg invite
    @NotNull String status) {
}
