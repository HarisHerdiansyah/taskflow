package com.github.harisherdiansyah.taskflowapi.workflow.dto;

import java.util.List;
import java.util.UUID;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

/** Request payload defining the full ordered list of workflow status IDs. */
public record ReorderTicketStatusesRequest(
    @NotEmpty(message = "Status order list must not be empty.")
    List<@NotNull UUID> statusIds) {
}
