package com.github.harisherdiansyah.taskflowapi.ticket;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.github.harisherdiansyah.taskflowapi.auth.UserPrincipal;
import com.github.harisherdiansyah.taskflowapi.common.util.ApiResponse;
import com.github.harisherdiansyah.taskflowapi.project.RequireActiveProject;
import com.github.harisherdiansyah.taskflowapi.ticket.dto.CreateTicketStatusRequest;
import com.github.harisherdiansyah.taskflowapi.ticket.dto.ReorderTicketStatusesRequest;
import com.github.harisherdiansyah.taskflowapi.ticket.dto.TicketStatusResponse;
import com.github.harisherdiansyah.taskflowapi.ticket.dto.UpdateTicketStatusRequest;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/**
 * Exposes workflow stage ({@link TicketStatus}) management endpoints scoped to
 * a project.
 */
@RestController
@RequestMapping("/api/projects/{codePrefix}/statuses")
@RequiredArgsConstructor
public class TicketStatusController {
  private final TicketStatusService ticketStatusService;

  @GetMapping
  public ResponseEntity<ApiResponse<List<TicketStatusResponse>>> getTicketStatuses(
      @PathVariable String codePrefix,
      @AuthenticationPrincipal UserPrincipal userPrincipal) {
    List<TicketStatusResponse> statuses = ticketStatusService.getStatuses(codePrefix, userPrincipal.getId());
    return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Workflow statuses retrieved.", statuses));
  }

  @RequireActiveProject
  @PostMapping
  public ResponseEntity<ApiResponse<TicketStatusResponse>> createTicketStatus(
      @PathVariable String codePrefix,
      @Valid @RequestBody CreateTicketStatusRequest request,
      @AuthenticationPrincipal UserPrincipal userPrincipal) {
    TicketStatusResponse created = ticketStatusService.createStatus(codePrefix, userPrincipal.getId(), request);
    return ResponseEntity.status(HttpStatus.CREATED)
        .body(ApiResponse.success(HttpStatus.CREATED, "Workflow status created.", created));
  }

  @RequireActiveProject
  @PatchMapping("/{statusId}")
  public ResponseEntity<ApiResponse<TicketStatusResponse>> updateTicketStatus(
      @PathVariable String codePrefix,
      @PathVariable UUID statusId,
      @Valid @RequestBody UpdateTicketStatusRequest request,
      @AuthenticationPrincipal UserPrincipal userPrincipal) {
    TicketStatusResponse updated = ticketStatusService.updateStatus(
        codePrefix,
        statusId,
        userPrincipal.getId(),
        request);
    return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Workflow status updated.", updated));
  }

  @RequireActiveProject
  @PutMapping("/reorder")
  public ResponseEntity<ApiResponse<List<TicketStatusResponse>>> reorderTicketStatuses(
      @PathVariable String codePrefix,
      @Valid @RequestBody ReorderTicketStatusesRequest request,
      @AuthenticationPrincipal UserPrincipal userPrincipal) {
    List<TicketStatusResponse> reordered = ticketStatusService.reorderStatuses(
        codePrefix,
        userPrincipal.getId(),
        request);
    return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Workflow statuses reordered.", reordered));
  }

  @RequireActiveProject
  @DeleteMapping("/{statusId}")
  public ResponseEntity<ApiResponse<Void>> deleteTicketStatus(
      @PathVariable String codePrefix,
      @PathVariable UUID statusId,
      @RequestParam(required = false) UUID targetStatusId,
      @AuthenticationPrincipal UserPrincipal userPrincipal) {
    ticketStatusService.deleteStatus(codePrefix, statusId, targetStatusId, userPrincipal.getId());
    return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Workflow status deleted."));
  }
}
