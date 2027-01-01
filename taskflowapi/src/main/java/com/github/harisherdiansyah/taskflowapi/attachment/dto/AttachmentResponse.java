package com.github.harisherdiansyah.taskflowapi.attachment.dto;

import com.github.harisherdiansyah.taskflowapi.attachment.AttachmentCategory;
import com.github.harisherdiansyah.taskflowapi.attachment.AttachmentScope;
import jakarta.validation.constraints.NotNull;
import java.time.OffsetDateTime;
import java.util.UUID;

public record AttachmentResponse(
  @NotNull UUID id,
  @NotNull UUID projectId,
  UUID sprintId,
  UUID ticketId,
  @NotNull AttachmentScope attachmentScope,
  @NotNull AttachmentCategory category,
  @NotNull String title,
  String objectKey,
  String externalUrl,
  String mimeType,
  Long sizeBytes,
  @NotNull OffsetDateTime createdAt
) {}
