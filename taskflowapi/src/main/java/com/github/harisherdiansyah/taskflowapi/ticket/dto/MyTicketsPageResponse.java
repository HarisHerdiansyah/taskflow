package com.github.harisherdiansyah.taskflowapi.ticket.dto;

import jakarta.validation.constraints.NotNull;
import java.util.List;

/** Paginated list of active tickets assigned to the authenticated user. */
public record MyTicketsPageResponse(
  @NotNull List<MyTicketResponse> items,
  @NotNull Integer page,
  @NotNull Integer size,
  @NotNull Long totalItems,
  @NotNull Integer totalPages,
  @NotNull Boolean hasNext,
  @NotNull Boolean hasPrevious
) {}
