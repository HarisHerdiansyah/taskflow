package com.github.harisherdiansyah.taskflowapi.common.util;

import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import javax.crypto.SecretKey;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.userdetails.UserDetails;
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
  public static final String EMAIL_CLAIM = "email";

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

  public String generateAccessToken(UserDetails userDetails) {
    Map<String, Object> claims = new HashMap<>();
    if (userDetails instanceof UserPrincipal principal && principal.getEmail() != null) {
      claims.put(EMAIL_CLAIM, principal.getEmail());
    }

    return buildToken(userDetails.getUsername(), ACCESS_TOKEN_TYPE, accessTokenExpirationMs, claims);
  }

  public String generateRefreshToken(UserDetails userDetails) {
    return buildToken(userDetails.getUsername(), REFRESH_TOKEN_TYPE, refreshTokenExpirationMs, Map.of());
  }

  public Claims parseAccessToken(String token) {
    return parseClaims(token, ACCESS_TOKEN_TYPE);
  }

  public Claims parseRefreshToken(String token) {
    return parseClaims(token, REFRESH_TOKEN_TYPE);
  }

  public String parseSubject(Claims claims) {
    return claims.getSubject();
  }

  public String parseEmail(Claims claims) {
    return claims.get(EMAIL_CLAIM, String.class);
  }

  private Claims parseClaims(String token, String expectedType) {
    var parserBuilder = Jwts.parser().verifyWith(signingKey);
    if (expectedType != null) {
      parserBuilder.require(TOKEN_TYPE_CLAIM, expectedType);
    }
    return parserBuilder.build().parseSignedClaims(token).getPayload();
  }

  private String buildToken(
      String subject,
      String tokenType,
      long expirationMs,
      Map<String, Object> extraClaims) {
    if (subject == null || subject.isBlank()) {
      throw new IllegalArgumentException("Token subject must not be blank");
    }

    long nowMillis = System.currentTimeMillis();
    Date issuedAt = new Date(nowMillis);
    Date expiration = new Date(nowMillis + expirationMs);

    var builder = Jwts.builder();
    if (extraClaims != null && !extraClaims.isEmpty()) {
      builder.claims(extraClaims);
    }

    return builder
        .id(UUID.randomUUID().toString())
        .subject(subject)
        .issuedAt(issuedAt)
        .expiration(expiration)
        .claim(TOKEN_TYPE_CLAIM, tokenType)
        .signWith(signingKey)
        .compact();
  }
}
