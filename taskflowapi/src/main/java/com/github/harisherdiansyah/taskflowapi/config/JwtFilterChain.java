package com.github.harisherdiansyah.taskflowapi.config;

import java.io.IOException;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import com.github.harisherdiansyah.taskflowapi.common.util.JwtUtil;

import io.jsonwebtoken.Claims;

import com.github.harisherdiansyah.taskflowapi.auth.UserPrincipal;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class JwtFilterChain extends OncePerRequestFilter {
  private final JwtUtil jwtUtil;

  @Override
  protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
      throws ServletException, IOException {
    final String authHeader = request.getHeader("Authorization");
    if (StringUtils.hasText(authHeader) && authHeader.startsWith("Bearer ")) {
      try {
        final String accessToken = authHeader.substring(7);
        Claims tokenClaims = jwtUtil.parseAccessToken(accessToken);
        UserPrincipal userPrincipal = UserPrincipal.builder()
            .id(jwtUtil.parseUserId(tokenClaims))
            .email(jwtUtil.parseEmail(tokenClaims))
            .username(jwtUtil.parseSubject(tokenClaims))
            .sessionId(jwtUtil.parseSessionId(tokenClaims))
            .build();
        UsernamePasswordAuthenticationToken authToken = new UsernamePasswordAuthenticationToken(userPrincipal, null,
            userPrincipal.getAuthorities());
        SecurityContextHolder.getContext().setAuthentication(authToken);
      } catch (Exception ex) {
        SecurityContextHolder.clearContext();
      }
    }
    filterChain.doFilter(request, response);
  }
}
