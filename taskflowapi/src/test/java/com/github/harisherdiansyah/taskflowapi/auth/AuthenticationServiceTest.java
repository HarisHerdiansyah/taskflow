package com.github.harisherdiansyah.taskflowapi.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.http.ResponseCookie;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import com.github.harisherdiansyah.taskflowapi.auth.AuthenticationService.LoginResult;
import com.github.harisherdiansyah.taskflowapi.auth.dto.LoginRequest;
import com.github.harisherdiansyah.taskflowapi.auth.dto.RegisterRequest;
import com.github.harisherdiansyah.taskflowapi.auth.dto.ResetPasswordRequest;
import com.github.harisherdiansyah.taskflowapi.common.exception.DataNotFoundException;
import com.github.harisherdiansyah.taskflowapi.common.exception.DuplicateResourceException;
import com.github.harisherdiansyah.taskflowapi.common.exception.ForbiddenException;
import com.github.harisherdiansyah.taskflowapi.common.util.JwtUtil;
import com.github.harisherdiansyah.taskflowapi.user.User;

@ExtendWith(MockitoExtension.class)
class AuthenticationServiceTest {

  private static final String JWT_SECRET = "test-secret-key-that-is-definitely-at-least-32-bytes";
  private static final long ACCESS_EXP_MS = 900_000L;
  private static final long REFRESH_EXP_MS = 604_800_000L;

  @Mock
  private AuthenticationRepository authRepo;

  @Mock
  private PasswordEncoder passwordEncoder;

  @Mock
  private StringRedisTemplate redisTemplate;

  @Mock
  private ValueOperations<String, String> valueOperations;

  @Mock
  private AuthenticationManager authenticationManager;

  private JwtUtil jwtUtil;
  private AuthenticationService authService;

  @BeforeEach
  void setUp() {
    jwtUtil = new JwtUtil(JWT_SECRET, ACCESS_EXP_MS, REFRESH_EXP_MS);
    authService = new AuthenticationService(
        authRepo,
        passwordEncoder,
        redisTemplate,
        jwtUtil,
        authenticationManager);
    ReflectionTestUtils.setField(authService, "refreshTokenExpirationMs", REFRESH_EXP_MS);
    ReflectionTestUtils.setField(authService, "cookieSecure", false);
    lenient().when(redisTemplate.opsForValue()).thenReturn(valueOperations);
  }

  @Test
  void register_savesEncodedUserWhenUnique() {
    RegisterRequest request = new RegisterRequest(
        "harisdev",
        "Haris",
        "Herdiansyah",
        "haris@example.com",
        "Str0ng!Pass");

    when(authRepo.existsByUsername("harisdev")).thenReturn(false);
    when(authRepo.existsByEmail("haris@example.com")).thenReturn(false);
    when(passwordEncoder.encode("Str0ng!Pass")).thenReturn("hashed-pass");

    authService.register(request);

    ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
    verify(authRepo).save(userCaptor.capture());
    User saved = userCaptor.getValue();
    assertEquals("harisdev", saved.getUsername());
    assertEquals("haris@example.com", saved.getEmail());
    assertEquals("Haris", saved.getFirstName());
    assertEquals("Herdiansyah", saved.getLastName());
    assertEquals("hashed-pass", saved.getPassword());
  }

  @Test
  void register_throwsDuplicateResourceWhenUsernameOrEmailExists() {
    RegisterRequest request = new RegisterRequest(
        "harisdev",
        "Haris",
        "Herdiansyah",
        "haris@example.com",
        "Str0ng!Pass");

    when(authRepo.existsByUsername("harisdev")).thenReturn(true);

    assertThrows(DuplicateResourceException.class, () -> authService.register(request));
    verify(authRepo, never()).save(any());
  }

  @Test
  void login_authenticatesStoresRedisSessionAndReturnsCookie() {
    UUID userId = UUID.randomUUID();
    UserPrincipal principal = UserPrincipal.builder()
        .id(userId)
        .username("harisdev")
        .email("haris@example.com")
        .build();
    Authentication auth = new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());
    when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class))).thenReturn(auth);

    LoginResult result = authService.login(new LoginRequest("haris@example.com", "Str0ng!Pass"));

    assertNotNull(result.response().accessToken());
    var accessClaims = jwtUtil.parseAccessToken(result.response().accessToken());
    assertEquals(userId, jwtUtil.parseUserId(accessClaims));
    assertEquals("harisdev", jwtUtil.parseSubject(accessClaims));

    ResponseCookie cookie = result.refreshTokenCookie();
    assertEquals(AuthenticationService.REFRESH_TOKEN_COOKIE_NAME, cookie.getName());
    assertTrue(cookie.isHttpOnly());
    assertEquals("/api/auth", cookie.getPath());
    assertEquals(Duration.ofMillis(REFRESH_EXP_MS), cookie.getMaxAge());

    String rtJti = jwtUtil.parseRefreshToken(cookie.getValue()).getId();
    verify(valueOperations).set("auth:" + rtJti, "1", Duration.ofMillis(REFRESH_EXP_MS));
  }

  @Test
  void refresh_rotatesSessionWhenRedisKeyExists() {
    UUID userId = UUID.randomUUID();
    UserPrincipal principal = UserPrincipal.builder()
        .id(userId)
        .username("harisdev")
        .email("haris@example.com")
        .build();
    String oldRt = jwtUtil.generateRefreshToken(principal);
    String oldJti = jwtUtil.parseRefreshToken(oldRt).getId();

    when(redisTemplate.hasKey("auth:" + oldJti)).thenReturn(true);

    LoginResult result = authService.refresh(oldRt);

    verify(redisTemplate).delete("auth:" + oldJti);
    String newJti = jwtUtil.parseRefreshToken(result.refreshTokenCookie().getValue()).getId();
    verify(valueOperations).set("auth:" + newJti, "1", Duration.ofMillis(REFRESH_EXP_MS));
    assertNotNull(result.response().accessToken());
    assertEquals(userId, jwtUtil.parseUserId(jwtUtil.parseAccessToken(result.response().accessToken())));
  }

  @Test
  void refresh_throwsForbiddenWhenRedisSessionMissing() {
    UserPrincipal principal = UserPrincipal.builder()
        .username("harisdev")
        .email("haris@example.com")
        .build();
    String rt = jwtUtil.generateRefreshToken(principal);
    String jti = jwtUtil.parseRefreshToken(rt).getId();

    when(redisTemplate.hasKey("auth:" + jti)).thenReturn(false);

    assertThrows(ForbiddenException.class, () -> authService.refresh(rt));
    assertThrows(ForbiddenException.class, () -> authService.refresh(""));
    assertThrows(ForbiddenException.class, () -> authService.refresh("invalid.jwt.token"));
    verify(valueOperations, never()).set(anyString(), anyString(), any(Duration.class));
  }

  @Test
  void logout_deletesRedisSessionAndClearsCookie() {
    UserPrincipal principal = UserPrincipal.builder()
        .username("harisdev")
        .email("haris@example.com")
        .build();
    String rt = jwtUtil.generateRefreshToken(principal);
    String jti = jwtUtil.parseRefreshToken(rt).getId();

    ResponseCookie cleared = authService.logout(rt);

    verify(redisTemplate).delete("auth:" + jti);
    assertEquals("", cleared.getValue());
    assertEquals(Duration.ZERO, cleared.getMaxAge());
    assertEquals("/api/auth", cleared.getPath());
  }

  @Test
  void logout_clearsCookieEvenWhenTokenBlankOrInvalid() {
    ResponseCookie clearedFromBlank = authService.logout("");
    ResponseCookie clearedFromInvalid = authService.logout("invalid.jwt.token");

    verify(redisTemplate, never()).delete(anyString());
    assertEquals(Duration.ZERO, clearedFromBlank.getMaxAge());
    assertEquals(Duration.ZERO, clearedFromInvalid.getMaxAge());
  }

  @Test
  void resetPassword_updatesExistingUserPassword() {
    User existingUser = User.builder()
        .username("harisdev")
        .email("haris@example.com")
        .firstName("Haris")
        .lastName("Herdiansyah")
        .password("old-hash")
        .build();

    when(authRepo.findByEmail("haris@example.com")).thenReturn(Optional.of(existingUser));
    when(passwordEncoder.encode("NewStr0ng!Pass")).thenReturn("new-hash");

    authService.resetPassword(new ResetPasswordRequest("haris@example.com", "NewStr0ng!Pass"));

    assertEquals("new-hash", existingUser.getPassword());
    verify(authRepo).save(eq(existingUser));
  }

  @Test
  void resetPassword_throwsDataNotFoundWhenEmailMissing() {
    when(authRepo.findByEmail("missing@example.com")).thenReturn(Optional.empty());

    assertThrows(
        DataNotFoundException.class,
        () -> authService.resetPassword(new ResetPasswordRequest("missing@example.com", "NewStr0ng!Pass")));
    verify(authRepo, never()).save(any());
  }
}
