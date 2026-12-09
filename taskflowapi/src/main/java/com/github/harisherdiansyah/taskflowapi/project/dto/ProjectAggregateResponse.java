package com.github.harisherdiansyah.taskflowapi.project.dto;

import com.github.harisherdiansyah.taskflowapi.project.ProjectStatus;

import jakarta.validation.constraints.NotNull;

public record ProjectAggregateResponse(
    @NotNull String projectName,
    @NotNull ProjectStatus projectStatus,
    long totalTicket,
    long totalMember) {
}
