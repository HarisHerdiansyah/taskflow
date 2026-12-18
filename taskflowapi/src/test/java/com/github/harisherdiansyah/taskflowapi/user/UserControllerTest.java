package com.github.harisherdiansyah.taskflowapi.user;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseCookie;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.github.harisherdiansyah.taskflowapi.auth.UserPrincipal;
import com.github.harisherdiansyah.taskflowapi.auth.dto.ActiveSessionResponse;
import com.github.harisherdiansyah.taskflowapi.common.exception.GlobalExceptionHandler;
import com.github.harisherdiansyah.taskflowapi.user.dto.ChangePasswordRequest;
import com.github.harisherdiansyah.taskflowapi.user.dto.UpdateProfileRequest;
import com.github.harisherdiansyah.taskflowapi.user.dto.UserProfileResponse;

import jakarta.servlet.http.Cookie;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

@ExtendWith(MockitoExtension.class)
class UserControllerTest {

  @Mock
  private UserService userService;

  private MockMvc mockMvc;
  private final ObjectMapper objectMapper = JsonMapper.builder().build();
  private UUID userId;

  @BeforeEach
  void setUp() {
    UserController controller = new UserController(userService);
    mockMvc = MockMvcBuilders.standaloneSetup(controller)
        .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
        .setControllerAdvice(new GlobalExceptionHandler())
        .build();

    userId = UUID.randomUUID();
    UserPrincipal principal = UserPrincipal.builder()
        .id(userId)
        .username("harisdev")
        .email("haris@example.com")
        .isVerified(true)
        .build();
    SecurityContextHolder.getContext().setAuthentication(
        new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
  }

  @AfterEach
  void tearDown() {
    SecurityContextHolder.clearContext();
  }

  @Test
  void getCurrentUserProfile_returnsProfile() throws Exception {
    when(userService.getProfile(userId)).thenReturn(
        new UserProfileResponse(
            userId,
            "harisdev",
            "haris@example.com",
            "Haris",
            "Herdiansyah",
            true,
            OffsetDateTime.now()));

    mockMvc.perform(get("/api/users/me"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.username").value("harisdev"))
        .andExpect(jsonPath("$.data.email").value("haris@example.com"));
  }

  @Test
  void updateProfile_updatesWhenValidAndReturnsBadRequestWhenInvalid() throws Exception {
    when(userService.updateProfile(eq(userId), any(UpdateProfileRequest.class)))
        .thenReturn(new UserProfileResponse(
            userId,
            "newharis",
            "haris@example.com",
            "Haris Updated",
            "Dev",
            true,
            OffsetDateTime.now()));

    mockMvc.perform(patch("/api/users/me")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(
                new UpdateProfileRequest("Haris Updated", "Dev", "newharis"))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.username").value("newharis"));

    mockMvc.perform(patch("/api/users/me")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(new UpdateProfileRequest("Ha", "De", "short"))))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors.firstName").exists())
        .andExpect(jsonPath("$.errors.lastName").exists())
        .andExpect(jsonPath("$.errors.username").exists());
  }

  @Test
  void changePassword_clearsCookieWhenValidAndReturnsBadRequestWhenWeak() throws Exception {
    ResponseCookie cleared = ResponseCookie.from("refresh_token", "")
        .path("/api/auth")
        .maxAge(Duration.ZERO)
        .build();
    when(userService.changePassword(eq(userId), any(ChangePasswordRequest.class))).thenReturn(cleared);

    mockMvc.perform(patch("/api/users/me/password")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(
                new ChangePasswordRequest("OldStr0ng!Pass", "NewStr0ng!Pass"))))
        .andExpect(status().isOk())
        .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("Max-Age=0")))
        .andExpect(jsonPath("$.success").value(true));

    mockMvc.perform(patch("/api/users/me/password")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(new ChangePasswordRequest("", "weak"))))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors.currentPassword").exists())
        .andExpect(jsonPath("$.errors.newPassword").exists());
  }

  @Test
  void sessionsEndpoints_listRevokeOneAndRevokeAll() throws Exception {
    when(userService.getActiveSessions(userId, "rt-cookie")).thenReturn(List.of(
        new ActiveSessionResponse("s1", "Chrome on Linux", "127.0.0.1", OffsetDateTime.now(), true, false)));
    doNothing().when(userService).revokeSession(userId, "s2");
    when(userService.revokeAllSessions(userId)).thenReturn(
        ResponseCookie.from("refresh_token", "").path("/api/auth").maxAge(Duration.ZERO).build());

    mockMvc.perform(get("/api/users/me/sessions").cookie(new Cookie("refresh_token", "rt-cookie")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data[0].sessionId").value("s1"))
        .andExpect(jsonPath("$.data[0].current").value(true));

    mockMvc.perform(delete("/api/users/me/sessions/s2"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true));

    mockMvc.perform(delete("/api/users/me/sessions"))
        .andExpect(status().isOk())
        .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("Max-Age=0")))
        .andExpect(jsonPath("$.success").value(true));
  }
}
