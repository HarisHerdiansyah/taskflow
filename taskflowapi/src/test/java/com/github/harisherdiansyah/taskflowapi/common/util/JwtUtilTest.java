package com.github.harisherdiansyah.taskflowapi.common.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.github.harisherdiansyah.taskflowapi.auth.UserPrincipal;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.IncorrectClaimException;
import io.jsonwebtoken.security.SignatureException;
import io.jsonwebtoken.security.WeakKeyException;

class JwtUtilTest {

  private static final String SECRET = "test-secret-key-that-is-definitely-at-least-32-bytes";
  private static final long ACCESS_EXPIRATION_MS = 60_000L;
  private static final long REFRESH_EXPIRATION_MS = 300_000L;

  private JwtUtil jwtUtil;
  private UUID userId;
  private UserPrincipal userPrincipal;

  @BeforeEach
  void setUp() {
    jwtUtil = new JwtUtil(SECRET, ACCESS_EXPIRATION_MS, REFRESH_EXPIRATION_MS);
    userId = UUID.randomUUID();
    userPrincipal = UserPrincipal.builder()
        .id(userId)
        .username("haris")
        .email("haris@example.com")
        .build();
  }

  @Test
  void generateAndParseAccessToken_returnsExpectedClaims() {
    String token = jwtUtil.generateAccessToken(userPrincipal);
    Claims claims = jwtUtil.parseAccessToken(token);

    assertEquals(userId, jwtUtil.parseUserId(claims));
    assertEquals("haris", jwtUtil.parseSubject(claims));
    assertEquals("haris@example.com", jwtUtil.parseEmail(claims));
    assertEquals(JwtUtil.ACCESS_TOKEN_TYPE, claims.get(JwtUtil.TOKEN_TYPE_CLAIM, String.class));
    assertNotNull(claims.getId());
    assertNull(jwtUtil.parseSessionId(claims));
    assertThrows(IncorrectClaimException.class, () -> jwtUtil.parseRefreshToken(token));
  }

  @Test
  void generateAndParseAccessTokenWithSessionId_includesSidClaim() {
    String token = jwtUtil.generateAccessToken(userPrincipal, "session-123");
    Claims claims = jwtUtil.parseAccessToken(token);

    assertEquals("session-123", jwtUtil.parseSessionId(claims));
  }

  @Test
  void generateAndParseRefreshToken_hasDistinctTokenIdAndLongerExpiration() {
    Claims accessClaims = jwtUtil.parseAccessToken(jwtUtil.generateAccessToken(userPrincipal));
    String refreshToken1 = jwtUtil.generateRefreshToken(userPrincipal);
    String refreshToken2 = jwtUtil.generateRefreshToken(userPrincipal);
    Claims refreshClaims = jwtUtil.parseRefreshToken(refreshToken1);

    assertEquals(userId, jwtUtil.parseUserId(refreshClaims));
    assertEquals("haris", refreshClaims.getSubject());
    assertEquals("haris@example.com", jwtUtil.parseEmail(refreshClaims));
    assertEquals(JwtUtil.REFRESH_TOKEN_TYPE, refreshClaims.get(JwtUtil.TOKEN_TYPE_CLAIM, String.class));
    assertNotEquals(refreshClaims.getId(), jwtUtil.parseRefreshToken(refreshToken2).getId());
    assertTrue(refreshClaims.getExpiration().after(accessClaims.getExpiration()));
    assertThrows(IncorrectClaimException.class, () -> jwtUtil.parseAccessToken(refreshToken1));
  }

  @Test
  void parseThrowsOnTamperedOrExpiredToken() {
    String token = jwtUtil.generateAccessToken(userPrincipal);
    assertThrows(SignatureException.class, () -> jwtUtil.parseAccessToken(token + "tampered"));

    JwtUtil shortLivedJwtUtil = new JwtUtil(SECRET, 1L, 1L);
    String expiredToken = shortLivedJwtUtil.generateAccessToken(userPrincipal);
    try {
      Thread.sleep(15L);
    } catch (InterruptedException ignored) {
      Thread.currentThread().interrupt();
    }

    assertThrows(ExpiredJwtException.class, () -> shortLivedJwtUtil.parseAccessToken(expiredToken));
  }

  @Test
  void constructorRejectsShortOrBlankSecret() {
    assertThrows(WeakKeyException.class, () -> new JwtUtil("too-short", 1000L, 2000L));
    assertThrows(IllegalArgumentException.class, () -> new JwtUtil("   ", 1000L, 2000L));
  }
}
