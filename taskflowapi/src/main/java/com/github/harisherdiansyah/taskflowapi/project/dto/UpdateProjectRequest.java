package com.github.harisherdiansyah.taskflowapi.project.dto;

import com.github.harisherdiansyah.taskflowapi.project.ProjectStatus;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateProjectRequest(
    @NotBlank(message = "Project name is required")
    @Size(max = 255, message = "Project name must not exceed 255 characters")
    String name,

    @NotBlank(message = "Description is required")
    String description,

    @NotNull(message = "Project status is required")
    ProjectStatus status) {
}
