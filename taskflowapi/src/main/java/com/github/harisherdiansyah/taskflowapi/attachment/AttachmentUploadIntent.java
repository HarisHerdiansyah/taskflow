package com.github.harisherdiansyah.taskflowapi.attachment;

import java.util.UUID;

public record AttachmentUploadIntent(
  UUID userId,
  UUID projectId,
  String codePrefix,
  UUID sprintId,
  UUID ticketId,
  AttachmentScope attachmentScope,
  AttachmentCategory category,
  String title,
  String mimeType,
  Long sizeBytes
) {

  public static final String REDIS_KEY_PREFIX = "attachment:upload-intent:";

  public static String redisKey(String objectKey) {
    return REDIS_KEY_PREFIX + objectKey;
  }
}
