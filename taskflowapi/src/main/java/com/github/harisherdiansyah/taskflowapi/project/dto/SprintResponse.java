package com.github.harisherdiansyah.taskflowapi.project.dto;

import com.github.harisherdiansyah.taskflowapi.project.SprintStatus;
import jakarta.validation.constraints.NotNull;
import java.time.OffsetDateTime;
import java.util.UUID;

/** Sprint summary and detail payload returned by project sprint endpoints. */
public record SprintResponse(
  @NotNull UUID id,
  @NotNull UUID projectId,
  @NotNull String title,
  @NotNull String description,
  @NotNull SprintStatus status,
  @NotNull OffsetDateTime startDate,
  @NotNull OffsetDateTime endDate
) {}
