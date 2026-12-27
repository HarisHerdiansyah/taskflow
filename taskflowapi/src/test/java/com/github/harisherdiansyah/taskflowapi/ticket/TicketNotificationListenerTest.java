package com.github.harisherdiansyah.taskflowapi.ticket;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;

import com.github.harisherdiansyah.taskflowapi.common.service.EmailService;
import com.github.harisherdiansyah.taskflowapi.common.service.SendEmailDTO;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class TicketNotificationListenerTest {

  @Mock
  private EmailService emailService;

  @Test
  void onTicketAssigned_rendersEscapedActionEmailAndDispatchesAsynchronously() {
    TicketNotificationListener listener = new TicketNotificationListener(
      emailService
    );
    TicketAssignedEvent event = new TicketAssignedEvent(
      "TF-1",
      "Fix <Auth> & Sync",
      "Taskflow & Co",
      TicketPriority.high,
      OffsetDateTime.of(2026, 12, 31, 16, 59, 59, 0, ZoneOffset.UTC),
      "john@example.com",
      "John Member",
      "Jane Admin"
    );

    listener.onTicketAssigned(event);

    ArgumentCaptor<SendEmailDTO> emailCaptor = ArgumentCaptor.forClass(
      SendEmailDTO.class
    );
    verify(emailService).sendEmail(emailCaptor.capture());

    SendEmailDTO sent = emailCaptor.getValue();
    assertEquals("john@example.com", sent.to());
    assertEquals("Ticket Assigned: [TF-1] Fix <Auth> & Sync", sent.subject());
    assertTrue(sent.content().contains("http://localhost:3000/tickets/TF-1"));
    assertTrue(sent.content().contains("View Ticket"));
    assertTrue(sent.content().contains("Jane Admin"));
    assertTrue(sent.content().contains("&lt;Auth&gt; &amp; Sync"));
    assertTrue(sent.content().contains("Taskflow &amp; Co"));
    assertTrue(sent.content().contains("HIGH"));
    assertTrue(sent.content().contains("2026-12-31"));
  }
}
