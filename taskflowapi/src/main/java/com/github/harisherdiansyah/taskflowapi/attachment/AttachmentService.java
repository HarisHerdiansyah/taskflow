package com.github.harisherdiansyah.taskflowapi.attachment;

import com.github.harisherdiansyah.taskflowapi.attachment.dto.AttachmentResponse;
import com.github.harisherdiansyah.taskflowapi.attachment.dto.ConfirmAttachmentUploadRequest;
import com.github.harisherdiansyah.taskflowapi.attachment.dto.CreateAttachmentLinkRequest;
import com.github.harisherdiansyah.taskflowapi.attachment.dto.CreateAttachmentUploadUrlRequest;
import com.github.harisherdiansyah.taskflowapi.attachment.dto.UploadUrlResponse;
import com.github.harisherdiansyah.taskflowapi.common.exception.BadRequestException;
import com.github.harisherdiansyah.taskflowapi.common.exception.ConflictException;
import com.github.harisherdiansyah.taskflowapi.common.exception.ForbiddenException;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

/**
 * Coordinates attachment upload URL creation, idempotent upload confirmation,
 * and related attachment workflows.
 */
@Service
@Slf4j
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

  /**
   * Idempotently confirms a temporary object upload, promotes it from
   * {@code tmp/{uuid}} to {@code attachments/{uuid}}, persists the attachment
   * row in PostgreSQL, and cleans up temporary Redis/storage state.
   */
  public AttachmentConfirmationResult confirmUpload(
    UUID userId,
    ConfirmAttachmentUploadRequest request
  ) {
    String temporaryKey = request.objectKey();
    String finalKey = AttachmentUploadPolicy.toFinalKey(temporaryKey);

    Optional<AttachmentResponse> existing =
      attachmentPersistenceService.findByObjectKeyForUser(finalKey, userId);
    if (existing.isPresent()) {
      return new AttachmentConfirmationResult(existing.get(), false);
    }

    AttachmentUploadIntent intent = getUploadIntent(temporaryKey, userId);
    attachmentPersistenceService.authorizeUploadIntent(userId, intent);

    AttachmentStorageService.ObjectMetadata uploadedObject =
      attachmentStorageService.headObject(temporaryKey);
    validateUploadedObject(uploadedObject, intent);
    attachmentStorageService.copyObject(
      temporaryKey,
      finalKey,
      intent.mimeType()
    );

    AttachmentResponse saved;
    try {
      saved = attachmentPersistenceService.createConfirmedAttachment(
        userId,
        intent,
        finalKey
      );
    } catch (DataIntegrityViolationException exception) {
      Optional<AttachmentResponse> concurrent =
        attachmentPersistenceService.findByObjectKeyForUser(finalKey, userId);
      if (concurrent.isEmpty()) {
        throw exception;
      }
      cleanupAfterConfirmation(temporaryKey);
      return new AttachmentConfirmationResult(concurrent.get(), false);
    }

    cleanupAfterConfirmation(temporaryKey);
    return new AttachmentConfirmationResult(saved, true);
  }

  /**
   * Validates scope target and external URL policy, then persists a link
   * attachment without touching Redis or object storage.
   */
  public AttachmentResponse createLink(
    UUID userId,
    CreateAttachmentLinkRequest request
  ) {
    AttachmentUploadPolicy.validateScopeTarget(
      request.attachmentScope(),
      request.sprintId(),
      request.ticketId()
    );
    String normalizedUrl =
      AttachmentUploadPolicy.normalizeAndValidateExternalUrl(
        request.externalUrl()
      );
    String title = request.title().trim();

    return attachmentPersistenceService.createLinkAttachment(
      userId,
      request.codePrefix(),
      request.attachmentScope(),
      request.sprintId(),
      request.ticketId(),
      title,
      normalizedUrl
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

  private AttachmentUploadIntent getUploadIntent(
    String temporaryKey,
    UUID userId
  ) {
    String serializedIntent = redisTemplate
      .opsForValue()
      .get(AttachmentUploadIntent.redisKey(temporaryKey));
    if (!StringUtils.hasText(serializedIntent)) {
      throw new BadRequestException(
        "Upload intent is missing or expired. Request a new upload URL."
      );
    }

    AttachmentUploadIntent intent = readUploadIntent(serializedIntent);
    validateUploadIntent(intent);
    if (!userId.equals(intent.userId())) {
      throw new ForbiddenException(
        "This upload intent belongs to another user."
      );
    }
    return intent;
  }

  private AttachmentUploadIntent readUploadIntent(String serializedIntent) {
    try {
      return objectMapper.readValue(
        serializedIntent,
        AttachmentUploadIntent.class
      );
    } catch (JacksonException exception) {
      throw new IllegalStateException(
        "Could not read the attachment upload intent.",
        exception
      );
    }
  }

  private void validateUploadIntent(AttachmentUploadIntent intent) {
    if (
      intent == null ||
      intent.userId() == null ||
      intent.projectId() == null ||
      !StringUtils.hasText(intent.codePrefix()) ||
      !StringUtils.hasText(intent.title())
    ) {
      throw new ConflictException("Upload intent is invalid.");
    }
    try {
      AttachmentUploadPolicy.validateScopeTarget(
        intent.attachmentScope(),
        intent.sprintId(),
        intent.ticketId()
      );
      AttachmentUploadPolicy.normalizeAndValidateMimeType(
        intent.category(),
        intent.mimeType()
      );
      AttachmentUploadPolicy.validateFileSize(intent.sizeBytes());
    } catch (BadRequestException exception) {
      throw new ConflictException("Upload intent is invalid.");
    }
  }

  private void validateUploadedObject(
    AttachmentStorageService.ObjectMetadata uploadedObject,
    AttachmentUploadIntent intent
  ) {
    Long actualSize = uploadedObject.contentLength();
    if (
      actualSize == null ||
      actualSize <= 0 ||
      actualSize > AttachmentUploadPolicy.MAX_UPLOAD_SIZE_BYTES ||
      !actualSize.equals(intent.sizeBytes())
    ) {
      throw new BadRequestException(
        "Uploaded object size does not match the upload intent."
      );
    }
    if (
      !StringUtils.hasText(uploadedObject.contentType()) ||
      !uploadedObject.contentType().equalsIgnoreCase(intent.mimeType())
    ) {
      throw new BadRequestException(
        "Uploaded object MIME type does not match the upload intent."
      );
    }
  }

  private void cleanupAfterConfirmation(String temporaryKey) {
    try {
      redisTemplate.delete(AttachmentUploadIntent.redisKey(temporaryKey));
    } catch (DataAccessException exception) {
      log.warn(
        "Could not delete Redis attachment intent for {}.",
        temporaryKey,
        exception
      );
    }
    attachmentStorageService.deleteObjectAsync(temporaryKey);
  }
}
