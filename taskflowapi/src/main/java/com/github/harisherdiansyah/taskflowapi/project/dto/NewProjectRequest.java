package com.github.harisherdiansyah.taskflowapi.project.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record NewProjectRequest(
    @NotBlank(message = "Project name is required")
    @Size(max = 255, message = "Project name must not exceed 255 characters")
    String name,

    @NotBlank(message = "Code prefix is required")
    @Size(max = 20, message = "Code prefix must not exceed 20 characters")
    String codePrefix,

    @NotBlank(message = "Description is required")
    String description) {
}
