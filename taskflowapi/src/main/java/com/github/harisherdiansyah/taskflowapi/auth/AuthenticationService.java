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
import org.springframework.util.StringUtils;

import com.github.harisherdiansyah.taskflowapi.auth.dto.LoginRequest;
import com.github.harisherdiansyah.taskflowapi.auth.dto.LoginResponse;
import com.github.harisherdiansyah.taskflowapi.auth.dto.RegisterRequest;
import com.github.harisherdiansyah.taskflowapi.auth.dto.ResetPasswordRequest;
import com.github.harisherdiansyah.taskflowapi.common.exception.DataNotFoundException;
import com.github.harisherdiansyah.taskflowapi.common.exception.DuplicateResourceException;
import com.github.harisherdiansyah.taskflowapi.common.exception.ForbiddenException;
import com.github.harisherdiansyah.taskflowapi.common.util.JwtUtil;
import com.github.harisherdiansyah.taskflowapi.user.User;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class AuthenticationService {
  public static final String REFRESH_TOKEN_COOKIE_NAME = "refresh_token";

  @Value("${app.jwt.refresh-token-expiration-ms}")
  private long refreshTokenExpirationMs;

  @Value("${app.cookie.secure:false}")
  private boolean cookieSecure;

  private final AuthenticationRepository authRepo;
  private final PasswordEncoder passwordEncoder;
  private final StringRedisTemplate redisTemplate;
  private final JwtUtil jwtUtil;
  private final AuthenticationManager authenticationManager;

  public record LoginResult(LoginResponse response, ResponseCookie refreshTokenCookie) {
  }

  public void register(RegisterRequest registerRequest) {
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
    authRepo.save(user);
  }

  public LoginResult login(LoginRequest loginRequest) {
    String email = loginRequest.email();
    String password = loginRequest.password();

    UsernamePasswordAuthenticationToken authenticationToken =
        new UsernamePasswordAuthenticationToken(email, password);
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

  public void resetPassword(ResetPasswordRequest resetPasswordRequest) {
    String email = resetPasswordRequest.email();
    User user = authRepo.findByEmail(email)
        .orElseThrow(() -> new DataNotFoundException(String.format("%s doesn't exist.", email)));

    String plainPassword = resetPasswordRequest.newPassword();
    String hashedPassword = passwordEncoder.encode(plainPassword);
    user.setPassword(hashedPassword);
    authRepo.save(user);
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
}
