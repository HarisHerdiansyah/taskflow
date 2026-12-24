package com.github.harisherdiansyah.taskflowapi.project.dto;

import java.util.UUID;

import com.github.harisherdiansyah.taskflowapi.project.ProjectRole;

import jakarta.validation.constraints.NotNull;

/** Request payload for changing a project member's role between maintainer and member. */
public record UpdateMemberRoleRequest(
    @NotNull(message = "User ID is required") UUID userId,
    @NotNull(message = "Role is required") ProjectRole role) {
}
