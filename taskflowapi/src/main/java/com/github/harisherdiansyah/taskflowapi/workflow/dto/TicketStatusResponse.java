package com.github.harisherdiansyah.taskflowapi.workflow.dto;

import java.util.UUID;

import jakarta.validation.constraints.NotNull;

/** Response payload describing a workflow status and its active ticket count. */
public record TicketStatusResponse(
    @NotNull UUID id,
    @NotNull String name,
    int sortOrder,
    boolean isDone,
    @NotNull String colorHex,
    long ticketCount) {
}
