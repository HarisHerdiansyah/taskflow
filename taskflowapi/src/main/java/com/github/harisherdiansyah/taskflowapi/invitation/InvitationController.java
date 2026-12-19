package com.github.harisherdiansyah.taskflowapi.invitation;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.github.harisherdiansyah.taskflowapi.auth.UserPrincipal;
import com.github.harisherdiansyah.taskflowapi.common.util.ApiResponse;
import com.github.harisherdiansyah.taskflowapi.invitation.dto.AcceptInvitationResponse;
import com.github.harisherdiansyah.taskflowapi.invitation.dto.InvitationInfoResponse;

import lombok.RequiredArgsConstructor;

/**
 * Exposes token-based invitation endpoints for invitees to inspect, accept, or
 * decline a project invitation.
 */
@RestController
@RequestMapping("/api/invitations")
@RequiredArgsConstructor
public class InvitationController {
  private final InvitationService invitationService;

  /**
   * Returns public invitation details for the given {@code token}, including
   * computed status ({@code Declined}, {@code Active}, or {@code Expired}).
   */
  @GetMapping("/{token}")
  public ResponseEntity<ApiResponse<InvitationInfoResponse>> getInvitationInfo(@PathVariable String token) {
    InvitationInfoResponse response = invitationService.getInvitationInfo(token);
    return ResponseEntity.status(HttpStatus.OK)
        .body(ApiResponse.success(HttpStatus.OK, "Invitation info retrieved.", response));
  }

  /**
   * Accepts an active invitation for the authenticated user, removes the
   * invitation record, and returns the joined project's {@code codePrefix}.
   */
  @PostMapping("/{token}/accept")
  public ResponseEntity<ApiResponse<AcceptInvitationResponse>> acceptInvitation(
      @PathVariable String token,
      @AuthenticationPrincipal UserPrincipal userPrincipal) {
    AcceptInvitationResponse response = invitationService.acceptInvitation(
        token, userPrincipal.getId(), userPrincipal.getEmail());
    return ResponseEntity.status(HttpStatus.OK)
        .body(ApiResponse.success(HttpStatus.OK, "Invitation accepted.", response));
  }

  /**
   * Declines an active invitation for the authenticated user while retaining
   * the record with status {@code declined}.
   */
  @PostMapping("/{token}/decline")
  public ResponseEntity<ApiResponse<Void>> declineInvitation(
      @PathVariable String token,
      @AuthenticationPrincipal UserPrincipal userPrincipal) {
    invitationService.declineInvitation(token, userPrincipal.getEmail());
    return ResponseEntity.status(HttpStatus.OK)
        .body(ApiResponse.success(HttpStatus.OK, "Invitation declined."));
  }
}
