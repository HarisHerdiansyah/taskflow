package com.github.harisherdiansyah.taskflowapi.ticket.dto;

import com.github.harisherdiansyah.taskflowapi.ticket.TicketPriority;
import jakarta.validation.constraints.NotNull;
import java.time.OffsetDateTime;
import java.util.UUID;

public record ProjectTicketResponse(
  @NotNull UUID id,
  @NotNull String code,
  @NotNull String title,
  @NotNull TicketPriority priority,
  @NotNull String status,
  String assignee,
  @NotNull OffsetDateTime dueDate,
  @NotNull Integer version,
  @NotNull Boolean isVisibleToMember
) {}
