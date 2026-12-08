package com.github.harisherdiansyah.taskflowapi.project.dto;

import com.github.harisherdiansyah.taskflowapi.project.ProjectStatus;

import jakarta.validation.constraints.NotNull;

public record ProjectInfoResponse(
    @NotNull String name,
    @NotNull String description,
    @NotNull ProjectStatus status) {
}
