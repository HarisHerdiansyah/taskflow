package com.github.harisherdiansyah.taskflowapi.attachment;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.github.harisherdiansyah.taskflowapi.attachment.dto.AttachmentResponse;
import com.github.harisherdiansyah.taskflowapi.attachment.dto.ConfirmAttachmentUploadRequest;
import com.github.harisherdiansyah.taskflowapi.common.exception.BadRequestException;
import com.github.harisherdiansyah.taskflowapi.common.exception.ForbiddenException;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.test.util.ReflectionTestUtils;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.CopyObjectRequest;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectResponse;
import software.amazon.awssdk.services.s3.model.MetadataDirective;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

@ExtendWith(MockitoExtension.class)
class AttachmentConfirmationServiceTest {

  @Mock
  private AttachmentPersistenceService persistenceService;

  @Mock
  private StringRedisTemplate redisTemplate;

  @Mock
  private ValueOperations<String, String> valueOperations;

  @Mock
  private ObjectProvider<S3Client> s3ClientProvider;

  @Mock
  private S3Client s3Client;

  private final ObjectMapper objectMapper = JsonMapper.builder().build();
  private AttachmentConfirmationService service;

  @BeforeEach
  void setUp() {
    service = new AttachmentConfirmationService(
      persistenceService,
      redisTemplate,
      s3ClientProvider,
      objectMapper
    );
    ReflectionTestUtils.setField(service, "bucket", "taskflow-attachments");
  }

  @Test
  void confirmUploadVerifiesCopiesPersistsAndCleansUp() throws Exception {
    UUID userId = UUID.randomUUID();
    UUID uploadId = UUID.randomUUID();
    String temporaryKey = "tmp/" + uploadId;
    String finalKey = "attachments/" + uploadId;
    AttachmentUploadIntent intent = intent(userId, 1_024L);
    AttachmentResponse saved = attachmentResponse(finalKey);
    prepareNewUpload(temporaryKey, userId, intent);
    when(s3Client.headObject(any(HeadObjectRequest.class))).thenReturn(
      HeadObjectResponse.builder()
        .contentLength(1_024L)
        .contentType("image/webp")
        .eTag("upload-etag")
        .build()
    );
    when(
      persistenceService.createConfirmedAttachment(
        userId,
        intent,
        finalKey
      )
    ).thenReturn(saved);

    AttachmentConfirmationResult result = service.confirmUpload(
      userId,
      new ConfirmAttachmentUploadRequest(temporaryKey)
    );

    assertTrue(result.created());
    assertEquals(saved, result.attachment());
    ArgumentCaptor<CopyObjectRequest> copyCaptor = ArgumentCaptor.forClass(
      CopyObjectRequest.class
    );
    verify(s3Client).copyObject(copyCaptor.capture());
    CopyObjectRequest copyRequest = copyCaptor.getValue();
    assertEquals("taskflow-attachments", copyRequest.destinationBucket());
    assertEquals(finalKey, copyRequest.destinationKey());
    assertEquals("taskflow-attachments", copyRequest.sourceBucket());
    assertEquals(
      temporaryKey,
      copyRequest.sourceKey()
    );
    assertEquals(MetadataDirective.REPLACE, copyRequest.metadataDirective());
    assertEquals("image/webp", copyRequest.contentType());
    verify(s3Client, times(2)).headObject(any(HeadObjectRequest.class));
    verify(redisTemplate).delete(
      AttachmentUploadIntent.redisKey(temporaryKey)
    );
    verify(s3Client).deleteObject(any(DeleteObjectRequest.class));
  }

  @Test
  void confirmUploadRejectsInvalidKeyBeforeLookingUpState() {
    assertThrows(
      BadRequestException.class,
      () ->
        service.confirmUpload(
          UUID.randomUUID(),
          new ConfirmAttachmentUploadRequest("tmp/../../other")
        )
    );

    verifyNoInteractions(
      persistenceService,
      redisTemplate,
      s3ClientProvider,
      s3Client
    );
  }

  @Test
  void confirmUploadRejectsMissingIntent() {
    UUID userId = UUID.randomUUID();
    String temporaryKey = "tmp/" + UUID.randomUUID();
    when(
      persistenceService.findByObjectKeyForUser(
        "attachments/" + temporaryKey.substring("tmp/".length()),
        userId
      )
    ).thenReturn(Optional.empty());
    when(redisTemplate.opsForValue()).thenReturn(valueOperations);
    when(valueOperations.get(AttachmentUploadIntent.redisKey(temporaryKey)))
      .thenReturn(null);

    assertThrows(
      BadRequestException.class,
      () ->
        service.confirmUpload(
          userId,
          new ConfirmAttachmentUploadRequest(temporaryKey)
        )
    );

    verifyNoInteractions(s3ClientProvider, s3Client);
  }

  @Test
  void confirmUploadRejectsIntentOwnedByAnotherUser() throws Exception {
    UUID userId = UUID.randomUUID();
    String temporaryKey = "tmp/" + UUID.randomUUID();
    AttachmentUploadIntent intent = intent(UUID.randomUUID(), 1_024L);
    when(
      persistenceService.findByObjectKeyForUser(
        "attachments/" + temporaryKey.substring("tmp/".length()),
        userId
      )
    ).thenReturn(Optional.empty());
    when(redisTemplate.opsForValue()).thenReturn(valueOperations);
    when(valueOperations.get(AttachmentUploadIntent.redisKey(temporaryKey)))
      .thenReturn(objectMapper.writeValueAsString(intent));

    assertThrows(
      ForbiddenException.class,
      () ->
        service.confirmUpload(
          userId,
          new ConfirmAttachmentUploadRequest(temporaryKey)
        )
    );

    verifyNoInteractions(s3ClientProvider, s3Client);
  }

  @Test
  void confirmUploadRejectsObjectWithUnexpectedSizeAndKeepsIntent() throws Exception {
    UUID userId = UUID.randomUUID();
    String temporaryKey = "tmp/" + UUID.randomUUID();
    AttachmentUploadIntent intent = intent(userId, 1_024L);
    prepareNewUpload(temporaryKey, userId, intent);
    when(s3Client.headObject(any(HeadObjectRequest.class))).thenReturn(
      HeadObjectResponse.builder()
        .contentLength(2_048L)
        .contentType("image/webp")
        .eTag("upload-etag")
        .build()
    );

    assertThrows(
      BadRequestException.class,
      () ->
        service.confirmUpload(
          userId,
          new ConfirmAttachmentUploadRequest(temporaryKey)
        )
    );

    verify(s3Client, never()).copyObject(any(CopyObjectRequest.class));
    verify(persistenceService, never()).createConfirmedAttachment(
      eq(userId),
      any(AttachmentUploadIntent.class),
      any(String.class)
    );
    verify(redisTemplate, never()).delete(any(String.class));
    verify(s3Client, never()).deleteObject(any(DeleteObjectRequest.class));
  }

  @Test
  void confirmUploadRejectsObjectWithUnexpectedMimeType() throws Exception {
    UUID userId = UUID.randomUUID();
    String temporaryKey = "tmp/" + UUID.randomUUID();
    AttachmentUploadIntent intent = intent(userId, 1_024L);
    prepareNewUpload(temporaryKey, userId, intent);
    when(s3Client.headObject(any(HeadObjectRequest.class))).thenReturn(
      HeadObjectResponse.builder()
        .contentLength(1_024L)
        .contentType("application/octet-stream")
        .eTag("upload-etag")
        .build()
    );

    assertThrows(
      BadRequestException.class,
      () ->
        service.confirmUpload(
          userId,
          new ConfirmAttachmentUploadRequest(temporaryKey)
        )
    );

    verify(s3Client, never()).copyObject(any(CopyObjectRequest.class));
    verify(redisTemplate, never()).delete(any(String.class));
  }

  @Test
  void confirmUploadKeepsIntentAndTemporaryObjectWhenDatabaseSaveFails()
    throws Exception {
    UUID userId = UUID.randomUUID();
    String temporaryKey = "tmp/" + UUID.randomUUID();
    String finalKey =
      "attachments/" + temporaryKey.substring("tmp/".length());
    AttachmentUploadIntent intent = intent(userId, 1_024L);
    prepareNewUpload(temporaryKey, userId, intent);
    when(s3Client.headObject(any(HeadObjectRequest.class))).thenReturn(
      HeadObjectResponse.builder()
        .contentLength(1_024L)
        .contentType("image/webp")
        .eTag("upload-etag")
        .build()
    );
    when(
      persistenceService.createConfirmedAttachment(
        userId,
        intent,
        finalKey
      )
    ).thenThrow(new IllegalStateException("database unavailable"));

    assertThrows(
      IllegalStateException.class,
      () ->
        service.confirmUpload(
          userId,
          new ConfirmAttachmentUploadRequest(temporaryKey)
        )
    );

    verify(redisTemplate, never()).delete(any(String.class));
    verify(s3Client, never()).deleteObject(any(DeleteObjectRequest.class));
  }

  @Test
  void confirmUploadReturnsExistingAttachmentForIdempotentRetry() {
    UUID userId = UUID.randomUUID();
    String temporaryKey = "tmp/" + UUID.randomUUID();
    String finalKey =
      "attachments/" + temporaryKey.substring("tmp/".length());
    AttachmentResponse existing = attachmentResponse(finalKey);
    when(
      persistenceService.findByObjectKeyForUser(finalKey, userId)
    ).thenReturn(Optional.of(existing));

    AttachmentConfirmationResult result = service.confirmUpload(
      userId,
      new ConfirmAttachmentUploadRequest(temporaryKey)
    );

    assertFalse(result.created());
    assertEquals(existing, result.attachment());
    verify(s3ClientProvider, never()).getIfAvailable();
    verify(s3Client, never()).deleteObject(any(DeleteObjectRequest.class));
    verify(valueOperations, never()).get(any(String.class));
  }

  @Test
  void confirmUploadReturnsExistingRowWhenConcurrentInsertWins()
    throws Exception {
    UUID userId = UUID.randomUUID();
    String temporaryKey = "tmp/" + UUID.randomUUID();
    String finalKey =
      "attachments/" + temporaryKey.substring("tmp/".length());
    AttachmentUploadIntent intent = intent(userId, 1_024L);
    AttachmentResponse existing = attachmentResponse(finalKey);
    prepareNewUpload(temporaryKey, userId, intent);
    when(s3Client.headObject(any(HeadObjectRequest.class))).thenReturn(
      HeadObjectResponse.builder()
        .contentLength(1_024L)
        .contentType("image/webp")
        .eTag("upload-etag")
        .build()
    );
    when(
      persistenceService.createConfirmedAttachment(
        userId,
        intent,
        finalKey
      )
    ).thenThrow(new DataIntegrityViolationException("duplicate key"));
    when(
      persistenceService.findByObjectKeyForUser(finalKey, userId)
    ).thenReturn(Optional.empty(), Optional.of(existing));

    AttachmentConfirmationResult result = service.confirmUpload(
      userId,
      new ConfirmAttachmentUploadRequest(temporaryKey)
    );

    assertFalse(result.created());
    assertEquals(existing, result.attachment());
    verify(s3Client).copyObject(any(CopyObjectRequest.class));
    verify(redisTemplate).delete(
      AttachmentUploadIntent.redisKey(temporaryKey)
    );
  }

  private void prepareNewUpload(
    String temporaryKey,
    UUID userId,
    AttachmentUploadIntent intent
  ) throws Exception {
    String finalKey =
      "attachments/" + temporaryKey.substring("tmp/".length());
    when(
      persistenceService.findByObjectKeyForUser(finalKey, userId)
    ).thenReturn(Optional.empty());
    when(redisTemplate.opsForValue()).thenReturn(valueOperations);
    when(valueOperations.get(AttachmentUploadIntent.redisKey(temporaryKey)))
      .thenReturn(objectMapper.writeValueAsString(intent));
    when(s3ClientProvider.getIfAvailable()).thenReturn(s3Client);
  }

  private AttachmentUploadIntent intent(UUID userId, long sizeBytes) {
    return new AttachmentUploadIntent(
      userId,
      UUID.randomUUID(),
      "TF",
      UUID.randomUUID(),
      AttachmentScope.ticket,
      AttachmentCategory.image,
      "Screenshot",
      "image/webp",
      sizeBytes
    );
  }

  private AttachmentResponse attachmentResponse(String objectKey) {
    return new AttachmentResponse(
      UUID.randomUUID(),
      UUID.randomUUID(),
      UUID.randomUUID(),
      AttachmentScope.ticket,
      AttachmentCategory.image,
      "Screenshot",
      objectKey,
      null,
      "image/webp",
      1_024L,
      OffsetDateTime.now()
    );
  }
}
