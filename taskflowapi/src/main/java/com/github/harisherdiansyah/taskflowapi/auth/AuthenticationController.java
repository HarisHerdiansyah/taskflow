package com.github.harisherdiansyah.taskflowapi.auth;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.github.harisherdiansyah.taskflowapi.auth.AuthenticationService.LoginResult;
import com.github.harisherdiansyah.taskflowapi.auth.dto.ForgotPasswordRequest;
import com.github.harisherdiansyah.taskflowapi.auth.dto.LoginRequest;
import com.github.harisherdiansyah.taskflowapi.auth.dto.LoginResponse;
import com.github.harisherdiansyah.taskflowapi.auth.dto.RegisterRequest;
import com.github.harisherdiansyah.taskflowapi.auth.dto.ResendVerificationRequest;
import com.github.harisherdiansyah.taskflowapi.auth.dto.ResetPasswordRequest;
import com.github.harisherdiansyah.taskflowapi.auth.dto.VerifyEmailRequest;
import com.github.harisherdiansyah.taskflowapi.common.util.ApiResponse;

import org.springframework.web.bind.annotation.RequestBody;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/**
 * Exposes authentication endpoints for registration, login, logout, and
 * password reset.
 */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthenticationController {
  private final AuthenticationService authService;

  @PostMapping("/register")
  public ResponseEntity<ApiResponse<Void>> register(@Valid @RequestBody RegisterRequest registerRequest) {
    authService.register(registerRequest);
    return ResponseEntity.status(HttpStatus.CREATED)
        .body(ApiResponse.success(HttpStatus.CREATED, "Register success. Email verification has been sent."));
  }

  @PostMapping("/login")
  public ResponseEntity<ApiResponse<LoginResponse>> login(
      @Valid @RequestBody LoginRequest loginRequest,
      HttpServletRequest request) {
    LoginResult result = authService.login(
        loginRequest,
        request.getHeader(HttpHeaders.USER_AGENT),
        extractClientIp(request));
    return ResponseEntity.ok()
        .header(HttpHeaders.SET_COOKIE, result.refreshTokenCookie().toString())
        .body(ApiResponse.success(HttpStatus.OK, "Login success.", result.response()));
  }

  @PostMapping("/refresh")
  public ResponseEntity<ApiResponse<LoginResponse>> refresh(
      @CookieValue(name = "refresh_token", defaultValue = "") String rt,
      HttpServletRequest request) {
    LoginResult result = authService.refresh(
        rt,
        request.getHeader(HttpHeaders.USER_AGENT),
        extractClientIp(request));
    return ResponseEntity.ok()
        .header(HttpHeaders.SET_COOKIE, result.refreshTokenCookie().toString())
        .body(ApiResponse.success(HttpStatus.OK, "New token retrieved.", result.response()));
  }

  @PostMapping("/logout")
  public ResponseEntity<ApiResponse<Void>> logout(
      @CookieValue(name = "refresh_token", defaultValue = "") String rt) {
    ResponseCookie cookie = authService.logout(rt);
    return ResponseEntity.ok()
        .header(HttpHeaders.SET_COOKIE, cookie.toString())
        .body(ApiResponse.success(HttpStatus.OK, "Logout success."));
  }

  @PostMapping("/forgot-password")
  public ResponseEntity<ApiResponse<Void>> forgotPassword(
      @Valid @RequestBody ForgotPasswordRequest forgotPasswordRequest) {
    authService.forgotPassword(forgotPasswordRequest);
    return ResponseEntity.ok(
        ApiResponse.success(HttpStatus.OK, "If the email is registered, a password reset link has been sent."));
  }

  @PostMapping("/reset-password")
  public ResponseEntity<ApiResponse<Void>> resetPassword(
      @Valid @RequestBody ResetPasswordRequest resetPasswordRequest) {
    authService.resetPassword(resetPasswordRequest);
    return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Reset password success."));
  }

  @PostMapping("/verify-email")
  public ResponseEntity<ApiResponse<Void>> verifyEmail(
      @Valid @RequestBody VerifyEmailRequest verifyEmailRequest) {
    authService.verifyEmail(verifyEmailRequest);
    return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Email verified."));
  }

  @PostMapping("/resend-verification")
  public ResponseEntity<ApiResponse<Void>> resendVerification(
      @Valid @RequestBody ResendVerificationRequest resendVerificationRequest) {
    authService.resendVerification(resendVerificationRequest);
    return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK, "Verification email sent."));
  }

  /** Extracts the client IP from {@code X-Forwarded-For} or the servlet remote address. */
  private String extractClientIp(HttpServletRequest request) {
    String forwardedFor = request.getHeader("X-Forwarded-For");
    if (forwardedFor != null && !forwardedFor.isBlank()) {
      return forwardedFor.split(",")[0].trim();
    }
    return request.getRemoteAddr();
  }
}
