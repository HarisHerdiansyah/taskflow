package com.github.harisherdiansyah.taskflowapi.ticket.dto;

import java.util.List;
import java.util.UUID;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

public record ReorderTicketStatusesRequest(
    @NotEmpty(message = "Status order list must not be empty.")
    List<@NotNull UUID> statusIds) {
}
