package com.github.harisherdiansyah.taskflowapi.ticket;

import com.github.harisherdiansyah.taskflowapi.auth.UserPrincipal;
import com.github.harisherdiansyah.taskflowapi.common.util.ApiResponse;
import com.github.harisherdiansyah.taskflowapi.ticket.dto.CreateTicketRequest;
import com.github.harisherdiansyah.taskflowapi.ticket.dto.ProjectTicketsBoardResponse;
import com.github.harisherdiansyah.taskflowapi.ticket.dto.ProjectTicketsPageResponse;
import com.github.harisherdiansyah.taskflowapi.ticket.dto.TicketInfoResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.time.OffsetDateTime;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Exposes project-scoped ticket endpoints for listing Kanban board tickets,
 * paginated all-ticket tables, and creating new tickets under a project.
 */
@RestController
@RequestMapping("/api/projects")
@Validated
@RequiredArgsConstructor
public class ProjectTicketController {

  private final TicketService ticketService;

  /** Returns workflow columns, active sprint info, and visible active-sprint tickets for the given project. */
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

  /** Returns a paginated list of all visible tickets for the given project, including backlog, with optional filters. */
  @PreAuthorize("@projectAuth.isMember(#codePrefix, principal.id)")
  @GetMapping("/{codePrefix}/tickets/list")
  public ResponseEntity<ApiResponse<ProjectTicketsPageResponse>> getProjectTicketList(
    @PathVariable String codePrefix,
    @AuthenticationPrincipal UserPrincipal userPrincipal,
    @RequestParam(defaultValue = "0") @Min(0) int page,
    @RequestParam(defaultValue = "10") @Min(1) @Max(50) int size,
    @RequestParam(required = false) UUID sprintId,
    @RequestParam(required = false) UUID statusId,
    @RequestParam(required = false) TicketPriority priority,
    @RequestParam(required = false) OffsetDateTime dueFrom,
    @RequestParam(required = false) OffsetDateTime dueTo
  ) {
    ProjectTicketsPageResponse response = ticketService.getProjectTicketList(
      codePrefix,
      userPrincipal.getId(),
      page,
      size,
      sprintId,
      statusId,
      priority,
      dueFrom,
      dueTo
    );
    return ResponseEntity.status(HttpStatus.OK).body(
      ApiResponse.success(
        HttpStatus.OK,
        "Project ticket list retrieved.",
        response
      )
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
