package com.github.harisherdiansyah.taskflowapi.common.service;

import jakarta.validation.constraints.NotNull;

public record SendEmailDTO(
    @NotNull String to,
    @NotNull String subject,
    @NotNull String content) { // content may contain HTML

}
