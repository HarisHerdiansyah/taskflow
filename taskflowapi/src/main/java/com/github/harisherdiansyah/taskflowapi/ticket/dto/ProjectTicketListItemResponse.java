package com.github.harisherdiansyah.taskflowapi.ticket.dto;

import com.github.harisherdiansyah.taskflowapi.ticket.TicketPriority;
import jakarta.validation.constraints.NotNull;
import java.time.OffsetDateTime;
import java.util.UUID;

/** Tabular projection of a project ticket across all sprints and backlog. */
public record ProjectTicketListItemResponse(
  @NotNull UUID id,
  String sprint,
  @NotNull String code,
  @NotNull String title,
  @NotNull String status,
  @NotNull String statusColorHex,
  @NotNull TicketPriority priority,
  String assignee,
  String reporter,
  @NotNull OffsetDateTime dueDate,
  @NotNull Boolean isVisibleToMember
) {}
