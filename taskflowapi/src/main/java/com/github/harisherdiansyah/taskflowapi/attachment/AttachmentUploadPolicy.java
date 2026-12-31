package com.github.harisherdiansyah.taskflowapi.attachment;

import java.time.Duration;

public final class AttachmentUploadPolicy {

  public static final long MAX_UPLOAD_SIZE_BYTES = 5_000_000L;
  public static final Duration UPLOAD_INTENT_TTL = Duration.ofMinutes(10);

  private AttachmentUploadPolicy() {}
}
