package com.github.harisherdiansyah.taskflowapi.invitation.dto;

import jakarta.validation.constraints.NotNull;

/**
 * Response payload returned after accepting a project invitation so clients can
 * navigate directly to the joined project.
 */
public record AcceptInvitationResponse(@NotNull String codePrefix) {
}
