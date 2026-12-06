package com.github.harisherdiansyah.taskflowapi.auth.dto;

import jakarta.validation.constraints.NotNull;

public record LoginResponse(@NotNull String accessToken) {
}
