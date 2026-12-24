package com.github.harisherdiansyah.taskflowapi.common.exception;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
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
  void handleConflictExceptions_returnsConflictApiResponse() {
    MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/auth/register");

    ResponseEntity<ApiResponse<Void>> duplicateResponse = handler.handleDuplicateResource(
        new DuplicateResourceException("Email is already registered"),
        request);
    assertEquals(HttpStatus.CONFLICT, duplicateResponse.getStatusCode());
    assertEquals(409, duplicateResponse.getBody().getStatus());
    assertEquals("Email is already registered", duplicateResponse.getBody().getMessage());

    ResponseEntity<ApiResponse<Void>> integrityResponse = handler.handleDataIntegrityViolation(
        new DataIntegrityViolationException("duplicate key value violates unique constraint"),
        request);
    assertEquals(HttpStatus.CONFLICT, integrityResponse.getStatusCode());
    assertEquals(409, integrityResponse.getBody().getStatus());
    assertEquals("Resource already exists", integrityResponse.getBody().getMessage());
  }

  @Test
  void handleForbidden_returnsForbiddenApiResponse() {
    MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/auth/refresh");

    ResponseEntity<ApiResponse<Void>> response = handler.handleForbidden(
        new ForbiddenException("Refresh token session is invalid or expired."),
        request);

    assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
    ApiResponse<Void> body = response.getBody();
    assertNotNull(body);
    assertFalse(body.isSuccess());
    assertEquals(403, body.getStatus());
    assertEquals("Refresh token session is invalid or expired.", body.getMessage());
    assertEquals("/api/auth/refresh", body.getPath());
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

  @Test
  void handleBadRequest_returnsBadRequestApiResponse() {
    MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/auth/verify-email");

    ResponseEntity<ApiResponse<Void>> response = handler.handleBadRequest(
        new BadRequestException("Token is already invalid."),
        request);

    assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
    ApiResponse<Void> body = response.getBody();
    assertNotNull(body);
    assertFalse(body.isSuccess());
    assertEquals(400, body.getStatus());
    assertEquals("Token is already invalid.", body.getMessage());
  }

  @Test
  void handleDisabled_returnsForbiddenApiResponse() {
    MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/auth/login");

    ResponseEntity<ApiResponse<Void>> response = handler.handleDisabled(
        new DisabledException("User is disabled"),
        request);

    assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
    ApiResponse<Void> body = response.getBody();
    assertNotNull(body);
    assertFalse(body.isSuccess());
    assertEquals(403, body.getStatus());
    assertEquals("Please verify your email before logging in.", body.getMessage());
  }

  @Test
  void handleAuthentication_mapsBadCredentialsToSemanticMessage() {
    MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/auth/login");

    ResponseEntity<ApiResponse<Void>> response = handler.handleAuthentication(
        new BadCredentialsException("Bad credentials"),
        request);

    assertEquals(HttpStatus.UNAUTHORIZED, response.getStatusCode());
    ApiResponse<Void> body = response.getBody();
    assertNotNull(body);
    assertFalse(body.isSuccess());
    assertEquals(401, body.getStatus());
    assertEquals("Incorrect password. Please try again.", body.getMessage());
  }

  private static final class SampleController {
    @SuppressWarnings("unused")
    void handle(String value) {
    }
  }
}

