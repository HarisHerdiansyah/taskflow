package com.github.harisherdiansyah.taskflowapi.ticket;

import com.github.harisherdiansyah.taskflowapi.auth.UserPrincipal;
import com.github.harisherdiansyah.taskflowapi.common.util.ApiResponse;
import com.github.harisherdiansyah.taskflowapi.ticket.dto.CommentRequest;
import com.github.harisherdiansyah.taskflowapi.ticket.dto.CommentResponse;
import com.github.harisherdiansyah.taskflowapi.ticket.dto.MyTicketsPageResponse;
import com.github.harisherdiansyah.taskflowapi.ticket.dto.TicketInfoResponse;
import com.github.harisherdiansyah.taskflowapi.ticket.dto.UpdateTicketRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Exposes ticket-scoped endpoints for retrieving ticket details and applying
 * partial updates.
 */
@RestController
@RequestMapping("/api/tickets")
@Validated
@RequiredArgsConstructor
public class TicketController {

  private final TicketService ticketService;

  /** Returns a paginated list of active (non-done) tickets assigned to the authenticated user. */
  @GetMapping("/me")
  public ResponseEntity<ApiResponse<MyTicketsPageResponse>> getMyActiveTickets(
    @AuthenticationPrincipal UserPrincipal userPrincipal,
    @RequestParam(defaultValue = "0") @Min(0) int page,
    @RequestParam(defaultValue = "10") @Min(1) @Max(50) int size
  ) {
    MyTicketsPageResponse response = ticketService.getMyActiveTickets(
      userPrincipal.getId(),
      page,
      size
    );
    return ResponseEntity.status(HttpStatus.OK).body(
      ApiResponse.success(HttpStatus.OK, "Active tickets retrieved.", response)
    );
  }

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

  @GetMapping("/{ticketCode}/comments")
  public ResponseEntity<ApiResponse<List<CommentResponse>>> getTicketComments(
    @PathVariable String ticketCode,
    @AuthenticationPrincipal UserPrincipal userPrincipal
  ) {
    List<CommentResponse> comments = ticketService.getTicketComments(
      ticketCode,
      userPrincipal.getId()
    );
    return ResponseEntity.status(HttpStatus.OK).body(
      ApiResponse.success(HttpStatus.OK, "Ticket comments retrieved.", comments)
    );
  }

  @PostMapping("/{ticketCode}/comments")
  public ResponseEntity<ApiResponse<CommentResponse>> createTicketComment(
    @PathVariable String ticketCode,
    @Valid @RequestBody CommentRequest request,
    @AuthenticationPrincipal UserPrincipal userPrincipal
  ) {
    CommentResponse comment = ticketService.createTicketComment(
      ticketCode,
      request,
      userPrincipal.getId()
    );
    return ResponseEntity.status(HttpStatus.CREATED).body(
      ApiResponse.success(HttpStatus.CREATED, "Comment created.", comment)
    );
  }

  @PatchMapping("/{ticketCode}/comments/{commentId}")
  public ResponseEntity<ApiResponse<CommentResponse>> updateTicketComment(
    @PathVariable String ticketCode,
    @PathVariable UUID commentId,
    @Valid @RequestBody CommentRequest request,
    @AuthenticationPrincipal UserPrincipal userPrincipal
  ) {
    CommentResponse comment = ticketService.updateTicketComment(
      ticketCode,
      commentId,
      request,
      userPrincipal.getId()
    );
    return ResponseEntity.status(HttpStatus.OK).body(
      ApiResponse.success(HttpStatus.OK, "Comment updated.", comment)
    );
  }
}
