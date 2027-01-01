package com.github.harisherdiansyah.taskflowapi.attachment.dto;

import com.github.harisherdiansyah.taskflowapi.attachment.AttachmentScope;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record CreateAttachmentLinkRequest(
  @NotBlank(message = "Project code prefix is required.") String codePrefix,
  @NotNull(message = "Attachment scope is required.")
  AttachmentScope attachmentScope,
  UUID sprintId,
  UUID ticketId,
  @NotBlank(message = "Attachment title is required.")
  @Size(
    max = 255,
    message = "Attachment title must not exceed 255 characters."
  )
  String title,
  @NotBlank(message = "External URL is required.")
  @Size(
    max = 2048,
    message = "External URL must not exceed 2048 characters."
  )
  String externalUrl
) {}
