package com.github.harisherdiansyah.taskflowapi.common.util;

import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.UUID;

import javax.crypto.SecretKey;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.github.harisherdiansyah.taskflowapi.auth.UserPrincipal;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

@Component
public class JwtUtil {

  public static final String TOKEN_TYPE_CLAIM = "type";
  public static final String ACCESS_TOKEN_TYPE = "access";
  public static final String REFRESH_TOKEN_TYPE = "refresh";
  public static final String USER_ID_CLAIM = "userId";
  public static final String EMAIL_CLAIM = "email";
  public static final String SESSION_ID_CLAIM = "sid";

  private final SecretKey signingKey;
  private final long accessTokenExpirationMs;
  private final long refreshTokenExpirationMs;

  public JwtUtil(
      @Value("${app.jwt.secret}") String secret,
      @Value("${app.jwt.access-token-expiration-ms}") long accessTokenExpirationMs,
      @Value("${app.jwt.refresh-token-expiration-ms}") long refreshTokenExpirationMs) {
    if (secret == null || secret.isBlank()) {
      throw new IllegalArgumentException("JWT secret must not be blank");
    }
    if (accessTokenExpirationMs <= 0 || refreshTokenExpirationMs <= 0) {
      throw new IllegalArgumentException("JWT token expiration durations must be positive");
    }
    this.signingKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    this.accessTokenExpirationMs = accessTokenExpirationMs;
    this.refreshTokenExpirationMs = refreshTokenExpirationMs;
  }

  public String generateAccessToken(UserPrincipal userPrincipal) {
    return generateAccessToken(userPrincipal, null);
  }

  public String generateAccessToken(UserPrincipal userPrincipal, String sessionId) {
    return buildToken(userPrincipal, ACCESS_TOKEN_TYPE, accessTokenExpirationMs, sessionId);
  }

  public String generateRefreshToken(UserPrincipal userPrincipal) {
    return buildToken(userPrincipal, REFRESH_TOKEN_TYPE, refreshTokenExpirationMs, null);
  }

  public Claims parseAccessToken(String token) {
    return parseClaims(token, ACCESS_TOKEN_TYPE);
  }

  public Claims parseRefreshToken(String token) {
    return parseClaims(token, REFRESH_TOKEN_TYPE);
  }

  public UUID parseUserId(Claims claims) {
    String userId = claims.get(USER_ID_CLAIM, String.class);
    return userId != null ? UUID.fromString(userId) : null;
  }

  public String parseSubject(Claims claims) {
    return claims.getSubject();
  }

  public String parseEmail(Claims claims) {
    return claims.get(EMAIL_CLAIM, String.class);
  }

  public String parseSessionId(Claims claims) {
    return claims.get(SESSION_ID_CLAIM, String.class);
  }

  private Claims parseClaims(String token, String expectedType) {
    var parserBuilder = Jwts.parser().verifyWith(signingKey);
    if (expectedType != null) {
      parserBuilder.require(TOKEN_TYPE_CLAIM, expectedType);
    }
    return parserBuilder.build().parseSignedClaims(token).getPayload();
  }

  private String buildToken(
      UserPrincipal userPrincipal,
      String tokenType,
      long expirationMs,
      String sessionId) {
    if (userPrincipal == null || userPrincipal.getUsername() == null || userPrincipal.getUsername().isBlank()) {
      throw new IllegalArgumentException("Token subject must not be blank");
    }

    long nowMillis = System.currentTimeMillis();
    Date issuedAt = new Date(nowMillis);
    Date expiration = new Date(nowMillis + expirationMs);

    var builder = Jwts.builder()
        .id(UUID.randomUUID().toString())
        .subject(userPrincipal.getUsername())
        .issuedAt(issuedAt)
        .expiration(expiration)
        .claim(TOKEN_TYPE_CLAIM, tokenType);

    if (userPrincipal.getId() != null) {
      builder.claim(USER_ID_CLAIM, userPrincipal.getId().toString());
    }
    if (userPrincipal.getEmail() != null) {
      builder.claim(EMAIL_CLAIM, userPrincipal.getEmail());
    }
    if (sessionId != null && !sessionId.isBlank()) {
      builder.claim(SESSION_ID_CLAIM, sessionId);
    }

    return builder
        .signWith(signingKey)
        .compact();
  }
}
