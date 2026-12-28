package com.github.harisherdiansyah.taskflowapi.ticket.dto;

import com.github.harisherdiansyah.taskflowapi.ticket.TicketPriority;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.OffsetDateTime;
import java.util.UUID;

public record UpdateTicketRequest(
  @Size(max = 255, message = "Title must not exceed 255 characters")
  @Pattern(
    regexp = "[\\s\\S]*\\S[\\s\\S]*",
    message = "Title must not be blank"
  )
  String title,

  @Pattern(
    regexp = "[\\s\\S]*\\S[\\s\\S]*",
    message = "Description must not be blank"
  )
  String description,

  UUID statusId,
  UUID assigneeId,
  TicketPriority priority,
  OffsetDateTime dueDate,
  Boolean isVisibleToMember,
  UUID sprintId,
  Boolean clearSprint,

  @NotNull Integer version
) {}
