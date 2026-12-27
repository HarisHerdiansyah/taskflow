package com.github.harisherdiansyah.taskflowapi.ticket.dto;

import com.github.harisherdiansyah.taskflowapi.ticket.TicketPriority;
import jakarta.validation.constraints.NotNull;
import java.time.OffsetDateTime;

/** Summary representation of an active ticket assigned to the authenticated user. */
public record MyTicketResponse(
  @NotNull String code,
  @NotNull String title,
  @NotNull String status,
  @NotNull TicketPriority priority,
  @NotNull OffsetDateTime dueDate
) {}
