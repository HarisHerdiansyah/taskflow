package com.github.harisherdiansyah.taskflowapi.attachment;

import com.github.harisherdiansyah.taskflowapi.attachment.dto.CreateAttachmentUploadUrlRequest;
import com.github.harisherdiansyah.taskflowapi.attachment.dto.UploadUrlResponse;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

/**
 * Coordinates attachment upload URL creation and related attachment workflows.
 */
@Service
@RequiredArgsConstructor
public class AttachmentService {

  private final AttachmentPersistenceService attachmentPersistenceService;
  private final AttachmentStorageService attachmentStorageService;
  private final StringRedisTemplate redisTemplate;
  private final ObjectMapper objectMapper;

  /**
   * Validates upload policy, authorizes the target across project/sprint/ticket
   * scopes, generates a presigned PUT URL, and records the upload intent in Redis.
   */
  public UploadUrlResponse createUploadUrl(
    UUID userId,
    CreateAttachmentUploadUrlRequest request
  ) {
    AttachmentUploadPolicy.validateScopeTarget(
      request.attachmentScope(),
      request.sprintId(),
      request.ticketId()
    );
    String mimeType = AttachmentUploadPolicy.normalizeAndValidateMimeType(
      request.category(),
      request.mimeType()
    );
    AttachmentUploadPolicy.validateFileSize(request.sizeBytes());

    String title = request.title().trim();
    AttachmentPersistenceService.AuthorizedTarget target =
      attachmentPersistenceService.authorizeTarget(
        request.codePrefix(),
        request.attachmentScope(),
        request.sprintId(),
        request.ticketId(),
        userId
      );

    String objectKey = AttachmentUploadPolicy.generateTemporaryKey();
    AttachmentStorageService.PresignedUpload presignedUpload =
      attachmentStorageService.generateUploadUrl(
        objectKey,
        mimeType,
        request.sizeBytes()
      );

    AttachmentUploadIntent intent = new AttachmentUploadIntent(
      userId,
      target.projectId(),
      target.codePrefix(),
      target.sprintId(),
      target.ticketId(),
      request.attachmentScope(),
      request.category(),
      title,
      mimeType,
      request.sizeBytes()
    );
    storeUploadIntent(objectKey, intent);

    return new UploadUrlResponse(
      presignedUpload.uploadUrl(),
      objectKey,
      presignedUpload.expiresAt(),
      Map.of("Content-Type", mimeType)
    );
  }

  private void storeUploadIntent(
    String objectKey,
    AttachmentUploadIntent intent
  ) {
    try {
      redisTemplate
        .opsForValue()
        .set(
          AttachmentUploadIntent.redisKey(objectKey),
          objectMapper.writeValueAsString(intent),
          AttachmentUploadPolicy.UPLOAD_INTENT_TTL
        );
    } catch (JacksonException exception) {
      throw new IllegalStateException(
        "Could not serialize the attachment upload intent.",
        exception
      );
    }
  }
}
