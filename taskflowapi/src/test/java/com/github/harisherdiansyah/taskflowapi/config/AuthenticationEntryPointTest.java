package com.github.harisherdiansyah.taskflowapi.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.InsufficientAuthenticationException;

import com.github.harisherdiansyah.taskflowapi.common.util.ApiResponse;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

class AuthenticationEntryPointTest {

  private final ObjectMapper objectMapper = JsonMapper.builder().build();
  private final AuthenticationEntryPoint entryPoint = new AuthenticationEntryPoint(objectMapper);

  @Test
  void commence_writesNormalizedUnauthorizedApiResponse() throws Exception {
    MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/projects");
    MockHttpServletResponse response = new MockHttpServletResponse();

    entryPoint.commence(
        request,
        response,
        new InsufficientAuthenticationException("Full authentication is required"));

    assertEquals(401, response.getStatus());
    assertNotNull(response.getContentType());
    assertTrue(response.getContentType().startsWith(MediaType.APPLICATION_JSON_VALUE));
    assertEquals(StandardCharsets.UTF_8.name(), response.getCharacterEncoding());

    String rawJson = response.getContentAsString();
    assertFalse(rawJson.contains("\"data\""));
    assertFalse(rawJson.contains("\"errors\""));

    ApiResponse<?> body = objectMapper.readValue(rawJson, ApiResponse.class);
    assertFalse(body.isSuccess());
    assertEquals(401, body.getStatus());
    assertEquals("Full authentication is required", body.getMessage());
    assertEquals("/api/projects", body.getPath());
    assertNull(body.getData());
    assertNull(body.getErrors());
    assertNotNull(body.getTimestamp());
  }

  @Test
  void commence_usesDefaultMessageWhenExceptionOrMessageIsMissing() throws Exception {
    MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/tasks");
    MockHttpServletResponse response = new MockHttpServletResponse();

    entryPoint.commence(request, response, new InsufficientAuthenticationException("   "));

    ApiResponse<?> body = objectMapper.readValue(response.getContentAsString(), ApiResponse.class);
    assertEquals(401, response.getStatus());
    assertFalse(body.isSuccess());
    assertEquals("Authentication is required to access this resource", body.getMessage());
    assertEquals("/api/tasks", body.getPath());
  }
}
