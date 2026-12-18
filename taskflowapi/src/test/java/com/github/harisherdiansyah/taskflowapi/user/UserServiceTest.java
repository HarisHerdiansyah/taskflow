package com.github.harisherdiansyah.taskflowapi.user;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseCookie;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.github.harisherdiansyah.taskflowapi.auth.AuthenticationService;
import com.github.harisherdiansyah.taskflowapi.auth.dto.ActiveSessionResponse;
import com.github.harisherdiansyah.taskflowapi.common.exception.BadRequestException;
import com.github.harisherdiansyah.taskflowapi.common.exception.DataNotFoundException;
import com.github.harisherdiansyah.taskflowapi.common.exception.DuplicateResourceException;
import com.github.harisherdiansyah.taskflowapi.user.dto.ChangePasswordRequest;
import com.github.harisherdiansyah.taskflowapi.user.dto.UpdateProfileRequest;
import com.github.harisherdiansyah.taskflowapi.user.dto.UserProfileResponse;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

  @Mock
  private UserRepository userRepo;

  @Mock
  private PasswordEncoder passwordEncoder;

  @Mock
  private AuthenticationService authService;

  private UserService userService;

  @BeforeEach
  void setUp() {
    userService = new UserService(userRepo, passwordEncoder, authService);
  }

  @Test
  void getProfile_returnsProfileWhenUserExistsAndThrowsWhenMissing() {
    UUID userId = UUID.randomUUID();
    OffsetDateTime createdAt = OffsetDateTime.now();
    User user = User.builder()
        .id(userId)
        .username("harisdev")
        .email("haris@example.com")
        .firstName("Haris")
        .lastName("Herdiansyah")
        .isVerified(true)
        .createdAt(createdAt)
        .build();

    when(userRepo.findById(any()))
        .thenAnswer(inv -> inv.getArgument(0).equals(userId) ? Optional.of(user) : Optional.empty());

    UserProfileResponse profile = userService.getProfile(userId);
    assertEquals(userId, profile.id());
    assertEquals("harisdev", profile.username());
    assertEquals("haris@example.com", profile.email());
    assertTrue(profile.isVerified());

    assertThrows(DataNotFoundException.class, () -> userService.getProfile(UUID.randomUUID()));
  }

  @Test
  void updateProfile_updatesFieldsWhenUsernameAvailableAndThrowsWhenTaken() {
    UUID userId = UUID.randomUUID();
    User user = User.builder()
        .id(userId)
        .username("harisdev")
        .email("haris@example.com")
        .firstName("Haris")
        .lastName("Herdiansyah")
        .isVerified(true)
        .createdAt(OffsetDateTime.now())
        .build();

    when(userRepo.existsByUsernameAndIdNot("newharis", userId)).thenReturn(false);
    when(userRepo.findById(userId)).thenReturn(Optional.of(user));
    when(userRepo.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

    UserProfileResponse updated = userService.updateProfile(
        userId,
        new UpdateProfileRequest("Haris Updated", "Dev", "newharis"));

    assertEquals("Haris Updated", updated.firstName());
    assertEquals("Dev", updated.lastName());
    assertEquals("newharis", updated.username());

    when(userRepo.existsByUsernameAndIdNot("takenuser", userId)).thenReturn(true);
    assertThrows(
        DuplicateResourceException.class,
        () -> userService.updateProfile(userId, new UpdateProfileRequest("Haris", "Dev", "takenuser")));
  }

  @Test
  void changePassword_updatesPasswordAndRevokesAllSessionsWhenCurrentMatches() {
    UUID userId = UUID.randomUUID();
    User user = User.builder()
        .id(userId)
        .username("harisdev")
        .email("haris@example.com")
        .password("old-hash")
        .build();
    ResponseCookie clearedCookie = ResponseCookie.from("refresh_token", "")
        .maxAge(Duration.ZERO)
        .path("/api/auth")
        .build();

    when(userRepo.findById(userId)).thenReturn(Optional.of(user));
    when(passwordEncoder.matches("Wrong!Pass", "old-hash")).thenReturn(false);

    assertThrows(
        BadRequestException.class,
        () -> userService.changePassword(userId, new ChangePasswordRequest("Wrong!Pass", "NewStr0ng!Pass")));
    verify(userRepo, never()).save(any());

    when(passwordEncoder.matches("OldStr0ng!Pass", "old-hash")).thenReturn(true);
    when(passwordEncoder.encode("NewStr0ng!Pass")).thenReturn("new-hash");
    when(authService.buildClearedRefreshCookie()).thenReturn(clearedCookie);

    ResponseCookie result = userService.changePassword(
        userId,
        new ChangePasswordRequest("OldStr0ng!Pass", "NewStr0ng!Pass"));

    assertEquals("new-hash", user.getPassword());
    assertEquals(Duration.ZERO, result.getMaxAge());
    verify(userRepo).save(user);
    verify(authService).revokeAllSessions(userId);
  }

  @Test
  void sessionMethods_delegateToAuthenticationService() {
    UUID userId = UUID.randomUUID();
    List<ActiveSessionResponse> expected = List.of(
        new ActiveSessionResponse("s1", "Chrome on Linux", "127.0.0.1", OffsetDateTime.now(), true, false));
    ResponseCookie clearedCookie = ResponseCookie.from("refresh_token", "").maxAge(Duration.ZERO).build();

    when(authService.getActiveSessions(userId, "session-1")).thenReturn(expected);
    when(authService.buildClearedRefreshCookie()).thenReturn(clearedCookie);

    assertEquals(expected, userService.getActiveSessions(userId, "session-1"));

    userService.revokeSession(userId, "s1");
    verify(authService).revokeSession(userId, "s1");

    ResponseCookie revokedCookie = userService.revokeAllSessions(userId);
    assertEquals(Duration.ZERO, revokedCookie.getMaxAge());
    verify(authService).revokeAllSessions(userId);
  }
}
