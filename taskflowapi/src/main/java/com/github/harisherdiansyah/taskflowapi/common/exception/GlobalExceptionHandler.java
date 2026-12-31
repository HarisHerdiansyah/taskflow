package com.github.harisherdiansyah.taskflowapi.common.exception;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import com.github.harisherdiansyah.taskflowapi.common.util.ApiResponse;

import jakarta.persistence.OptimisticLockException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;

/**
 * Global exception handler that normalizes all API error responses into
 * {@link ApiResponse}.
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

  @ExceptionHandler(DataNotFoundException.class)
  public ResponseEntity<ApiResponse<Void>> handleDataNotFound(
      DataNotFoundException ex,
      HttpServletRequest request) {
    return buildErrorResponse(HttpStatus.NOT_FOUND, ex.getMessage(), null, request);
  }

  @ExceptionHandler(BadRequestException.class)
  public ResponseEntity<ApiResponse<Void>> handleBadRequest(
      BadRequestException ex,
      HttpServletRequest request) {
    return buildErrorResponse(HttpStatus.BAD_REQUEST, ex.getMessage(), null, request);
  }

  @ExceptionHandler(DuplicateResourceException.class)
  public ResponseEntity<ApiResponse<Void>> handleDuplicateResource(
      DuplicateResourceException ex,
      HttpServletRequest request) {
    return buildErrorResponse(HttpStatus.CONFLICT, ex.getMessage(), null, request);
  }

  @ExceptionHandler(ConflictException.class)
  public ResponseEntity<ApiResponse<Void>> handleConflict(
      ConflictException ex,
      HttpServletRequest request) {
    return buildErrorResponse(HttpStatus.CONFLICT, ex.getMessage(), null, request);
  }

  @ExceptionHandler({
      ObjectOptimisticLockingFailureException.class,
      OptimisticLockException.class
  })
  public ResponseEntity<ApiResponse<Void>> handleOptimisticLock(
      Exception ex,
      HttpServletRequest request) {
    return buildErrorResponse(
        HttpStatus.CONFLICT,
        "The resource was modified by another user. Please refresh and try again.",
        null,
        request);
  }

  @ExceptionHandler(DataIntegrityViolationException.class)
  public ResponseEntity<ApiResponse<Void>> handleDataIntegrityViolation(
      DataIntegrityViolationException ex,
      HttpServletRequest request) {
    return buildErrorResponse(HttpStatus.CONFLICT, "Resource already exists", null, request);
  }

  @ExceptionHandler(NoResourceFoundException.class)
  public ResponseEntity<ApiResponse<Void>> handleNoResourceFound(
      NoResourceFoundException ex,
      HttpServletRequest request) {
    return buildErrorResponse(HttpStatus.NOT_FOUND, "Resource not found", null, request);
  }

  @ExceptionHandler(MethodArgumentNotValidException.class)
  public ResponseEntity<ApiResponse<Void>> handleValidationErrors(
      MethodArgumentNotValidException ex,
      HttpServletRequest request) {
    Map<String, String> fieldErrors = new LinkedHashMap<>();
    for (FieldError error : ex.getBindingResult().getFieldErrors()) {
      fieldErrors.putIfAbsent(error.getField(), error.getDefaultMessage());
    }
    return buildErrorResponse(HttpStatus.BAD_REQUEST, "Validation failed", fieldErrors, request);
  }

  @ExceptionHandler(ConstraintViolationException.class)
  public ResponseEntity<ApiResponse<Void>> handleConstraintViolation(
      ConstraintViolationException ex,
      HttpServletRequest request) {
    Map<String, String> violations = new LinkedHashMap<>();
    ex.getConstraintViolations()
        .forEach(violation -> violations.putIfAbsent(violation.getPropertyPath().toString(), violation.getMessage()));
    return buildErrorResponse(HttpStatus.BAD_REQUEST, "Validation failed", violations, request);
  }

  @ExceptionHandler({
      HttpMessageNotReadableException.class,
      MethodArgumentTypeMismatchException.class,
      IllegalArgumentException.class
  })
  public ResponseEntity<ApiResponse<Void>> handleBadRequest(
      Exception ex,
      HttpServletRequest request) {
    String message = ex instanceof HttpMessageNotReadableException
        ? "Malformed JSON request"
        : ex.getMessage();
    return buildErrorResponse(HttpStatus.BAD_REQUEST, message, null, request);
  }

  @ExceptionHandler(DisabledException.class)
  public ResponseEntity<ApiResponse<Void>> handleDisabled(
      DisabledException ex,
      HttpServletRequest request) {
    return buildErrorResponse(
        HttpStatus.FORBIDDEN,
        "Please verify your email before logging in.",
        null,
        request);
  }

  @ExceptionHandler(AuthenticationException.class)
  public ResponseEntity<ApiResponse<Void>> handleAuthentication(
      AuthenticationException ex,
      HttpServletRequest request) {
    String message = ex instanceof BadCredentialsException
        ? "Incorrect password. Please try again."
        : ex.getMessage();
    return buildErrorResponse(HttpStatus.UNAUTHORIZED, message, null, request);
  }

  @ExceptionHandler(AccessDeniedException.class)
  public ResponseEntity<ApiResponse<Void>> handleAccessDenied(
      AccessDeniedException ex,
      HttpServletRequest request) {
    return buildErrorResponse(HttpStatus.FORBIDDEN, "Access denied", null, request);
  }

  @ExceptionHandler(ForbiddenException.class)
  public ResponseEntity<ApiResponse<Void>> handleForbidden(
      ForbiddenException ex,
      HttpServletRequest request) {
    return buildErrorResponse(HttpStatus.FORBIDDEN, ex.getMessage(), null, request);
  }

  @ExceptionHandler(StorageUnavailableException.class)
  public ResponseEntity<ApiResponse<Void>> handleStorageUnavailable(
      StorageUnavailableException ex,
      HttpServletRequest request) {
    return buildErrorResponse(HttpStatus.SERVICE_UNAVAILABLE, ex.getMessage(), null, request);
  }

  @ExceptionHandler(Exception.class)
  public ResponseEntity<ApiResponse<Void>> handleUnhandledException(
      Exception ex,
      HttpServletRequest request) {
    log.error("Unhandled exception at {} {}", request.getMethod(), request.getRequestURI(), ex);
    return buildErrorResponse(
        HttpStatus.INTERNAL_SERVER_ERROR,
        "An unexpected error occurred",
        null,
        request);
  }

  private ResponseEntity<ApiResponse<Void>> buildErrorResponse(
      HttpStatus status,
      String message,
      Map<String, String> errors,
      HttpServletRequest request) {
    return ResponseEntity
        .status(status)
        .body(ApiResponse.error(status, message, errors, request.getRequestURI()));
  }
}
