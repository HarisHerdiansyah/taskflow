package com.github.harisherdiansyah.taskflowapi.attachment.dto;

import jakarta.validation.constraints.NotBlank;

public record ConfirmAttachmentUploadRequest(
  @NotBlank(message = "Temporary object key is required") String objectKey
) {}
