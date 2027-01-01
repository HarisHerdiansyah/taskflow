package com.github.harisherdiansyah.taskflowapi.attachment;

import com.github.harisherdiansyah.taskflowapi.common.exception.BadRequestException;
import com.github.harisherdiansyah.taskflowapi.common.exception.StorageUnavailableException;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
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
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest;

/**
 * Encapsulates S3-compatible object storage operations (Cloudflare R2 / MinIO)
 * and translates SDK errors into domain exceptions.
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class AttachmentStorageService {

  private final ObjectProvider<S3Client> s3ClientProvider;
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

  public ObjectMetadata headObject(String objectKey) {
    S3Client s3Client = requireS3Client();
    String configuredBucket = requireBucket();
    try {
      HeadObjectResponse response = s3Client.headObject(
        HeadObjectRequest.builder()
          .bucket(configuredBucket)
          .key(objectKey)
          .build()
      );
      return new ObjectMetadata(
        response.contentLength(),
        response.contentType()
      );
    } catch (S3Exception exception) {
      if (
        exception.statusCode() == 404 ||
        hasErrorCode(exception, "NoSuchKey")
      ) {
        throw new BadRequestException(
          "Uploaded object was not found in storage."
        );
      }
      throw new StorageUnavailableException(
        "Could not verify the uploaded object in storage.",
        exception
      );
    } catch (SdkClientException exception) {
      throw new StorageUnavailableException(
        "Could not verify the uploaded object in storage.",
        exception
      );
    }
  }

  public void copyObject(
    String sourceKey,
    String destinationKey,
    String mimeType
  ) {
    S3Client s3Client = requireS3Client();
    String configuredBucket = requireBucket();
    try {
      s3Client.copyObject(
        CopyObjectRequest.builder()
          .sourceBucket(configuredBucket)
          .sourceKey(sourceKey)
          .destinationBucket(configuredBucket)
          .destinationKey(destinationKey)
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

  /** Best-effort asynchronous object deletion (e.g., temporary upload cleanup). */
  @Async
  public void deleteObjectAsync(String objectKey) {
    S3Client s3Client = s3ClientProvider.getIfAvailable();
    if (s3Client == null || !StringUtils.hasText(bucket)) {
      log.warn(
        "Skipping async object deletion for {} because storage is not configured.",
        objectKey
      );
      return;
    }

    try {
      s3Client.deleteObject(
        DeleteObjectRequest.builder()
          .bucket(bucket.trim())
          .key(objectKey)
          .build()
      );
    } catch (SdkException exception) {
      log.warn("Could not delete object {} from storage.", objectKey, exception);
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

  private boolean hasErrorCode(S3Exception exception, String errorCode) {
    return (
      exception.awsErrorDetails() != null &&
      errorCode.equals(exception.awsErrorDetails().errorCode())
    );
  }

  public record PresignedUpload(String uploadUrl, OffsetDateTime expiresAt) {}

  public record ObjectMetadata(Long contentLength, String contentType) {}
}
