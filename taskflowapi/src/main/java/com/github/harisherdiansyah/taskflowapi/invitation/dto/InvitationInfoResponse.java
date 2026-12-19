package com.github.harisherdiansyah.taskflowapi.invitation.dto;

import jakarta.validation.constraints.NotNull;

/**
 * Public invitation details returned for the invitation acceptance page.
 */
public record InvitationInfoResponse(
    @NotNull String projectName,
    @NotNull String inviterName,
    @NotNull String role, // by default member aja
    @NotNull String email, // email orang yg diundang
    @NotNull String token, // invitation token
    @NotNull String status) {
}
