package com.github.harisherdiansyah.taskflowapi.auth;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.ResponseCookie;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.StringUtils;

import com.github.harisherdiansyah.taskflowapi.auth.dto.ActiveSessionResponse;
import com.github.harisherdiansyah.taskflowapi.auth.dto.ForgotPasswordRequest;
import com.github.harisherdiansyah.taskflowapi.auth.dto.LoginRequest;
import com.github.harisherdiansyah.taskflowapi.auth.dto.LoginResponse;
import com.github.harisherdiansyah.taskflowapi.auth.dto.RegisterRequest;
import com.github.harisherdiansyah.taskflowapi.auth.dto.ResendVerificationRequest;
import com.github.harisherdiansyah.taskflowapi.auth.dto.ResetPasswordRequest;
import com.github.harisherdiansyah.taskflowapi.auth.dto.VerifyEmailRequest;
import com.github.harisherdiansyah.taskflowapi.common.exception.BadRequestException;
import com.github.harisherdiansyah.taskflowapi.common.exception.DataNotFoundException;
import com.github.harisherdiansyah.taskflowapi.common.exception.DuplicateResourceException;
import com.github.harisherdiansyah.taskflowapi.common.exception.ForbiddenException;
import com.github.harisherdiansyah.taskflowapi.common.service.EmailService;
import com.github.harisherdiansyah.taskflowapi.common.service.SendEmailDTO;
import com.github.harisherdiansyah.taskflowapi.common.util.JwtUtil;
import com.github.harisherdiansyah.taskflowapi.user.User;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class AuthenticationService {
  public static final String REFRESH_TOKEN_COOKIE_NAME = "refresh_token";
  private static final String SESSION_KEY_PREFIX = "auth";
  private static final String USER_SESSIONS_KEY_PREFIX = "user-sessions";
  private static final String VERIFICATION_KEY_PREFIX = "verification";
  private static final String VERIFICATION_COOLDOWN_KEY_PREFIX = "verification-cooldown";
  private static final String PASSWORD_RESET_KEY_PREFIX = "password-reset";

  @Value("${app.jwt.refresh-token-expiration-ms}")
  private long refreshTokenExpirationMs;

  @Value("${app.cookie.secure:false}")
  private boolean cookieSecure;

  @Value("${app.frontend-origin}")
  private String frontendOrigin;

  @Value("${app.auth.email-token-expiration-ms}")
  private long emailTokenExpirationMs;

  @Value("${app.auth.resend-verification-cooldown-ms:60000}")
  private long resendVerificationCooldownMs;

  private final AuthenticationRepository authRepo;
  private final PasswordEncoder passwordEncoder;
  private final StringRedisTemplate redisTemplate;
  private final JwtUtil jwtUtil;
  private final AuthenticationManager authenticationManager;
  private final EmailService emailService;
  private final TransactionTemplate transactionTemplate;

  public record LoginResult(LoginResponse response, ResponseCookie refreshTokenCookie) {
  }

  /**
   * Registers a new unverified user in a committed transaction, then dispatches
   * an asynchronous verification email.
   */
  public void register(RegisterRequest registerRequest) {
    String token = transactionTemplate.execute(status -> saveForRegister(registerRequest));
    sendVerificationEmail(registerRequest.email(), token);
  }

  /**
   * Marks the user matching the Redis verification token as verified and deletes
   * the one-time token.
   */
  @Transactional
  public void verifyEmail(VerifyEmailRequest verifyEmailRequest) {
    String verificationKey = buildTokenKey(VERIFICATION_KEY_PREFIX, verifyEmailRequest.token());
    User user = findUserByTokenKey(verificationKey, "Token is already invalid.");

    if (!user.isVerified()) {
      user.setVerified(true);
      authRepo.save(user);
    }

    redisTemplate.delete(verificationKey);
  }

  /**
   * Validates credentials for an unverified account, enforces the Redis resend
   * cooldown, and issues a fresh verification token email.
   */
  public void resendVerification(ResendVerificationRequest resendVerificationRequest) {
    String email = resendVerificationRequest.email();
    User user = authRepo.findByEmail(email)
        .orElseThrow(() -> new BadRequestException("Invalid email or password."));

    String rawPassword = resendVerificationRequest.password();
    if (!passwordEncoder.matches(rawPassword, user.getPassword())) {
      throw new BadRequestException("Invalid email or password.");
    }

    if (user.isVerified()) {
      throw new BadRequestException("Email is already verified.");
    }

    String cooldownKey = buildTokenKey(VERIFICATION_COOLDOWN_KEY_PREFIX, user.getId().toString());
    Boolean allowed = redisTemplate.opsForValue().setIfAbsent(
        cooldownKey,
        "1",
        Duration.ofMillis(resendVerificationCooldownMs));
    if (!Boolean.TRUE.equals(allowed)) {
      throw new BadRequestException("Please wait before requesting another verification email.");
    }

    String token = storeUserToken(VERIFICATION_KEY_PREFIX, user.getId());
    sendVerificationEmail(email, token);
  }

  /**
   * Authenticates email/password via Spring Security and creates a new Redis
   * session without device metadata.
   */
  public LoginResult login(LoginRequest loginRequest) {
    return login(loginRequest, null, null);
  }

  /**
   * Authenticates email/password via Spring Security and creates a new Redis
   * session with device metadata and access/refresh tokens.
   */
  public LoginResult login(LoginRequest loginRequest, String userAgent, String ipAddress) {
    String email = loginRequest.email();
    String password = loginRequest.password();

    UsernamePasswordAuthenticationToken authenticationToken = new UsernamePasswordAuthenticationToken(email, password);
    Authentication authentication = authenticationManager.authenticate(authenticationToken);
    UserPrincipal userPrincipal = (UserPrincipal) authentication.getPrincipal();

    return createSession(userPrincipal, userAgent, ipAddress);
  }

  /**
   * Rotates an active refresh token session in Redis without updating device
   * metadata.
   */
  public LoginResult refresh(String rt) {
    return refresh(rt, null, null);
  }

  /**
   * Rotates an active refresh token session in Redis and returns a new access
   * token and refresh cookie.
   */
  public LoginResult refresh(String rt, String userAgent, String ipAddress) {
    if (!StringUtils.hasText(rt)) {
      throw new ForbiddenException("Refresh token is missing.");
    }

    Claims rtClaims;
    try {
      rtClaims = jwtUtil.parseRefreshToken(rt);
    } catch (JwtException | IllegalArgumentException ex) {
      throw new ForbiddenException("Refresh token is invalid or expired.");
    }

    String currentRtJti = rtClaims.getId();
    String sessionKey = buildTokenKey(SESSION_KEY_PREFIX, currentRtJti);
    Boolean hasKey = redisTemplate.hasKey(sessionKey);

    if (!Boolean.TRUE.equals(hasKey)) {
      throw new ForbiddenException("Session not found or has been revoked.");
    }

    redisTemplate.delete(sessionKey);

    UUID userId = jwtUtil.parseUserId(rtClaims);
    if (userId != null) {
      String userSessionsKey = buildTokenKey(USER_SESSIONS_KEY_PREFIX, userId.toString());
      redisTemplate.opsForSet().remove(userSessionsKey, currentRtJti);
    }

    String username = jwtUtil.parseSubject(rtClaims);
    String email = jwtUtil.parseEmail(rtClaims);
    UserPrincipal userPrincipal = UserPrincipal.builder()
        .id(userId)
        .username(username)
        .email(email)
        .build();

    return createSession(userPrincipal, userAgent, ipAddress);
  }

  /**
   * Revokes the current device session in Redis (if valid) and returns an
   * expired cookie to clear the browser refresh token.
   */
  public ResponseCookie logout(String rt) {
    if (StringUtils.hasText(rt)) {
      try {
        Claims claims = jwtUtil.parseRefreshToken(rt);
        String currentRtJti = claims.getId();
        redisTemplate.delete(buildTokenKey(SESSION_KEY_PREFIX, currentRtJti));

        UUID userId = jwtUtil.parseUserId(claims);
        if (userId != null) {
          redisTemplate.opsForSet().remove(
              buildTokenKey(USER_SESSIONS_KEY_PREFIX, userId.toString()),
              currentRtJti);
        }
      } catch (JwtException ignored) {
        // Clear cookie even when the refresh token is already invalid or expired
      }
    }

    return buildClearedRefreshCookie();
  }

  /**
   * Issues a one-time password reset token and emails the reset link if the
   * address is registered.
   */
  public void forgotPassword(ForgotPasswordRequest forgotPasswordRequest) {
    authRepo.findByEmail(forgotPasswordRequest.email()).ifPresent(user -> {
      String token = storeUserToken(PASSWORD_RESET_KEY_PREFIX, user.getId());
      sendPasswordResetEmail(user.getEmail(), token);
    });
  }

  /**
   * Validates the Redis password-reset token, updates the user's hashed
   * password, consumes the token, and revokes all active sessions.
   */
  @Transactional
  public void resetPassword(ResetPasswordRequest resetPasswordRequest) {
    String resetKey = buildTokenKey(PASSWORD_RESET_KEY_PREFIX, resetPasswordRequest.token());
    User user = findUserByTokenKey(resetKey, "Reset token is invalid or has expired.");

    String plainPassword = resetPasswordRequest.newPassword();
    String hashedPassword = passwordEncoder.encode(plainPassword);
    user.setPassword(hashedPassword);
    authRepo.save(user);

    redisTemplate.delete(resetKey);
    revokeAllSessions(user.getId());
  }

  /**
   * Returns all active sessions for the user, pruning expired session IDs from
   * the user's session index set.
   */
  public List<ActiveSessionResponse> getActiveSessions(UUID userId, String currentRefreshToken) {
    String userSessionsKey = buildTokenKey(USER_SESSIONS_KEY_PREFIX, userId.toString());
    Set<String> sessionIds = redisTemplate.opsForSet().members(userSessionsKey);
    if (sessionIds == null || sessionIds.isEmpty()) {
      return List.of();
    }

    String currentSessionId = extractSessionId(currentRefreshToken);
    List<ActiveSessionResponse> sessions = new ArrayList<>();

    for (String sessionId : sessionIds) {
      String sessionKey = buildTokenKey(SESSION_KEY_PREFIX, sessionId);
      String rawMetadata = redisTemplate.opsForValue().get(sessionKey);
      if (!StringUtils.hasText(rawMetadata)) {
        redisTemplate.opsForSet().remove(userSessionsKey, sessionId);
        continue;
      }

      ActiveSessionResponse parsed = parseSessionMetadata(
          sessionId,
          rawMetadata,
          sessionId.equals(currentSessionId));
      if (parsed != null) {
        sessions.add(parsed);
      }
    }

    sessions.sort(Comparator
        .comparing(ActiveSessionResponse::current).reversed()
        .thenComparing(ActiveSessionResponse::lastActive, Comparator.reverseOrder()));

    return sessions;
  }

  /**
   * Revokes a single active session belonging to the specified user.
   */
  public void revokeSession(UUID userId, String sessionId) {
    String userSessionsKey = buildTokenKey(USER_SESSIONS_KEY_PREFIX, userId.toString());
    Boolean isMember = redisTemplate.opsForSet().isMember(userSessionsKey, sessionId);
    if (!Boolean.TRUE.equals(isMember)) {
      throw new DataNotFoundException("Session not found.");
    }

    redisTemplate.delete(buildTokenKey(SESSION_KEY_PREFIX, sessionId));
    redisTemplate.opsForSet().remove(userSessionsKey, sessionId);
  }

  /**
   * Revokes every active refresh session belonging to the specified user in
   * Redis.
   */
  public void revokeAllSessions(UUID userId) {
    String userSessionsKey = buildTokenKey(USER_SESSIONS_KEY_PREFIX, userId.toString());
    Set<String> sessionIds = redisTemplate.opsForSet().members(userSessionsKey);
    if (sessionIds != null && !sessionIds.isEmpty()) {
      List<String> keysToDelete = sessionIds.stream()
          .map(sessionId -> buildTokenKey(SESSION_KEY_PREFIX, sessionId))
          .toList();
      redisTemplate.delete(keysToDelete);
    }

    redisTemplate.delete(userSessionsKey);
  }

  /** Builds an immediately expiring cookie that clears {@code refresh_token}. */
  public ResponseCookie buildClearedRefreshCookie() {
    return buildRefreshTokenCookie("", Duration.ZERO);
  }

  /**
   * Persists the new user and stores a verification token inside a single
   * transaction before email dispatch.
   */
  private String saveForRegister(RegisterRequest registerRequest) {
    String username = registerRequest.username();
    String email = registerRequest.email();

    boolean isUsernameExist = authRepo.existsByUsername(username);
    boolean isEmailExist = authRepo.existsByEmail(email);

    if (isUsernameExist || isEmailExist) {
      throw new DuplicateResourceException("Username or email is already registered.");
    }

    String hashedPassword = passwordEncoder.encode(registerRequest.password());
    User user = User.builder()
        .username(username)
        .email(email)
        .firstName(registerRequest.firstName())
        .lastName(registerRequest.lastName())
        .password(hashedPassword)
        .build();
    authRepo.saveAndFlush(user);

    return storeUserToken(VERIFICATION_KEY_PREFIX, user.getId());
  }

  /**
   * Generates a random UUID token, stores {@code <keyPrefix>:<token> -> userId}
   * in Redis with TTL, and returns the token.
   */
  private String storeUserToken(String keyPrefix, UUID userId) {
    String token = UUID.randomUUID().toString();
    String redisKey = buildTokenKey(keyPrefix, token);
    Duration tokenTtl = Duration.ofMillis(emailTokenExpirationMs);
    redisTemplate.opsForValue().set(redisKey, userId.toString(), tokenTtl);
    return token;
  }

  /** Formats a namespaced Redis key as {@code <keyPrefix>:<token>}. */
  private String buildTokenKey(String keyPrefix, String token) {
    return String.format("%s:%s", keyPrefix, token);
  }

  /**
   * Resolves the user referenced by a Redis token key, or throws
   * {@link BadRequestException} when missing/expired.
   */
  private User findUserByTokenKey(String redisKey, String invalidTokenMessage) {
    String userIdValue = redisTemplate.opsForValue().get(redisKey);

    if (!StringUtils.hasText(userIdValue)) {
      throw new BadRequestException(invalidTokenMessage);
    }

    UUID userId = UUID.fromString(userIdValue);
    return authRepo.findById(userId)
        .orElseThrow(() -> new DataNotFoundException("User not found."));
  }

  /**
   * Generates an access/refresh token pair, records the session metadata and
   * user-session index in Redis, and builds the HttpOnly refresh cookie.
   */
  private LoginResult createSession(UserPrincipal userPrincipal, String userAgent, String ipAddress) {
    String accessToken = jwtUtil.generateAccessToken(userPrincipal);
    String refreshToken = jwtUtil.generateRefreshToken(userPrincipal);

    Duration refreshTtl = Duration.ofMillis(refreshTokenExpirationMs);
    String rtJti = jwtUtil.parseRefreshToken(refreshToken).getId();
    String sessionKey = buildTokenKey(SESSION_KEY_PREFIX, rtJti);

    String userIdStr = userPrincipal.getId() != null ? userPrincipal.getId().toString() : "";
    String metadataValue = String.join("\n",
        userIdStr,
        parseDeviceName(userAgent),
        normalizeIp(ipAddress),
        OffsetDateTime.now(ZoneOffset.UTC).toString(),
        Boolean.toString(isMobileUserAgent(userAgent)));

    redisTemplate.opsForValue().set(sessionKey, metadataValue, refreshTtl);

    if (userPrincipal.getId() != null) {
      String userSessionsKey = buildTokenKey(USER_SESSIONS_KEY_PREFIX, userPrincipal.getId().toString());
      redisTemplate.opsForSet().add(userSessionsKey, rtJti);
      redisTemplate.expire(userSessionsKey, refreshTtl);
    }

    ResponseCookie refreshTokenCookie = buildRefreshTokenCookie(refreshToken, refreshTtl);
    return new LoginResult(new LoginResponse(accessToken), refreshTokenCookie);
  }

  /** Builds the {@code refresh_token} cookie scoped to {@code /api/auth}. */
  private ResponseCookie buildRefreshTokenCookie(String value, Duration maxAge) {
    return ResponseCookie.from(REFRESH_TOKEN_COOKIE_NAME, value)
        .httpOnly(true)
        .secure(cookieSecure)
        .path("/api/auth")
        .maxAge(maxAge)
        .sameSite("Lax")
        .build();
  }

  /** Parses the session ID ({@code jti}) from a refresh token, or {@code null}. */
  private String extractSessionId(String refreshToken) {
    if (!StringUtils.hasText(refreshToken)) {
      return null;
    }

    try {
      return jwtUtil.parseRefreshToken(refreshToken).getId();
    } catch (JwtException | IllegalArgumentException ex) {
      return null;
    }
  }

  /** Parses newline-delimited session metadata stored in {@code auth:<jti>}. */
  private ActiveSessionResponse parseSessionMetadata(String sessionId, String rawValue, boolean current) {
    String[] parts = rawValue.split("\n", 5);
    if (parts.length < 5) {
      return new ActiveSessionResponse(
          sessionId,
          "Unknown Device",
          "Unknown",
          OffsetDateTime.now(ZoneOffset.UTC),
          current,
          false);
    }

    OffsetDateTime lastActive;
    try {
      lastActive = OffsetDateTime.parse(parts[3]);
    } catch (Exception ex) {
      lastActive = OffsetDateTime.now(ZoneOffset.UTC);
    }

    return new ActiveSessionResponse(
        sessionId,
        parts[1],
        parts[2],
        lastActive,
        current,
        Boolean.parseBoolean(parts[4]));
  }

  /** Formats a concise browser/OS label from the HTTP {@code User-Agent}. */
  private String parseDeviceName(String userAgent) {
    if (!StringUtils.hasText(userAgent)) {
      return "Unknown Device";
    }

    String browser = "Browser";
    if (userAgent.contains("Edg/")) {
      browser = "Edge";
    } else if (userAgent.contains("Chrome/") && !userAgent.contains("Edg/")) {
      browser = "Chrome";
    } else if (userAgent.contains("Firefox/")) {
      browser = "Firefox";
    } else if (userAgent.contains("Safari/") && !userAgent.contains("Chrome/")) {
      browser = "Safari";
    }

    String os = "Unknown OS";
    if (userAgent.contains("iPhone") || userAgent.contains("iPad") || userAgent.contains("iOS")) {
      os = "iOS";
    } else if (userAgent.contains("Android")) {
      os = "Android";
    } else if (userAgent.contains("Windows")) {
      os = "Windows";
    } else if (userAgent.contains("Mac OS X") || userAgent.contains("Macintosh")) {
      os = "macOS";
    } else if (userAgent.contains("Linux")) {
      os = "Linux";
    }

    return String.format("%s on %s", browser, os);
  }

  /** Returns whether the {@code User-Agent} looks like a mobile device. */
  private boolean isMobileUserAgent(String userAgent) {
    return StringUtils.hasText(userAgent)
        && (userAgent.contains("Mobile")
            || userAgent.contains("Android")
            || userAgent.contains("iPhone")
            || userAgent.contains("iPad"));
  }

  /** Normalizes a client IP string or falls back to {@code "Unknown"}. */
  private String normalizeIp(String ipAddress) {
    return StringUtils.hasText(ipAddress) ? ipAddress.trim() : "Unknown";
  }

  /** Sends the account verification email pointing to {@code /verify-email}. */
  private void sendVerificationEmail(String email, String token) {
    String verificationLink = String.format("%s/verify-email?token=%s", frontendOrigin, token);
    String htmlContent = buildEmailHtml(
        "Verify your Taskflow account",
        "Thanks for registering! Click the button below to verify your email address.",
        "Verify Email",
        verificationLink);
    emailService.sendEmail(new SendEmailDTO(email, "Email Verification", htmlContent));
  }

  /** Sends the password reset email pointing to {@code /forgot-password}. */
  private void sendPasswordResetEmail(String email, String token) {
    String resetLink = String.format("%s/forgot-password?token=%s", frontendOrigin, token);
    String htmlContent = buildEmailHtml(
        "Reset your Taskflow password",
        "We received a request to reset your password. Click the button below to choose a new password.",
        "Reset Password",
        resetLink);
    emailService.sendEmail(new SendEmailDTO(email, "Reset Password", htmlContent));
  }

  /** Renders the shared HTML card body used for auth action emails. */
  private String buildEmailHtml(
      String title,
      String bodyText,
      String buttonText,
      String actionLink) {
    long expirationMinutes = Math.max(1, Duration.ofMillis(emailTokenExpirationMs).toMinutes());
    return """
        <!DOCTYPE html>
        <html lang="en">
        <body style="margin:0;padding:24px;font-family:Arial,sans-serif;background-color:#f8fafc;color:#0f172a;">
          <div style="max-width:480px;margin:0 auto;background:#ffffff;border:1px solid #e2e8f0;border-radius:8px;padding:24px;">
            <h2 style="margin:0 0 12px;font-size:20px;">%s</h2>
            <p style="margin:0 0 20px;font-size:14px;line-height:1.5;color:#475569;">
              %s This link will expire in %d minutes.
            </p>
            <a href="%s" style="display:inline-block;padding:10px 18px;background-color:#0f172a;color:#ffffff;text-decoration:none;border-radius:6px;font-size:14px;font-weight:600;">
              %s
            </a>
            <p style="margin:20px 0 0;font-size:12px;line-height:1.5;color:#64748b;word-break:break-all;">
              Or copy this link into your browser:<br />
              <a href="%s" style="color:#2563eb;">%s</a>
            </p>
          </div>
        </body>
        </html>
        """
        .formatted(title, bodyText, expirationMinutes, actionLink, buttonText, actionLink, actionLink);
  }
}
