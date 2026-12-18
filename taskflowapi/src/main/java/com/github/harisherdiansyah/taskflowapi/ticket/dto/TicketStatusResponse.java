package com.github.harisherdiansyah.taskflowapi.ticket.dto;

import java.util.UUID;

import jakarta.validation.constraints.NotNull;

public record TicketStatusResponse(
    @NotNull UUID id,
    @NotNull String name,
    int sortOrder,
    boolean isDone,
    @NotNull String colorHex,
    long ticketCount) {
}
