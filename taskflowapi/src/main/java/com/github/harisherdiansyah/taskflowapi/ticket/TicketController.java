package com.github.harisherdiansyah.taskflowapi.ticket;

import com.github.harisherdiansyah.taskflowapi.auth.UserPrincipal;
import com.github.harisherdiansyah.taskflowapi.common.util.ApiResponse;
import com.github.harisherdiansyah.taskflowapi.ticket.dto.TicketInfoResponse;
import com.github.harisherdiansyah.taskflowapi.ticket.dto.UpdateTicketRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Exposes ticket-scoped endpoints for retrieving ticket details and applying
 * partial updates.
 */
@RestController
@RequestMapping("/api/tickets")
@RequiredArgsConstructor
public class TicketController {

  private final TicketService ticketService;

  /** Returns detailed ticket information for {@code ticketCode}. */
  @GetMapping("/{ticketCode}")
  public ResponseEntity<ApiResponse<TicketInfoResponse>> getTicketDetail(
    @PathVariable String ticketCode,
    @AuthenticationPrincipal UserPrincipal userPrincipal
  ) {
    TicketInfoResponse response = ticketService.getTicketDetail(
      ticketCode,
      userPrincipal.getId()
    );
    return ResponseEntity.status(HttpStatus.OK).body(
      ApiResponse.success(HttpStatus.OK, "Ticket detail retrieved.", response)
    );
  }

  /** Partially updates ticket fields or moves the ticket across workflow stages. */
  @PatchMapping("/{ticketCode}")
  public ResponseEntity<ApiResponse<TicketInfoResponse>> updateTicket(
    @PathVariable String ticketCode,
    @Valid @RequestBody UpdateTicketRequest request,
    @AuthenticationPrincipal UserPrincipal userPrincipal
  ) {
    TicketInfoResponse response = ticketService.updateTicket(
      ticketCode,
      userPrincipal.getId(),
      request
    );
    return ResponseEntity.status(HttpStatus.OK).body(
      ApiResponse.success(HttpStatus.OK, "Ticket updated.", response)
    );
  }
}
