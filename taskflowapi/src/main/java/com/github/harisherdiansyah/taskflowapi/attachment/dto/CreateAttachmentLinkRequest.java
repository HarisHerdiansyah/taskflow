package com.github.harisherdiansyah.taskflowapi.attachment.dto;

import com.github.harisherdiansyah.taskflowapi.attachment.AttachmentScope;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record CreateAttachmentLinkRequest(
  @NotBlank(message = "Project code prefix is required")
  String codePrefix,

  @NotNull(message = "Attachment scope is required")
  AttachmentScope attachmentScope,

  @NotNull(message = "Ticket ID is required")
  UUID ticketId,

  @NotBlank(message = "Attachment title is required")
  @Size(max = 255, message = "Attachment title must not exceed 255 characters")
  String title,

  @NotBlank(message = "External URL is required")
  @Pattern(
    regexp = "(?i)^https?://.+",
    message = "External URL must use HTTP or HTTPS"
  )
  String externalUrl
) {}
