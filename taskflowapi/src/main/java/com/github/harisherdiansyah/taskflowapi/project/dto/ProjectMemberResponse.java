package com.github.harisherdiansyah.taskflowapi.project.dto;

import java.time.OffsetDateTime;
import java.util.UUID;

import org.hibernate.annotations.Imported;

import com.github.harisherdiansyah.taskflowapi.project.ProjectRole;

import jakarta.validation.constraints.NotNull;

@Imported
public record ProjectMemberResponse(
        @NotNull UUID userId,
        @NotNull String userName,
        @NotNull String email,
        @NotNull ProjectRole role,
        @NotNull OffsetDateTime joinedAt) {
}
