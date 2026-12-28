package com.github.harisherdiansyah.taskflowapi.ticket.dto;

import com.github.harisherdiansyah.taskflowapi.ticket.TicketPriority;
import jakarta.validation.constraints.NotNull;
import java.time.OffsetDateTime;
import java.util.UUID;

/** Detailed ticket response including owning project prefix, status/member IDs, and version. */
public record TicketInfoResponse(
  @NotNull UUID id,
  @NotNull String code,
  @NotNull String projectCodePrefix,
  @NotNull String title,
  @NotNull String description,
  @NotNull UUID statusId,
  @NotNull String status,
  UUID assigneeId,
  String assignee,
  UUID reporterId,
  String reporter,
  @NotNull TicketPriority priority,
  @NotNull OffsetDateTime dueDate,
  @NotNull int version,
  @NotNull Boolean isVisibleToMember,
  UUID sprintId,
  String sprintTitle
) {}
