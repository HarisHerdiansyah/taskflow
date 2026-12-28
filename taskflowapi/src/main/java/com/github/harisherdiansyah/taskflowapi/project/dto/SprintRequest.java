package com.github.harisherdiansyah.taskflowapi.project.dto;

import com.github.harisherdiansyah.taskflowapi.project.SprintStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.OffsetDateTime;

/** Payload for creating or updating a sprint within a project. */
public record SprintRequest(
  @NotBlank(message = "Sprint title is required")
  @Size(max = 255, message = "Sprint title must not exceed 255 characters")
  String title,

  String description,

  @NotNull(message = "Start date is required")
  OffsetDateTime startDate,

  @NotNull(message = "End date is required")
  OffsetDateTime endDate,

  @NotNull(message = "Sprint status is required")
  SprintStatus status
) {}
