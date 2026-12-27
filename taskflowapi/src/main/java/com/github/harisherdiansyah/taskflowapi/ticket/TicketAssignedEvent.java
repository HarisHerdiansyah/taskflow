package com.github.harisherdiansyah.taskflowapi.ticket;

import java.time.OffsetDateTime;

/**
 * Domain event published when a ticket is assigned or reassigned to a user.
 * Carries immutable primitives/strings so listeners can dispatch emails safely
 * after transaction commit without touching lazy JPA proxies.
 */
public record TicketAssignedEvent(
  String ticketCode,
  String ticketTitle,
  String projectName,
  TicketPriority priority,
  OffsetDateTime dueDate,
  String assigneeEmail,
  String assigneeName,
  String assignedByName
) {}
