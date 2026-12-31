package com.github.harisherdiansyah.taskflowapi.attachment;

import com.github.harisherdiansyah.taskflowapi.attachment.dto.AttachmentResponse;

public record AttachmentConfirmationResult(
  AttachmentResponse attachment,
  boolean created
) {}
