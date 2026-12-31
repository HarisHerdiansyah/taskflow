package com.github.harisherdiansyah.taskflowapi.attachment;

import com.github.harisherdiansyah.taskflowapi.attachment.dto.AttachmentResponse;
import com.github.harisherdiansyah.taskflowapi.attachment.dto.ConfirmAttachmentUploadRequest;
import com.github.harisherdiansyah.taskflowapi.common.exception.BadRequestException;
import com.github.harisherdiansyah.taskflowapi.common.exception.ConflictException;
import com.github.harisherdiansyah.taskflowapi.common.exception.ForbiddenException;
import com.github.harisherdiansyah.taskflowapi.common.exception.StorageUnavailableException;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.CopyObjectRequest;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectResponse;
import software.amazon.awssdk.services.s3.model.MetadataDirective;
import software.amazon.awssdk.services.s3.model.S3Exception;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

@Service
@Slf4j
@RequiredArgsConstructor
public class AttachmentConfirmationService {

  private final AttachmentPersistenceService attachmentPersistenceService;
  private final StringRedisTemplate redisTemplate;
  private final ObjectProvider<S3Client> s3ClientProvider;
  private final ObjectMapper objectMapper;

  @Value("${app.storage.r2.bucket:}")
  private String bucket;

  public AttachmentConfirmationResult confirmUpload(
    UUID userId,
    ConfirmAttachmentUploadRequest request
  ) {
    String temporaryKey = request.objectKey();
    String finalKey = "attachments/" + parseTemporaryObjectKey(temporaryKey);
    Optional<AttachmentResponse> existing =
      attachmentPersistenceService.findByObjectKeyForUser(finalKey, userId);
    if (existing.isPresent()) {
      return new AttachmentConfirmationResult(existing.get(), false);
    }

    AttachmentUploadIntent intent = getUploadIntent(temporaryKey, userId);
    attachmentPersistenceService.authorizeUploadIntent(userId, intent);

    S3Client s3Client = requireS3Client();
    String configuredBucket = requireBucket();
    HeadObjectResponse temporaryObject = headObject(
      s3Client,
      configuredBucket,
      temporaryKey,
      true
    );
    validateUploadedObject(temporaryObject, intent);
    copyToFinalObject(
      s3Client,
      configuredBucket,
      temporaryKey,
      finalKey,
      intent.mimeType()
    );
    validateUploadedObject(
      headObject(s3Client, configuredBucket, finalKey, false),
      intent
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
      cleanupAfterConfirmation(s3Client, configuredBucket, temporaryKey);
      return new AttachmentConfirmationResult(concurrent.get(), false);
    }

    cleanupAfterConfirmation(s3Client, configuredBucket, temporaryKey);
    return new AttachmentConfirmationResult(saved, true);
  }

  private AttachmentUploadIntent getUploadIntent(
    String temporaryKey,
    UUID userId
  ) {
    String serializedIntent = redisTemplate.opsForValue().get(
      AttachmentUploadIntent.redisKey(temporaryKey)
    );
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

  private UUID parseTemporaryObjectKey(String objectKey) {
    if (
      objectKey == null ||
      !objectKey.matches(
        "^tmp/[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$"
      )
    ) {
      throw new BadRequestException("Temporary object key is invalid.");
    }
    return UUID.fromString(objectKey.substring("tmp/".length()));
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
      intent.ticketId() == null ||
      intent.attachmentScope() == null ||
      intent.category() == null ||
      !StringUtils.hasText(intent.title()) ||
      !StringUtils.hasText(intent.mimeType()) ||
      intent.sizeBytes() == null ||
      intent.sizeBytes() <= 0 ||
      intent.sizeBytes() > AttachmentUploadPolicy.MAX_UPLOAD_SIZE_BYTES
    ) {
      throw new ConflictException("Upload intent is invalid.");
    }
    if (
      intent.attachmentScope() != AttachmentScope.ticket ||
      intent.category() == AttachmentCategory.link
    ) {
      throw new ConflictException("Upload intent is invalid.");
    }
  }

  private S3Client requireS3Client() {
    S3Client s3Client = s3ClientProvider.getIfAvailable();
    if (s3Client == null) {
      throw new StorageUnavailableException(
        "Object storage is disabled or not configured."
      );
    }
    return s3Client;
  }

  private String requireBucket() {
    if (!StringUtils.hasText(bucket)) {
      throw new StorageUnavailableException(
        "Object storage bucket is not configured."
      );
    }
    return bucket;
  }

  private HeadObjectResponse headObject(
    S3Client s3Client,
    String bucket,
    String objectKey,
    boolean temporaryObject
  ) {
    try {
      return s3Client.headObject(
        HeadObjectRequest.builder()
          .bucket(bucket)
          .key(objectKey)
          .build()
      );
    } catch (S3Exception exception) {
      if (
        exception.statusCode() == 404 ||
        hasErrorCode(exception, "NoSuchKey")
      ) {
        if (!temporaryObject) {
          throw new StorageUnavailableException(
            "Promoted object could not be verified in storage.",
            exception
          );
        }
        throw new BadRequestException(
          "Uploaded object was not found in storage."
        );
      }
      throw new StorageUnavailableException(
        temporaryObject
          ? "Could not verify the uploaded object in storage."
          : "Could not verify the promoted object in storage.",
        exception
      );
    } catch (SdkClientException exception) {
      throw new StorageUnavailableException(
        temporaryObject
          ? "Could not verify the uploaded object in storage."
          : "Could not verify the promoted object in storage.",
        exception
      );
    }
  }

  private void validateUploadedObject(
    HeadObjectResponse uploadedObject,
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

  private void copyToFinalObject(
    S3Client s3Client,
    String bucket,
    String temporaryKey,
    String finalKey,
    String mimeType
  ) {
    try {
      s3Client.copyObject(
        CopyObjectRequest.builder()
          .destinationBucket(bucket)
          .destinationKey(finalKey)
          .sourceBucket(bucket)
          .sourceKey(temporaryKey)
          .metadataDirective(MetadataDirective.REPLACE)
          .contentType(mimeType)
          .build()
      );
    } catch (S3Exception | SdkClientException exception) {
      throw new StorageUnavailableException(
        "Could not promote the uploaded object in storage.",
        exception
      );
    }
  }

  private boolean hasErrorCode(S3Exception exception, String errorCode) {
    return (
      exception.awsErrorDetails() != null &&
      errorCode.equals(exception.awsErrorDetails().errorCode())
    );
  }

  private void cleanupAfterConfirmation(
    S3Client s3Client,
    String bucket,
    String temporaryKey
  ) {
    try {
      redisTemplate.delete(AttachmentUploadIntent.redisKey(temporaryKey));
    } catch (DataAccessException exception) {
      log.warn(
        "Could not delete Redis attachment intent for {}.",
        temporaryKey,
        exception
      );
    }

    try {
      s3Client.deleteObject(
        DeleteObjectRequest.builder()
          .bucket(bucket)
          .key(temporaryKey)
          .build()
      );
    } catch (SdkException exception) {
      log.warn(
        "Could not delete temporary attachment object {}.",
        temporaryKey,
        exception
      );
    }
  }
}
