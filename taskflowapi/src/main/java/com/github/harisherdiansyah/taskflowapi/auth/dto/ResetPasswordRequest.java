package com.github.harisherdiansyah.taskflowapi.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ResetPasswordRequest(
    @NotBlank(message = "Token is required")
    String token,

    @NotBlank(message = "New password is required")
    @Size(min = 8, message = "Password must be at least 8 characters")
    @Pattern(regexp = RegisterRequest.PASSWORD_REGEX, message = RegisterRequest.PASSWORD_MESSAGE)
    String newPassword) {
}
