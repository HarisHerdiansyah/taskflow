package com.github.harisherdiansyah.taskflowapi.auth;

import java.time.Duration;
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
  private static final String VERIFICATION_KEY_PREFIX = "verification";
  private static final String PASSWORD_RESET_KEY_PREFIX = "password-reset";

  @Value("${app.jwt.refresh-token-expiration-ms}")
  private long refreshTokenExpirationMs;

  @Value("${app.cookie.secure:false}")
  private boolean cookieSecure;

  @Value("${app.frontend-origin}")
  private String frontendOrigin;

  @Value("${app.auth.email-verification-expiration-ms}")
  private long emailVerificationExpirationMs;

  private final AuthenticationRepository authRepo;
  private final PasswordEncoder passwordEncoder;
  private final StringRedisTemplate redisTemplate;
  private final JwtUtil jwtUtil;
  private final AuthenticationManager authenticationManager;
  private final EmailService emailService;
  private final TransactionTemplate transactionTemplate;

  public record LoginResult(LoginResponse response, ResponseCookie refreshTokenCookie) {
  }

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

  private String storeUserToken(String keyPrefix, UUID userId) {
    String token = UUID.randomUUID().toString();
    String redisKey = buildTokenKey(keyPrefix, token);
    Duration tokenTtl = Duration.ofMillis(emailVerificationExpirationMs);
    redisTemplate.opsForValue().set(redisKey, userId.toString(), tokenTtl);
    return token;
  }

  private String buildTokenKey(String keyPrefix, String token) {
    return String.format("%s:%s", keyPrefix, token);
  }

  private User findUserByTokenKey(String redisKey, String invalidTokenMessage) {
    String userIdValue = redisTemplate.opsForValue().get(redisKey);

    if (!StringUtils.hasText(userIdValue)) {
      throw new BadRequestException(invalidTokenMessage);
    }

    UUID userId = UUID.fromString(userIdValue);
    return authRepo.findById(userId)
        .orElseThrow(() -> new DataNotFoundException("User not found."));
  }

  private void sendVerificationEmail(String email, String token) {
    String verificationLink = String.format("%s/verify-email?token=%s", frontendOrigin, token);
    String htmlContent = buildEmailHtml(
        "Verify your Taskflow account",
        "Thanks for registering! Click the button below to verify your email address.",
        "Verify Email",
        verificationLink);
    emailService.sendEmail(new SendEmailDTO(email, "Email Verification", htmlContent));
  }

  private void sendPasswordResetEmail(String email, String token) {
    String resetLink = String.format("%s/forgot-password?token=%s", frontendOrigin, token);
    String htmlContent = buildEmailHtml(
        "Reset your Taskflow password",
        "We received a request to reset your password. Click the button below to choose a new password.",
        "Reset Password",
        resetLink);
    emailService.sendEmail(new SendEmailDTO(email, "Reset Password", htmlContent));
  }

  private String buildEmailHtml(
      String title,
      String bodyText,
      String buttonText,
      String actionLink) {
    long expirationMinutes = Math.max(1, Duration.ofMillis(emailVerificationExpirationMs).toMinutes());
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

  public void register(RegisterRequest registerRequest) {
    String token = transactionTemplate.execute(status -> saveForRegister(registerRequest));
    sendVerificationEmail(registerRequest.email(), token);
  }

  public LoginResult login(LoginRequest loginRequest) {
    String email = loginRequest.email();
    String password = loginRequest.password();

    UsernamePasswordAuthenticationToken authenticationToken = new UsernamePasswordAuthenticationToken(email, password);
    Authentication authentication = authenticationManager.authenticate(authenticationToken);
    UserPrincipal userPrincipal = (UserPrincipal) authentication.getPrincipal();

    return createSession(userPrincipal);
  }

  public LoginResult refresh(String rt) {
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
    String sessionKey = String.format("auth:%s", currentRtJti);
    Boolean hasKey = redisTemplate.hasKey(sessionKey);

    if (!Boolean.TRUE.equals(hasKey)) {
      throw new ForbiddenException("Session not found or has been revoked.");
    }

    redisTemplate.delete(sessionKey);

    UUID userId = jwtUtil.parseUserId(rtClaims);
    String username = jwtUtil.parseSubject(rtClaims);
    String email = jwtUtil.parseEmail(rtClaims);
    UserPrincipal userPrincipal = UserPrincipal.builder()
        .id(userId)
        .username(username)
        .email(email)
        .build();

    return createSession(userPrincipal);
  }

  public ResponseCookie logout(String rt) {
    if (StringUtils.hasText(rt)) {
      try {
        String currentRtJti = jwtUtil.parseRefreshToken(rt).getId();
        redisTemplate.delete(String.format("auth:%s", currentRtJti));
      } catch (JwtException ignored) {
        // Clear cookie even when the refresh token is already invalid or expired
      }
    }

    return buildRefreshTokenCookie("", Duration.ZERO);
  }

  public void forgotPassword(ForgotPasswordRequest forgotPasswordRequest) {
    authRepo.findByEmail(forgotPasswordRequest.email()).ifPresent(user -> {
      String token = storeUserToken(PASSWORD_RESET_KEY_PREFIX, user.getId());
      sendPasswordResetEmail(user.getEmail(), token);
    });
  }

  @Transactional
  public void resetPassword(ResetPasswordRequest resetPasswordRequest) {
    String resetKey = buildTokenKey(PASSWORD_RESET_KEY_PREFIX, resetPasswordRequest.token());
    User user = findUserByTokenKey(resetKey, "Reset token is invalid or has expired.");

    String plainPassword = resetPasswordRequest.newPassword();
    String hashedPassword = passwordEncoder.encode(plainPassword);
    user.setPassword(hashedPassword);
    authRepo.save(user);

    redisTemplate.delete(resetKey);
  }

  private LoginResult createSession(UserPrincipal userPrincipal) {
    String accessToken = jwtUtil.generateAccessToken(userPrincipal);
    String refreshToken = jwtUtil.generateRefreshToken(userPrincipal);

    Duration refreshTtl = Duration.ofMillis(refreshTokenExpirationMs);
    String rtJti = jwtUtil.parseRefreshToken(refreshToken).getId();
    redisTemplate.opsForValue().set(String.format("auth:%s", rtJti), "1", refreshTtl);

    ResponseCookie refreshTokenCookie = buildRefreshTokenCookie(refreshToken, refreshTtl);
    return new LoginResult(new LoginResponse(accessToken), refreshTokenCookie);
  }

  private ResponseCookie buildRefreshTokenCookie(String value, Duration maxAge) {
    return ResponseCookie.from(REFRESH_TOKEN_COOKIE_NAME, value)
        .httpOnly(true)
        .secure(cookieSecure)
        .path("/api/auth")
        .maxAge(maxAge)
        .sameSite("Lax")
        .build();
  }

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

    String token = storeUserToken(VERIFICATION_KEY_PREFIX, user.getId());
    sendVerificationEmail(email, token);
  }
}
