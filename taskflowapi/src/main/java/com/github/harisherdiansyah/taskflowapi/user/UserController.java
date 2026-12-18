package com.github.harisherdiansyah.taskflowapi.user;

import java.util.List;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.github.harisherdiansyah.taskflowapi.auth.AuthenticationService;
import com.github.harisherdiansyah.taskflowapi.auth.UserPrincipal;
import com.github.harisherdiansyah.taskflowapi.auth.dto.ActiveSessionResponse;
import com.github.harisherdiansyah.taskflowapi.common.util.ApiResponse;
import com.github.harisherdiansyah.taskflowapi.user.dto.ChangePasswordRequest;
import com.github.harisherdiansyah.taskflowapi.user.dto.UpdateProfileRequest;
import com.github.harisherdiansyah.taskflowapi.user.dto.UserProfileResponse;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/**
 * Exposes authenticated endpoints for viewing and updating the active user's
 * profile, password, and active sessions.
 */
@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {
  private final UserService userService;

  @GetMapping("/me")
  public ResponseEntity<ApiResponse<UserProfileResponse>> getCurrentUserProfile(
      @AuthenticationPrincipal UserPrincipal userPrincipal) {
    UserProfileResponse response = userService.getProfile(userPrincipal.getId());
    return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "User profile retrieved.", response));
  }

  @PatchMapping("/me")
  public ResponseEntity<ApiResponse<UserProfileResponse>> updateProfile(
      @AuthenticationPrincipal UserPrincipal userPrincipal,
      @Valid @RequestBody UpdateProfileRequest request) {
    UserProfileResponse response = userService.updateProfile(userPrincipal.getId(), request);
    return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Profile updated.", response));
  }

  @PatchMapping("/me/password")
  public ResponseEntity<ApiResponse<Void>> changePassword(
      @AuthenticationPrincipal UserPrincipal userPrincipal,
      @Valid @RequestBody ChangePasswordRequest request) {
    ResponseCookie clearedCookie = userService.changePassword(userPrincipal.getId(), request);
    return ResponseEntity.ok()
        .header(HttpHeaders.SET_COOKIE, clearedCookie.toString())
        .body(ApiResponse.success(HttpStatus.OK, "Password updated."));
  }

  @GetMapping("/me/sessions")
  public ResponseEntity<ApiResponse<List<ActiveSessionResponse>>> getActiveSessions(
      @AuthenticationPrincipal UserPrincipal userPrincipal,
      @CookieValue(name = AuthenticationService.REFRESH_TOKEN_COOKIE_NAME, defaultValue = "") String rt) {
    List<ActiveSessionResponse> sessions = userService.getActiveSessions(userPrincipal.getId(), rt);
    return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Active sessions retrieved.", sessions));
  }

  @DeleteMapping("/me/sessions/{sessionId}")
  public ResponseEntity<ApiResponse<Void>> revokeSession(
      @AuthenticationPrincipal UserPrincipal userPrincipal,
      @PathVariable String sessionId) {
    userService.revokeSession(userPrincipal.getId(), sessionId);
    return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Session revoked."));
  }

  @DeleteMapping("/me/sessions")
  public ResponseEntity<ApiResponse<Void>> revokeAllSessions(
      @AuthenticationPrincipal UserPrincipal userPrincipal) {
    ResponseCookie clearedCookie = userService.revokeAllSessions(userPrincipal.getId());
    return ResponseEntity.ok()
        .header(HttpHeaders.SET_COOKIE, clearedCookie.toString())
        .body(ApiResponse.success(HttpStatus.OK, "All sessions revoked."));
  }
}
