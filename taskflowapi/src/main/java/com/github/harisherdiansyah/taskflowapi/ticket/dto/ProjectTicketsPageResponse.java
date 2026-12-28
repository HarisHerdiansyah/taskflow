package com.github.harisherdiansyah.taskflowapi.ticket.dto;

import jakarta.validation.constraints.NotNull;
import java.util.List;

/** Paginated list of visible tickets belonging to a project. */
public record ProjectTicketsPageResponse(
  @NotNull List<ProjectTicketListItemResponse> items,
  @NotNull Integer page,
  @NotNull Integer size,
  @NotNull Long totalItems,
  @NotNull Integer totalPages,
  @NotNull Boolean hasNext,
  @NotNull Boolean hasPrevious
) {}
