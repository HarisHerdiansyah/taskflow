package com.github.harisherdiansyah.taskflowapi.common.util;

import java.time.Instant;
import java.util.Map;

import org.springframework.http.HttpStatus;

import com.fasterxml.jackson.annotation.JsonInclude;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Standard API response envelope for both success and error payloads.
 */
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ApiResponse<T> {

  @NotNull
  private boolean success;

  @NotNull
  private int status;

  @NotNull
  private String message;

  private T data;

  private Map<String, String> errors;

  private String path;

  @NotNull
  @Builder.Default
  private Instant timestamp = Instant.now();

  public static ApiResponse<Void> success(HttpStatus status, String message) {
    return success(status, message, null);
  }

  public static <T> ApiResponse<T> success(HttpStatus status, String message, T data) {
    return ApiResponse.<T>builder()
        .success(true)
        .status(status.value())
        .message(message)
        .data(data)
        .timestamp(Instant.now())
        .build();
  }

  public static ApiResponse<Void> error(HttpStatus status, String message, String path) {
    return error(status, message, null, path);
  }

  public static ApiResponse<Void> error(
      HttpStatus status,
      String message,
      Map<String, String> errors,
      String path) {
    return ApiResponse.<Void>builder()
        .success(false)
        .status(status.value())
        .message(message)
        .errors(errors)
        .path(path)
        .timestamp(Instant.now())
        .build();
  }
}
