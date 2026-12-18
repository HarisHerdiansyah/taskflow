package com.github.harisherdiansyah.taskflowapi.project.dto;

import java.util.UUID;

import jakarta.validation.constraints.NotNull;

public record DeleteInvitationRequest(@NotNull UUID id) {

}
