package com.github.harisherdiansyah.taskflowapi.invitation.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Request payload for inviting an email address to join a project.
 */
public record CreateInvitationRequest(
    @NotBlank(message = "Email is required") @Email(message = "Email must be valid") @Size(max = 100, message = "Email must not exceed 100 characters") String email) {
}
