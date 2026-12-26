package com.github.harisherdiansyah.taskflowapi.ticket;

import com.github.harisherdiansyah.taskflowapi.auth.UserPrincipal;
import com.github.harisherdiansyah.taskflowapi.common.util.ApiResponse;
import com.github.harisherdiansyah.taskflowapi.ticket.dto.CreateTicketRequest;
import com.github.harisherdiansyah.taskflowapi.ticket.dto.ProjectTicketsBoardResponse;
import com.github.harisherdiansyah.taskflowapi.ticket.dto.TicketInfoResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Exposes project-scoped ticket endpoints for listing Kanban board tickets
 * and creating new tickets under a project.
 */
@RestController
@RequestMapping("/api/projects")
@RequiredArgsConstructor
public class ProjectTicketController {

  private final TicketService ticketService;

  /** Returns workflow columns and visible tickets for the given project. */
  @PreAuthorize("@projectAuth.isMember(#codePrefix, principal.id)")
  @GetMapping("/{codePrefix}/tickets")
  public ResponseEntity<ApiResponse<ProjectTicketsBoardResponse>> getProjectTickets(
    @PathVariable String codePrefix,
    @AuthenticationPrincipal UserPrincipal userPrincipal
  ) {
    ProjectTicketsBoardResponse response = ticketService.getProjectTickets(
      codePrefix,
      userPrincipal.getId()
    );
    return ResponseEntity.status(HttpStatus.OK).body(
      ApiResponse.success(HttpStatus.OK, "Project tickets retrieved.", response)
    );
  }

  /** Creates a new ticket in the active project matching {@code codePrefix}. */
  @PreAuthorize("@projectAuth.isMemberAndActive(#codePrefix, principal.id)")
  @PostMapping("/{codePrefix}/tickets")
  public ResponseEntity<ApiResponse<TicketInfoResponse>> createTicket(
    @PathVariable String codePrefix,
    @Valid @RequestBody CreateTicketRequest request,
    @AuthenticationPrincipal UserPrincipal userPrincipal
  ) {
    TicketInfoResponse response = ticketService.createTicket(
      codePrefix,
      userPrincipal.getId(),
      request
    );
    return ResponseEntity.status(HttpStatus.CREATED).body(
      ApiResponse.success(HttpStatus.CREATED, "Ticket created.", response)
    );
  }
}
