package com.github.harisherdiansyah.taskflowapi.common.exception;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;

import com.github.harisherdiansyah.taskflowapi.common.util.ApiResponse;

class GlobalExceptionHandlerTest {

  private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

  @Test
  void handleDataNotFound_returnsNotFoundApiResponse() {
    MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/users/123");

    ResponseEntity<ApiResponse<Void>> response = handler.handleDataNotFound(
        new DataNotFoundException("User not found"),
        request);

    assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
    ApiResponse<Void> body = response.getBody();
    assertNotNull(body);
    assertFalse(body.isSuccess());
    assertEquals(404, body.getStatus());
    assertEquals("User not found", body.getMessage());
    assertEquals("/api/users/123", body.getPath());
  }

  @Test
  void handleValidationErrors_returnsBadRequestWithFieldErrors() throws Exception {
    MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/auth/register");
    BeanPropertyBindingResult bindingResult = new BeanPropertyBindingResult(new Object(), "registerRequest");
    bindingResult.addError(new FieldError("registerRequest", "email", "must be a well-formed email address"));

    MethodParameter parameter = new MethodParameter(
        SampleController.class.getDeclaredMethod("handle", String.class), 0);
    MethodArgumentNotValidException ex = new MethodArgumentNotValidException(parameter, bindingResult);

    ResponseEntity<ApiResponse<Void>> response = handler.handleValidationErrors(ex, request);

    assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
    ApiResponse<Void> body = response.getBody();
    assertNotNull(body);
    assertFalse(body.isSuccess());
    assertEquals(400, body.getStatus());
    assertEquals("Validation failed", body.getMessage());
    assertEquals("must be a well-formed email address", body.getErrors().get("email"));
    assertEquals("/api/auth/register", body.getPath());
  }

  @Test
  void handleAccessDenied_returnsForbiddenApiResponse() {
    MockHttpServletRequest request = new MockHttpServletRequest("DELETE", "/api/projects/1");

    ResponseEntity<ApiResponse<Void>> response = handler.handleAccessDenied(
        new AccessDeniedException("Forbidden"),
        request);

    assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
    ApiResponse<Void> body = response.getBody();
    assertNotNull(body);
    assertFalse(body.isSuccess());
    assertEquals(403, body.getStatus());
    assertEquals("Access denied", body.getMessage());
  }

  @Test
  void handleUnhandledException_returnsGenericInternalServerError() {
    MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/boom");

    ResponseEntity<ApiResponse<Void>> response = handler.handleUnhandledException(
        new RuntimeException("Sensitive DB details"),
        request);

    assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, response.getStatusCode());
    ApiResponse<Void> body = response.getBody();
    assertNotNull(body);
    assertFalse(body.isSuccess());
    assertEquals(500, body.getStatus());
    assertEquals("An unexpected error occurred", body.getMessage());
  }

  private static final class SampleController {
    @SuppressWarnings("unused")
    void handle(String value) {
    }
  }
}

