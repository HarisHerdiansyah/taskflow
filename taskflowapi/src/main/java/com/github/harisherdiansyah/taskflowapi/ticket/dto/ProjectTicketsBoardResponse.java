package com.github.harisherdiansyah.taskflowapi.ticket.dto;

import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.Map;

/** Response payload containing ordered project workflow stages, active sprint info, and active sprint tickets grouped by stage name. */
public record ProjectTicketsBoardResponse(
  @NotNull List<BoardStatusResponse> workflows,
  @NotNull Map<String, List<ProjectTicketResponse>> tickets,
  BoardActiveSprintResponse activeSprint
) {}
