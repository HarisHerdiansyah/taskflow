package com.github.harisherdiansyah.taskflowapi.ticket.dto;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/** Workflow column summary returned alongside grouped Kanban board tickets. */
public record BoardStatusResponse(
  @NotNull UUID id,
  @NotNull String status,
  int sortOrder,
  @NotNull String colorHex,
  boolean isDone
) {}
