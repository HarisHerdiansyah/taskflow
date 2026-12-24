package com.github.harisherdiansyah.taskflowapi.workflow;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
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

import com.github.harisherdiansyah.taskflowapi.common.util.ApiResponse;
import com.github.harisherdiansyah.taskflowapi.workflow.dto.CreateTicketStatusRequest;
import com.github.harisherdiansyah.taskflowapi.workflow.dto.ReorderTicketStatusesRequest;
import com.github.harisherdiansyah.taskflowapi.workflow.dto.TicketStatusResponse;
import com.github.harisherdiansyah.taskflowapi.workflow.dto.UpdateTicketStatusRequest;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/**
 * Exposes project workflow stage ({@link TicketStatus}) management endpoints
 * under {@code /api/workflows}.
 */
@RestController
@RequestMapping("/api/workflows")
@RequiredArgsConstructor
public class WorkflowController {
  private final WorkflowService workflowService;

  @PreAuthorize("@projectAuth.isMember(#codePrefix, principal.id)")
  @GetMapping("/{codePrefix}")
  public ResponseEntity<ApiResponse<List<TicketStatusResponse>>> getTicketStatuses(
      @PathVariable String codePrefix) {
    List<TicketStatusResponse> statuses = workflowService.getStatuses(codePrefix);
    return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Workflow statuses retrieved.", statuses));
  }

  @PreAuthorize("@projectAuth.isAdminAndActive(#codePrefix, principal.id)")
  @PostMapping("/{codePrefix}")
  public ResponseEntity<ApiResponse<TicketStatusResponse>> createTicketStatus(
      @PathVariable String codePrefix,
      @Valid @RequestBody CreateTicketStatusRequest request) {
    TicketStatusResponse created = workflowService.createStatus(codePrefix, request);
    return ResponseEntity.status(HttpStatus.CREATED)
        .body(ApiResponse.success(HttpStatus.CREATED, "Workflow status created.", created));
  }

  @PreAuthorize("@projectAuth.isAdminAndActive(#codePrefix, principal.id)")
  @PatchMapping("/{codePrefix}/{statusId}")
  public ResponseEntity<ApiResponse<TicketStatusResponse>> updateTicketStatus(
      @PathVariable String codePrefix,
      @PathVariable UUID statusId,
      @Valid @RequestBody UpdateTicketStatusRequest request) {
    TicketStatusResponse updated = workflowService.updateStatus(
        codePrefix,
        statusId,
        request);
    return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Workflow status updated.", updated));
  }

  @PreAuthorize("@projectAuth.isAdminAndActive(#codePrefix, principal.id)")
  @PutMapping("/{codePrefix}/reorder")
  public ResponseEntity<ApiResponse<List<TicketStatusResponse>>> reorderTicketStatuses(
      @PathVariable String codePrefix,
      @Valid @RequestBody ReorderTicketStatusesRequest request) {
    List<TicketStatusResponse> reordered = workflowService.reorderStatuses(
        codePrefix,
        request);
    return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Workflow statuses reordered.", reordered));
  }

  @PreAuthorize("@projectAuth.isAdminAndActive(#codePrefix, principal.id)")
  @DeleteMapping("/{codePrefix}/{statusId}")
  public ResponseEntity<ApiResponse<Void>> deleteTicketStatus(
      @PathVariable String codePrefix,
      @PathVariable UUID statusId,
      @RequestParam(required = false) UUID targetStatusId) {
    workflowService.deleteStatus(codePrefix, statusId, targetStatusId);
    return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Workflow status deleted."));
  }
}
