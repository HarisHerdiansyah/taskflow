package com.github.harisherdiansyah.taskflowapi.attachment;

import com.github.harisherdiansyah.taskflowapi.attachment.dto.CreateAttachmentUploadUrlRequest;
import com.github.harisherdiansyah.taskflowapi.attachment.dto.UploadUrlResponse;
import com.github.harisherdiansyah.taskflowapi.common.exception.BadRequestException;
import com.github.harisherdiansyah.taskflowapi.common.exception.StorageUnavailableException;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

@Service
@RequiredArgsConstructor
public class AttachmentService {

  private final AttachmentPersistenceService attachmentPersistenceService;
  private final StringRedisTemplate redisTemplate;
  private final ObjectProvider<S3Presigner> presignerProvider;
  private final ObjectMapper objectMapper;

  @Value("${app.storage.r2.bucket:}")
  private String bucket;

  public UploadUrlResponse createUploadUrl(
    UUID userId,
    CreateAttachmentUploadUrlRequest request
  ) {
    validateRequest(request);
    AttachmentPersistenceService.AuthorizedTarget target =
      attachmentPersistenceService.authorizeTicketTarget(
        request.codePrefix(),
        request.ticketId(),
        userId
      );

    S3Presigner presigner = requirePresigner();
    String configuredBucket = requireBucket();
    String mimeType = request.mimeType().trim();
    String title = request.title().trim();
    String objectKey = "tmp/" + UUID.randomUUID();
    OffsetDateTime expiresAt = OffsetDateTime.now(ZoneOffset.UTC).plus(
      AttachmentUploadPolicy.UPLOAD_INTENT_TTL
    );

    PutObjectRequest putObjectRequest = PutObjectRequest.builder()
      .bucket(configuredBucket)
      .key(objectKey)
      .contentType(mimeType)
      .contentLength(request.sizeBytes())
      .build();
    PutObjectPresignRequest presignRequest = PutObjectPresignRequest.builder()
      .signatureDuration(AttachmentUploadPolicy.UPLOAD_INTENT_TTL)
      .putObjectRequest(putObjectRequest)
      .build();

    String uploadUrl;
    try {
      uploadUrl = presigner
        .presignPutObject(presignRequest)
        .url()
        .toString();
    } catch (SdkClientException exception) {
      throw new StorageUnavailableException(
        "Could not create an upload URL.",
        exception
      );
    }

    AttachmentUploadIntent intent = new AttachmentUploadIntent(
      userId,
      target.projectId(),
      target.codePrefix(),
      target.ticketId(),
      request.attachmentScope(),
      request.category(),
      title,
      mimeType,
      request.sizeBytes()
    );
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

    return new UploadUrlResponse(
      uploadUrl,
      objectKey,
      expiresAt,
      Map.of("Content-Type", mimeType)
    );
  }

  private void validateRequest(CreateAttachmentUploadUrlRequest request) {
    if (request.attachmentScope() != AttachmentScope.ticket) {
      throw new BadRequestException(
        "Only ticket-scoped attachments are currently supported."
      );
    }
    if (request.category() == AttachmentCategory.link) {
      throw new BadRequestException(
        "Link attachments must use the link endpoint."
      );
    }
    if (request.sizeBytes() > AttachmentUploadPolicy.MAX_UPLOAD_SIZE_BYTES) {
      throw new BadRequestException("File size must not exceed 5 MB.");
    }
  }

  private S3Presigner requirePresigner() {
    S3Presigner presigner = presignerProvider.getIfAvailable();
    if (presigner == null) {
      throw new StorageUnavailableException(
        "Object storage is disabled or not configured."
      );
    }
    return presigner;
  }

  private String requireBucket() {
    if (!StringUtils.hasText(bucket)) {
      throw new StorageUnavailableException(
        "Object storage bucket is not configured."
      );
    }
    return bucket;
  }
}
