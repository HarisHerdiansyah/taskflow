package com.github.harisherdiansyah.taskflowapi.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdateProfileRequest(
    @NotBlank(message = "First name is required")
    @Size(min = 3, max = 100, message = "First name must be between 3 and 100 characters")
    String firstName,

    @NotBlank(message = "Last name is required")
    @Size(min = 3, max = 100, message = "Last name must be between 3 and 100 characters")
    String lastName,

    @NotBlank(message = "Username is required")
    @Size(min = 8, max = 100, message = "Username must be between 8 and 100 characters")
    String username) {
}
