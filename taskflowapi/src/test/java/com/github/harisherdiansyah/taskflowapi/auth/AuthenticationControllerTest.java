package com.github.harisherdiansyah.taskflowapi.auth;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseCookie;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.github.harisherdiansyah.taskflowapi.auth.AuthenticationService.LoginResult;
import com.github.harisherdiansyah.taskflowapi.auth.dto.ForgotPasswordRequest;
import com.github.harisherdiansyah.taskflowapi.auth.dto.LoginRequest;
import com.github.harisherdiansyah.taskflowapi.auth.dto.LoginResponse;
import com.github.harisherdiansyah.taskflowapi.auth.dto.RegisterRequest;
import com.github.harisherdiansyah.taskflowapi.auth.dto.ResendVerificationRequest;
import com.github.harisherdiansyah.taskflowapi.auth.dto.ResetPasswordRequest;
import com.github.harisherdiansyah.taskflowapi.auth.dto.VerifyEmailRequest;
import com.github.harisherdiansyah.taskflowapi.common.exception.ForbiddenException;
import com.github.harisherdiansyah.taskflowapi.common.exception.GlobalExceptionHandler;

import jakarta.servlet.http.Cookie;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

@ExtendWith(MockitoExtension.class)
class AuthenticationControllerTest {

  @Mock
  private AuthenticationService authService;

  private MockMvc mockMvc;
  private final ObjectMapper objectMapper = JsonMapper.builder().build();

  @BeforeEach
  void setUp() {
    AuthenticationController controller = new AuthenticationController(authService);
    mockMvc = MockMvcBuilders.standaloneSetup(controller)
        .setControllerAdvice(new GlobalExceptionHandler())
        .build();
  }

  @Test
  void register_returnsCreatedWhenValid() throws Exception {
    RegisterRequest request = new RegisterRequest(
        "harisdev",
        "Haris",
        "Herdiansyah",
        "haris@example.com",
        "Str0ng!Pass");
    doNothing().when(authService).register(any(RegisterRequest.class));

    mockMvc.perform(post("/api/auth/register")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(request)))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.status").value(201));
  }

  @Test
  void register_returnsBadRequestWhenValidationFails() throws Exception {
    RegisterRequest invalid = new RegisterRequest("short", "Ha", "He", "bad-email", "weak");

    mockMvc.perform(post("/api/auth/register")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(invalid)))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.errors.username").exists())
        .andExpect(jsonPath("$.errors.email").exists())
        .andExpect(jsonPath("$.errors.password").exists());
  }

  @Test
  void login_returnsAccessTokenAndSetCookieHeader() throws Exception {
    ResponseCookie cookie = ResponseCookie.from("refresh_token", "rt-value")
        .httpOnly(true)
        .path("/api/auth")
        .maxAge(Duration.ofDays(7))
        .build();
    when(authService.login(any(LoginRequest.class), nullable(String.class), anyString()))
        .thenReturn(new LoginResult(new LoginResponse("at-value"), cookie));

    mockMvc.perform(post("/api/auth/login")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(new LoginRequest("haris@example.com", "Str0ng!Pass"))))
        .andExpect(status().isOk())
        .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("refresh_token=rt-value")))
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.accessToken").value("at-value"));
  }

  @Test
  void refresh_returnsNewAccessTokenAndRotatesCookie() throws Exception {
    ResponseCookie cookie = ResponseCookie.from("refresh_token", "new-rt")
        .httpOnly(true)
        .path("/api/auth")
        .maxAge(Duration.ofDays(7))
        .build();
    when(authService.refresh(eq("old-rt"), nullable(String.class), anyString()))
        .thenReturn(new LoginResult(new LoginResponse("new-at"), cookie));

    mockMvc.perform(post("/api/auth/refresh")
            .cookie(new Cookie("refresh_token", "old-rt")))
        .andExpect(status().isOk())
        .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("refresh_token=new-rt")))
        .andExpect(jsonPath("$.data.accessToken").value("new-at"));
  }

  @Test
  void refresh_returnsForbiddenWhenSessionInvalid() throws Exception {
    when(authService.refresh(eq("revoked-rt"), nullable(String.class), anyString()))
        .thenThrow(new ForbiddenException("Refresh token session is invalid or expired."));

    mockMvc.perform(post("/api/auth/refresh")
            .cookie(new Cookie("refresh_token", "revoked-rt")))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.status").value(403))
        .andExpect(jsonPath("$.message").value("Refresh token session is invalid or expired."));
  }

  @Test
  void logout_clearsRefreshTokenCookie() throws Exception {
    ResponseCookie cleared = ResponseCookie.from("refresh_token", "")
        .httpOnly(true)
        .path("/api/auth")
        .maxAge(Duration.ZERO)
        .build();
    when(authService.logout("rt-value")).thenReturn(cleared);

    mockMvc.perform(post("/api/auth/logout")
            .cookie(new Cookie("refresh_token", "rt-value")))
        .andExpect(status().isOk())
        .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("Max-Age=0")))
        .andExpect(jsonPath("$.success").value(true));
  }

  @Test
  void forgotPassword_returnsOkWhenValidAndBadRequestWhenInvalidEmail() throws Exception {
    doNothing().when(authService).forgotPassword(any(ForgotPasswordRequest.class));

    mockMvc.perform(post("/api/auth/forgot-password")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(new ForgotPasswordRequest("haris@example.com"))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true));

    mockMvc.perform(post("/api/auth/forgot-password")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(new ForgotPasswordRequest("bad-email"))))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors.email").exists());
  }

  @Test
  void resetPassword_returnsOkWhenValidAndBadRequestWhenWeakPassword() throws Exception {
    doNothing().when(authService).resetPassword(any(ResetPasswordRequest.class));

    mockMvc.perform(post("/api/auth/reset-password")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(
                new ResetPasswordRequest("reset-token", "NewStr0ng!Pass"))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true));

    mockMvc.perform(post("/api/auth/reset-password")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(
                new ResetPasswordRequest("reset-token", "weak"))))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors.newPassword").exists());
  }

  @Test
  void verifyEmail_returnsOkWhenValidAndBadRequestWhenBlank() throws Exception {
    doNothing().when(authService).verifyEmail(any(VerifyEmailRequest.class));

    mockMvc.perform(post("/api/auth/verify-email")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(new VerifyEmailRequest("valid-token"))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true));

    mockMvc.perform(post("/api/auth/verify-email")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(new VerifyEmailRequest(""))))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors.token").exists());
  }

  @Test
  void resendVerification_returnsOkWhenValidAndBadRequestWhenInvalid() throws Exception {
    doNothing().when(authService).resendVerification(any(ResendVerificationRequest.class));

    mockMvc.perform(post("/api/auth/resend-verification")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(
                new ResendVerificationRequest("haris@example.com", "Str0ng!Pass"))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true));

    mockMvc.perform(post("/api/auth/resend-verification")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(new ResendVerificationRequest("invalid-email", ""))))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors.email").exists())
        .andExpect(jsonPath("$.errors.password").exists());
  }
}

