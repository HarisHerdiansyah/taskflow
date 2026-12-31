package com.github.harisherdiansyah.taskflowapi.attachment.dto;

import com.github.harisherdiansyah.taskflowapi.attachment.AttachmentCategory;
import com.github.harisherdiansyah.taskflowapi.attachment.AttachmentScope;
import com.github.harisherdiansyah.taskflowapi.attachment.AttachmentUploadPolicy;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record CreateAttachmentUploadUrlRequest(
  @NotBlank(message = "Project code prefix is required")
  String codePrefix,

  @NotNull(message = "Attachment scope is required")
  AttachmentScope attachmentScope,

  @NotNull(message = "Ticket ID is required")
  UUID ticketId,

  @NotNull(message = "Attachment category is required")
  AttachmentCategory category,

  @NotBlank(message = "Attachment title is required")
  @Size(max = 255, message = "Attachment title must not exceed 255 characters")
  String title,

  @NotBlank(message = "MIME type is required")
  @Size(max = 150, message = "MIME type must not exceed 150 characters")
  String mimeType,

  @NotNull(message = "File size is required")
  @Positive(message = "File size must be greater than zero")
  @Max(
    value = AttachmentUploadPolicy.MAX_UPLOAD_SIZE_BYTES,
    message = "File size must not exceed 5 MB"
  )
  Long sizeBytes
) {}
