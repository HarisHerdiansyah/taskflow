package com.github.harisherdiansyah.taskflowapi.ticket.dto;

import jakarta.validation.constraints.NotNull;
import java.time.OffsetDateTime;
import java.util.UUID;

/** Summary of the currently active sprint displayed on a project Kanban board. */
public record BoardActiveSprintResponse(
  @NotNull UUID id,
  @NotNull String title,
  @NotNull OffsetDateTime startDate,
  @NotNull OffsetDateTime endDate
) {}
