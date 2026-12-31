package com.github.harisherdiansyah.taskflowapi.attachment.dto;

import jakarta.validation.constraints.NotNull;
import java.time.OffsetDateTime;
import java.util.Map;

public record UploadUrlResponse(
  @NotNull String uploadUrl,
  @NotNull String objectKey,
  @NotNull OffsetDateTime expiresAt,
  @NotNull Map<String, String> requiredHeaders
) {}
