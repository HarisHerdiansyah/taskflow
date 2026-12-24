package com.github.harisherdiansyah.taskflowapi.workflow.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Request payload for creating a workflow status in a project. */
public record CreateTicketStatusRequest(
    @NotBlank(message = "Status name is required.")
    @Size(min = 1, max = 50, message = "Status name must be between 1 and 50 characters.")
    String name,

    @NotBlank(message = "Color hex is required.")
    @Pattern(regexp = "^#[0-9A-Fa-f]{6}$", message = "Color must be a valid hex code (e.g. #64748B).")
    String colorHex,

    boolean isDone) {
}
