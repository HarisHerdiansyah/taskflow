package com.github.harisherdiansyah.taskflowapi.attachment;

import com.github.harisherdiansyah.taskflowapi.common.exception.StorageUnavailableException;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest;

/**
 * Encapsulates S3-compatible object storage operations (Cloudflare R2 / MinIO)
 * and translates SDK errors into {@link StorageUnavailableException}.
 */
@Service
@RequiredArgsConstructor
public class AttachmentStorageService {

  private final ObjectProvider<S3Presigner> presignerProvider;

  @Value("${app.storage.r2.bucket:}")
  private String bucket;

  public PresignedUpload generateUploadUrl(
    String objectKey,
    String mimeType,
    long sizeBytes
  ) {
    S3Presigner presigner = requirePresigner();
    String configuredBucket = requireBucket();
    OffsetDateTime expiresAt = OffsetDateTime.now(ZoneOffset.UTC).plus(
      AttachmentUploadPolicy.UPLOAD_INTENT_TTL
    );

    PutObjectRequest putObjectRequest = PutObjectRequest.builder()
      .bucket(configuredBucket)
      .key(objectKey)
      .contentType(mimeType)
      .contentLength(sizeBytes)
      .build();
    PutObjectPresignRequest presignRequest = PutObjectPresignRequest.builder()
      .signatureDuration(AttachmentUploadPolicy.UPLOAD_INTENT_TTL)
      .putObjectRequest(putObjectRequest)
      .build();

    try {
      String uploadUrl = presigner
        .presignPutObject(presignRequest)
        .url()
        .toString();
      return new PresignedUpload(uploadUrl, expiresAt);
    } catch (SdkClientException exception) {
      throw new StorageUnavailableException(
        "Could not create an upload URL.",
        exception
      );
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
    return bucket.trim();
  }

  public record PresignedUpload(String uploadUrl, OffsetDateTime expiresAt) {}
}
