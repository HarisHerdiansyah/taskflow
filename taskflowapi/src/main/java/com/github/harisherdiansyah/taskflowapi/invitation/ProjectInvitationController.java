package com.github.harisherdiansyah.taskflowapi.invitation;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.github.harisherdiansyah.taskflowapi.auth.UserPrincipal;
import com.github.harisherdiansyah.taskflowapi.common.util.ApiResponse;
import com.github.harisherdiansyah.taskflowapi.invitation.dto.CreateInvitationRequest;
import com.github.harisherdiansyah.taskflowapi.invitation.dto.InvitationResponse;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/**
 * Exposes project-scoped invitation management endpoints for admins and
 * maintainers.
 */
@RestController
@RequestMapping("/api/projects")
@RequiredArgsConstructor
public class ProjectInvitationController {
  private final InvitationService invitationService;

  /** Lists all invitations for the project matching {@code codePrefix}. */
  @PreAuthorize("@projectAuth.hasAnyRole(#codePrefix, principal.id, 'admin', 'maintainer')")
  @GetMapping("/{codePrefix}/invitations")
  public ResponseEntity<ApiResponse<List<InvitationResponse>>> getProjectInvitations(@PathVariable String codePrefix) {
    List<InvitationResponse> response = invitationService.getInvitationList(codePrefix);
    return ResponseEntity.status(HttpStatus.OK)
        .body(ApiResponse.success(HttpStatus.OK, "Project invitations retrieved.", response));
  }

  /** Sends a new email invitation to join the project. */
  @PreAuthorize("@projectAuth.hasAnyRoleAndActive(#codePrefix, principal.id, 'admin', 'maintainer')")
  @PostMapping("/{codePrefix}/invitations")
  public ResponseEntity<ApiResponse<Void>> inviteProjectMember(
      @PathVariable String codePrefix,
      @Valid @RequestBody CreateInvitationRequest invitationRequest,
      @AuthenticationPrincipal UserPrincipal userPrincipal) {
    invitationService.createInvitation(invitationRequest, codePrefix, userPrincipal.getId());
    return ResponseEntity.status(HttpStatus.CREATED)
        .body(ApiResponse.success(HttpStatus.CREATED, "Project invitation sent."));
  }

  /** Manually cancels or removes an invitation belonging to the project. */
  @PreAuthorize("@projectAuth.hasAnyRoleAndActive(#codePrefix, principal.id, 'admin', 'maintainer')")
  @DeleteMapping("/{codePrefix}/invitations/{invitationId}")
  public ResponseEntity<ApiResponse<Void>> cancelProjectInvitation(
      @PathVariable String codePrefix,
      @PathVariable UUID invitationId) {
    invitationService.deleteInvitation(codePrefix, invitationId);
    return ResponseEntity.status(HttpStatus.OK)
        .body(ApiResponse.success(HttpStatus.OK, "Project invitation cancelled."));
  }
}
