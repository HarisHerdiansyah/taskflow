package com.github.harisherdiansyah.taskflowapi.attachment;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.github.harisherdiansyah.taskflowapi.common.exception.BadRequestException;
import com.github.harisherdiansyah.taskflowapi.common.exception.StorageUnavailableException;
import java.net.URI;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.test.util.ReflectionTestUtils;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.model.CopyObjectRequest;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectResponse;
import software.amazon.awssdk.services.s3.model.MetadataDirective;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.PresignedPutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest;

@ExtendWith(MockitoExtension.class)
class AttachmentStorageServiceTest {

  @Mock
  private ObjectProvider<S3Client> s3ClientProvider;

  @Mock
  private S3Client s3Client;

  @Mock
  private ObjectProvider<S3Presigner> presignerProvider;

  @Mock
  private S3Presigner presigner;

  @Mock
  private PresignedPutObjectRequest presignedRequest;

  private AttachmentStorageService storageService;

  @BeforeEach
  void setUp() {
    storageService = new AttachmentStorageService(
      s3ClientProvider,
      presignerProvider
    );
    ReflectionTestUtils.setField(
      storageService,
      "bucket",
      "taskflow-attachments"
    );
  }

  @Test
  void generateUploadUrlSignsBucketKeyContentTypeAndLength() throws Exception {
    when(presignerProvider.getIfAvailable()).thenReturn(presigner);
    when(presigner.presignPutObject(any(PutObjectPresignRequest.class)))
      .thenReturn(presignedRequest);
    when(presignedRequest.url()).thenReturn(
      URI.create("https://storage.example/upload").toURL()
    );

    AttachmentStorageService.PresignedUpload result =
      storageService.generateUploadUrl("tmp/object-1", "image/webp", 2_048L);

    assertEquals("https://storage.example/upload", result.uploadUrl());
    assertNotNull(result.expiresAt());

    ArgumentCaptor<PutObjectPresignRequest> captor = ArgumentCaptor.forClass(
      PutObjectPresignRequest.class
    );
    verify(presigner).presignPutObject(captor.capture());
    PutObjectRequest putObjectRequest = captor.getValue().putObjectRequest();
    assertEquals("taskflow-attachments", putObjectRequest.bucket());
    assertEquals("tmp/object-1", putObjectRequest.key());
    assertEquals("image/webp", putObjectRequest.contentType());
    assertEquals(2_048L, putObjectRequest.contentLength());
    assertEquals(
      AttachmentUploadPolicy.UPLOAD_INTENT_TTL,
      captor.getValue().signatureDuration()
    );
  }

  @Test
  void generateUploadUrlThrowsWhenPresignerDisabledOrBucketMissing() {
    when(presignerProvider.getIfAvailable()).thenReturn(null);
    assertThrows(
      StorageUnavailableException.class,
      () ->
        storageService.generateUploadUrl("tmp/object-1", "image/webp", 1_024L)
    );

    when(presignerProvider.getIfAvailable()).thenReturn(presigner);
    ReflectionTestUtils.setField(storageService, "bucket", "   ");
    assertThrows(
      StorageUnavailableException.class,
      () ->
        storageService.generateUploadUrl("tmp/object-1", "image/webp", 1_024L)
    );
  }

  @Test
  void generateUploadUrlTranslatesSdkClientException() {
    when(presignerProvider.getIfAvailable()).thenReturn(presigner);
    when(presigner.presignPutObject(any(PutObjectPresignRequest.class)))
      .thenThrow(SdkClientException.create("connection failed"));

    assertThrows(
      StorageUnavailableException.class,
      () ->
        storageService.generateUploadUrl("tmp/object-1", "image/webp", 1_024L)
    );
  }

  @Test
  void headObjectReturnsMetadataAndMapsNotFoundAndServerErrors() {
    when(s3ClientProvider.getIfAvailable()).thenReturn(s3Client);
    when(s3Client.headObject(any(HeadObjectRequest.class))).thenReturn(
      HeadObjectResponse.builder()
        .contentLength(1_024L)
        .contentType("image/webp")
        .build()
    );

    AttachmentStorageService.ObjectMetadata metadata =
      storageService.headObject("tmp/object-1");
    assertEquals(1_024L, metadata.contentLength());
    assertEquals("image/webp", metadata.contentType());

    when(s3Client.headObject(any(HeadObjectRequest.class))).thenThrow(
      (S3Exception) S3Exception.builder().statusCode(404).build()
    );
    assertThrows(
      BadRequestException.class,
      () -> storageService.headObject("tmp/missing")
    );

    when(s3Client.headObject(any(HeadObjectRequest.class))).thenThrow(
      (S3Exception) S3Exception.builder().statusCode(500).build()
    );
    assertThrows(
      StorageUnavailableException.class,
      () -> storageService.headObject("tmp/error")
    );
  }

  @Test
  void copyObjectPromotesWithReplacedMetadataAndTranslatesFailures() {
    when(s3ClientProvider.getIfAvailable()).thenReturn(s3Client);

    storageService.copyObject("tmp/id-1", "attachments/id-1", "image/webp");

    ArgumentCaptor<CopyObjectRequest> captor = ArgumentCaptor.forClass(
      CopyObjectRequest.class
    );
    verify(s3Client).copyObject(captor.capture());
    CopyObjectRequest request = captor.getValue();
    assertEquals("taskflow-attachments", request.sourceBucket());
    assertEquals("tmp/id-1", request.sourceKey());
    assertEquals("taskflow-attachments", request.destinationBucket());
    assertEquals("attachments/id-1", request.destinationKey());
    assertEquals(MetadataDirective.REPLACE, request.metadataDirective());
    assertEquals("image/webp", request.contentType());

    when(s3Client.copyObject(any(CopyObjectRequest.class))).thenThrow(
      SdkClientException.create("network timeout")
    );
    assertThrows(
      StorageUnavailableException.class,
      () ->
        storageService.copyObject("tmp/id-1", "attachments/id-1", "image/webp")
    );
  }

  @Test
  void deleteObjectAsyncIsBestEffortWhenConfiguredOrFailing() {
    when(s3ClientProvider.getIfAvailable()).thenReturn(null);
    assertDoesNotThrow(() -> storageService.deleteObjectAsync("tmp/id-1"));
    verifyNoInteractions(s3Client);

    when(s3ClientProvider.getIfAvailable()).thenReturn(s3Client);
    when(s3Client.deleteObject(any(DeleteObjectRequest.class))).thenThrow(
      SdkClientException.create("temporary error")
    );
    assertDoesNotThrow(() -> storageService.deleteObjectAsync("tmp/id-1"));
    verify(s3Client).deleteObject(any(DeleteObjectRequest.class));
  }

  @Test
  void presignedPutBindsContentTypeAndDeclaredLength() {
    try (
      S3Presigner configuredPresigner = S3Presigner.builder()
        .endpointOverride(URI.create("https://account.r2.cloudflarestorage.com"))
        .region(Region.of("auto"))
        .credentialsProvider(
          StaticCredentialsProvider.create(
            AwsBasicCredentials.create("test-access-key", "test-secret-key")
          )
        )
        .serviceConfiguration(
          S3Configuration.builder().pathStyleAccessEnabled(true).build()
        )
        .build()
    ) {
      PresignedPutObjectRequest signedRequest = configuredPresigner.presignPutObject(
        PutObjectPresignRequest.builder()
          .signatureDuration(AttachmentUploadPolicy.UPLOAD_INTENT_TTL)
          .putObjectRequest(
            PutObjectRequest.builder()
              .bucket("taskflow-attachments")
              .key("tmp/test-object")
              .contentType("image/webp")
              .contentLength(1_024L)
              .build()
          )
          .build()
      );

      assertTrue(signedRequest.signedHeaders().containsKey("content-type"));
      assertTrue(signedRequest.signedHeaders().containsKey("content-length"));
    }
  }
}
