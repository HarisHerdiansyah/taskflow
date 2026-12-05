package com.github.harisherdiansyah.taskflowapi.config;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.AuthenticationException;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import com.github.harisherdiansyah.taskflowapi.common.util.ApiResponse;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import tools.jackson.databind.ObjectMapper;

/**
 * Handles unauthenticated requests by returning a standardized 401 JSON response.
 */
@Component
@RequiredArgsConstructor
public class AuthenticationEntryPoint implements org.springframework.security.web.AuthenticationEntryPoint {

  private static final String DEFAULT_UNAUTHORIZED_MESSAGE =
      "Authentication is required to access this resource";

  private final ObjectMapper objectMapper;

  @Override
  public void commence(
      HttpServletRequest request,
      HttpServletResponse response,
      AuthenticationException authException) throws IOException {
    if (response.isCommitted()) {
      return;
    }

    response.setStatus(HttpStatus.UNAUTHORIZED.value());
    response.setContentType(MediaType.APPLICATION_JSON_VALUE);
    response.setCharacterEncoding(StandardCharsets.UTF_8.name());

    String message = (authException != null && StringUtils.hasText(authException.getMessage()))
        ? authException.getMessage()
        : DEFAULT_UNAUTHORIZED_MESSAGE;

    ApiResponse<Void> body = ApiResponse.error(
        HttpStatus.UNAUTHORIZED,
        message,
        request.getRequestURI());

    objectMapper.writeValue(response.getWriter(), body);
  }
}
