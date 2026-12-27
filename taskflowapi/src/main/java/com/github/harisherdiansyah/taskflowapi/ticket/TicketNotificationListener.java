package com.github.harisherdiansyah.taskflowapi.ticket;

import com.github.harisherdiansyah.taskflowapi.common.service.EmailService;
import com.github.harisherdiansyah.taskflowapi.common.service.EmailTemplates;
import com.github.harisherdiansyah.taskflowapi.common.service.SendEmailDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Dispatches asynchronous email notifications for ticket assignment events
 * after the originating database transaction commits.
 */
@Component
@RequiredArgsConstructor
public class TicketNotificationListener {

  private final EmailService emailService;

  @Value("${app.frontend-origin:http://localhost:3000}")
  private String frontendOrigin = "http://localhost:3000";

  @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
  public void onTicketAssigned(TicketAssignedEvent event) {
    String ticketLink = String.format(
      "%s/tickets/%s",
      frontendOrigin,
      event.ticketCode()
    );
    String dueDateText = event.dueDate() != null
      ? event.dueDate().toLocalDate().toString()
      : "Not set";
    String priorityText = event.priority() != null
      ? event.priority().name().toUpperCase()
      : "MEDIUM";

    String htmlContent = EmailTemplates.renderActionEmail(
      "You've been assigned a ticket",
      String.format(
        "%s assigned you to [%s] %s in project %s (Priority: %s, Due: %s).",
        event.assignedByName(),
        event.ticketCode(),
        event.ticketTitle(),
        event.projectName(),
        priorityText,
        dueDateText
      ),
      "View Ticket",
      ticketLink
    );

    emailService.sendEmail(
      new SendEmailDTO(
        event.assigneeEmail(),
        String.format(
          "Ticket Assigned: [%s] %s",
          event.ticketCode(),
          event.ticketTitle()
        ),
        htmlContent
      )
    );
  }
}
