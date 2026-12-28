package com.github.harisherdiansyah.taskflowapi.ticket.dto;

import com.github.harisherdiansyah.taskflowapi.ticket.TicketPriority;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.OffsetDateTime;
import java.util.UUID;

/** Request payload for creating a new ticket in a project. */
public record CreateTicketRequest(
  @NotBlank(message = "Title is required")
  @Size(max = 255, message = "Title must not exceed 255 characters")
  String title,

  @NotBlank(message = "Description is required") String description,

  @NotNull(message = "Assignee ID is required") UUID assigneeId,

  @NotNull(message = "Priority is required") TicketPriority priority,

  @NotNull(message = "Due date is required") OffsetDateTime dueDate,

  UUID sprintId
) {}
