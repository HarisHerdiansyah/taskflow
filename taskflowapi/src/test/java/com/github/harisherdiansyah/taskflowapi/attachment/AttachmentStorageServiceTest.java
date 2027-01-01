package com.github.harisherdiansyah.taskflowapi.attachment;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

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
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.PresignedPutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest;

@ExtendWith(MockitoExtension.class)
class AttachmentStorageServiceTest {

  @Mock
  private ObjectProvider<S3Presigner> presignerProvider;

  @Mock
  private S3Presigner presigner;

  @Mock
  private PresignedPutObjectRequest presignedRequest;

  private AttachmentStorageService storageService;

  @BeforeEach
  void setUp() {
    storageService = new AttachmentStorageService(presignerProvider);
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
