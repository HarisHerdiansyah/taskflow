package com.github.harisherdiansyah.taskflowapi.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.startsWith;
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
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

import com.github.harisherdiansyah.taskflowapi.auth.AuthenticationService.LoginResult;
import com.github.harisherdiansyah.taskflowapi.auth.dto.ForgotPasswordRequest;
import com.github.harisherdiansyah.taskflowapi.auth.dto.LoginRequest;
import com.github.harisherdiansyah.taskflowapi.auth.dto.RegisterRequest;
import com.github.harisherdiansyah.taskflowapi.auth.dto.ResendVerificationRequest;
import com.github.harisherdiansyah.taskflowapi.auth.dto.ResetPasswordRequest;
import com.github.harisherdiansyah.taskflowapi.auth.dto.VerifyEmailRequest;
import com.github.harisherdiansyah.taskflowapi.common.exception.BadRequestException;
import com.github.harisherdiansyah.taskflowapi.common.exception.DuplicateResourceException;
import com.github.harisherdiansyah.taskflowapi.common.exception.ForbiddenException;
import com.github.harisherdiansyah.taskflowapi.common.service.EmailService;
import com.github.harisherdiansyah.taskflowapi.common.service.SendEmailDTO;
import com.github.harisherdiansyah.taskflowapi.common.util.JwtUtil;
import com.github.harisherdiansyah.taskflowapi.user.User;

@ExtendWith(MockitoExtension.class)
class AuthenticationServiceTest {

  private static final String JWT_SECRET = "test-secret-key-that-is-definitely-at-least-32-bytes";
  private static final long ACCESS_EXP_MS = 900_000L;
  private static final long REFRESH_EXP_MS = 604_800_000L;
  private static final long EMAIL_VERIFICATION_EXP_MS = 900_000L;
  private static final String FRONTEND_ORIGIN = "http://localhost:3000";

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

  @Mock
  private EmailService emailService;

  @Mock
  private TransactionTemplate transactionTemplate;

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
        authenticationManager,
        emailService,
        transactionTemplate);
    ReflectionTestUtils.setField(authService, "refreshTokenExpirationMs", REFRESH_EXP_MS);
    ReflectionTestUtils.setField(authService, "cookieSecure", false);
    ReflectionTestUtils.setField(authService, "frontendOrigin", FRONTEND_ORIGIN);
    ReflectionTestUtils.setField(authService, "emailVerificationExpirationMs", EMAIL_VERIFICATION_EXP_MS);
    lenient().when(redisTemplate.opsForValue()).thenReturn(valueOperations);
    lenient().when(transactionTemplate.execute(any())).thenAnswer(invocation -> {
      TransactionCallback<?> callback = invocation.getArgument(0);
      return callback.doInTransaction(null);
    });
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
    when(authRepo.saveAndFlush(any(User.class))).thenAnswer(invocation -> {
      User user = invocation.getArgument(0);
      user.setId(UUID.randomUUID());
      return user;
    });

    authService.register(request);

    ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
    verify(authRepo).saveAndFlush(userCaptor.capture());
    User saved = userCaptor.getValue();
    assertEquals("harisdev", saved.getUsername());
    assertEquals("haris@example.com", saved.getEmail());
    assertEquals("Haris", saved.getFirstName());
    assertEquals("Herdiansyah", saved.getLastName());
    assertEquals("hashed-pass", saved.getPassword());
    verify(valueOperations).set(
        startsWith("verification:"),
        eq(saved.getId().toString()),
        eq(Duration.ofMillis(EMAIL_VERIFICATION_EXP_MS)));
    verify(emailService).sendEmail(any(SendEmailDTO.class));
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
    verify(authRepo, never()).saveAndFlush(any());
    verify(emailService, never()).sendEmail(any());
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
  void forgotPassword_storesResetTokenAndSendsEmailWhenUserExists() {
    UUID userId = UUID.randomUUID();
    User existingUser = User.builder()
        .id(userId)
        .username("harisdev")
        .email("haris@example.com")
        .firstName("Haris")
        .lastName("Herdiansyah")
        .password("old-hash")
        .build();

    when(authRepo.findByEmail("haris@example.com")).thenReturn(Optional.of(existingUser));

    authService.forgotPassword(new ForgotPasswordRequest("haris@example.com"));

    verify(valueOperations).set(
        startsWith("password-reset:"),
        eq(userId.toString()),
        eq(Duration.ofMillis(EMAIL_VERIFICATION_EXP_MS)));
    verify(emailService).sendEmail(any(SendEmailDTO.class));
  }

  @Test
  void forgotPassword_doesNothingWhenEmailMissing() {
    when(authRepo.findByEmail("missing@example.com")).thenReturn(Optional.empty());

    authService.forgotPassword(new ForgotPasswordRequest("missing@example.com"));

    verify(valueOperations, never()).set(anyString(), anyString(), any(Duration.class));
    verify(emailService, never()).sendEmail(any());
  }

  @Test
  void resetPassword_updatesExistingUserPasswordAndDeletesToken() {
    UUID userId = UUID.randomUUID();
    String token = UUID.randomUUID().toString();
    String resetKey = "password-reset:" + token;
    User existingUser = User.builder()
        .id(userId)
        .username("harisdev")
        .email("haris@example.com")
        .firstName("Haris")
        .lastName("Herdiansyah")
        .password("old-hash")
        .build();

    when(valueOperations.get(resetKey)).thenReturn(userId.toString());
    when(authRepo.findById(userId)).thenReturn(Optional.of(existingUser));
    when(passwordEncoder.encode("NewStr0ng!Pass")).thenReturn("new-hash");

    authService.resetPassword(new ResetPasswordRequest(token, "NewStr0ng!Pass"));

    assertEquals("new-hash", existingUser.getPassword());
    verify(authRepo).save(eq(existingUser));
    verify(redisTemplate).delete(resetKey);
  }

  @Test
  void resetPassword_throwsBadRequestWhenTokenMissingOrExpired() {
    when(valueOperations.get("password-reset:expired-token")).thenReturn(null);

    assertThrows(
        BadRequestException.class,
        () -> authService.resetPassword(new ResetPasswordRequest("expired-token", "NewStr0ng!Pass")));
    verify(authRepo, never()).save(any());
    verify(redisTemplate, never()).delete(anyString());
  }

  @Test
  void verifyEmail_marksUserVerifiedAndDeletesRedisToken() {
    UUID userId = UUID.randomUUID();
    String token = UUID.randomUUID().toString();
    String key = "verification:" + token;
    User user = User.builder()
        .id(userId)
        .username("harisdev")
        .email("haris@example.com")
        .firstName("Haris")
        .lastName("Herdiansyah")
        .password("hashed-pass")
        .isVerified(false)
        .build();

    when(valueOperations.get(key)).thenReturn(userId.toString());
    when(authRepo.findById(userId)).thenReturn(Optional.of(user));

    authService.verifyEmail(new VerifyEmailRequest(token));

    assertTrue(user.isVerified());
    verify(authRepo).save(user);
    verify(redisTemplate).delete(key);
  }

  @Test
  void verifyEmail_throwsBadRequestWhenTokenMissingOrExpired() {
    when(valueOperations.get("verification:expired-token")).thenReturn(null);

    assertThrows(
        BadRequestException.class,
        () -> authService.verifyEmail(new VerifyEmailRequest("expired-token")));
    verify(authRepo, never()).save(any());
    verify(redisTemplate, never()).delete(anyString());
  }

  @Test
  void resendVerification_storesTokenAndSendsEmailWhenCredentialsMatchAndUnverified() {
    UUID userId = UUID.randomUUID();
    User user = User.builder()
        .id(userId)
        .username("harisdev")
        .email("haris@example.com")
        .firstName("Haris")
        .lastName("Herdiansyah")
        .password("hashed-pass")
        .isVerified(false)
        .build();

    when(authRepo.findByEmail("haris@example.com")).thenReturn(Optional.of(user));
    when(passwordEncoder.matches("Str0ng!Pass", "hashed-pass")).thenReturn(true);

    authService.resendVerification(new ResendVerificationRequest("haris@example.com", "Str0ng!Pass"));

    verify(valueOperations).set(
        startsWith("verification:"),
        eq(userId.toString()),
        eq(Duration.ofMillis(EMAIL_VERIFICATION_EXP_MS)));
    verify(emailService).sendEmail(any(SendEmailDTO.class));
  }

  @Test
  void resendVerification_throwsBadRequestWhenInvalidCredentialsOrAlreadyVerified() {
    User verifiedUser = User.builder()
        .id(UUID.randomUUID())
        .email("verified@example.com")
        .password("hashed-pass")
        .isVerified(true)
        .build();

    when(authRepo.findByEmail("missing@example.com")).thenReturn(Optional.empty());
    assertThrows(
        BadRequestException.class,
        () -> authService.resendVerification(new ResendVerificationRequest("missing@example.com", "Str0ng!Pass")));

    when(authRepo.findByEmail("verified@example.com")).thenReturn(Optional.of(verifiedUser));
    when(passwordEncoder.matches("Wrong!Pass", "hashed-pass")).thenReturn(false);
    assertThrows(
        BadRequestException.class,
        () -> authService.resendVerification(new ResendVerificationRequest("verified@example.com", "Wrong!Pass")));

    when(passwordEncoder.matches("Str0ng!Pass", "hashed-pass")).thenReturn(true);
    assertThrows(
        BadRequestException.class,
        () -> authService.resendVerification(new ResendVerificationRequest("verified@example.com", "Str0ng!Pass")));

    verify(emailService, never()).sendEmail(any());
  }
}
