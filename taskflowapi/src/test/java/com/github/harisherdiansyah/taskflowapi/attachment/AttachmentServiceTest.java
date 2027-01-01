package com.github.harisherdiansyah.taskflowapi.attachment;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.github.harisherdiansyah.taskflowapi.attachment.dto.AttachmentResponse;
import com.github.harisherdiansyah.taskflowapi.attachment.dto.ConfirmAttachmentUploadRequest;
import com.github.harisherdiansyah.taskflowapi.attachment.dto.CreateAttachmentLinkRequest;
import com.github.harisherdiansyah.taskflowapi.attachment.dto.CreateAttachmentUploadUrlRequest;
import com.github.harisherdiansyah.taskflowapi.attachment.dto.UploadUrlResponse;
import com.github.harisherdiansyah.taskflowapi.common.exception.BadRequestException;
import com.github.harisherdiansyah.taskflowapi.common.exception.ForbiddenException;
import com.github.harisherdiansyah.taskflowapi.common.exception.StorageUnavailableException;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

@ExtendWith(MockitoExtension.class)
class AttachmentServiceTest {

  @Mock
  private AttachmentPersistenceService attachmentPersistenceService;

  @Mock
  private AttachmentStorageService attachmentStorageService;

  @Mock
  private StringRedisTemplate redisTemplate;

  @Mock
  private ValueOperations<String, String> valueOperations;

  private final ObjectMapper objectMapper = JsonMapper.builder().build();
  private AttachmentService service;

  @BeforeEach
  void setUp() {
    service = new AttachmentService(
      attachmentPersistenceService,
      attachmentStorageService,
      redisTemplate,
      objectMapper
    );
  }

  @Test
  void createUploadUrlForTicketPresignsAndStoresUploadIntent()
    throws Exception {
    UUID userId = UUID.randomUUID();
    UUID projectId = UUID.randomUUID();
    UUID ticketId = UUID.randomUUID();
    OffsetDateTime expiresAt = OffsetDateTime.now(ZoneOffset.UTC).plusMinutes(
      10
    );

    when(
      attachmentPersistenceService.authorizeTarget(
        "TF",
        AttachmentScope.ticket,
        null,
        ticketId,
        userId
      )
    ).thenReturn(
      new AttachmentPersistenceService.AuthorizedTarget(
        projectId,
        "TF",
        null,
        ticketId
      )
    );
    when(
      attachmentStorageService.generateUploadUrl(
        anyString(),
        eq("image/webp"),
        eq(1_024L)
      )
    ).thenReturn(
      new AttachmentStorageService.PresignedUpload(
        "https://storage.example/upload",
        expiresAt
      )
    );
    when(redisTemplate.opsForValue()).thenReturn(valueOperations);

    UploadUrlResponse response = service.createUploadUrl(
      userId,
      new CreateAttachmentUploadUrlRequest(
        "TF",
        AttachmentScope.ticket,
        null,
        ticketId,
        AttachmentCategory.image,
        "  screenshot  ",
        " IMAGE/WEBP ",
        1_024L
      )
    );

    assertEquals("https://storage.example/upload", response.uploadUrl());
    assertTrue(response.objectKey().startsWith("tmp/"));
    assertEquals(expiresAt, response.expiresAt());
    assertEquals("image/webp", response.requiredHeaders().get("Content-Type"));

    ArgumentCaptor<String> redisKeyCaptor = ArgumentCaptor.forClass(String.class);
    ArgumentCaptor<String> redisValueCaptor = ArgumentCaptor.forClass(
      String.class
    );
    verify(valueOperations).set(
      redisKeyCaptor.capture(),
      redisValueCaptor.capture(),
      eq(AttachmentUploadPolicy.UPLOAD_INTENT_TTL)
    );
    assertEquals(
      AttachmentUploadIntent.redisKey(response.objectKey()),
      redisKeyCaptor.getValue()
    );

    AttachmentUploadIntent intent = objectMapper.readValue(
      redisValueCaptor.getValue(),
      AttachmentUploadIntent.class
    );
    assertEquals(userId, intent.userId());
    assertEquals(projectId, intent.projectId());
    assertNull(intent.sprintId());
    assertEquals(ticketId, intent.ticketId());
    assertEquals(AttachmentScope.ticket, intent.attachmentScope());
    assertEquals(AttachmentCategory.image, intent.category());
    assertEquals("TF", intent.codePrefix());
    assertEquals("screenshot", intent.title());
    assertEquals("image/webp", intent.mimeType());
    assertEquals(1_024L, intent.sizeBytes());
  }

  @Test
  void createUploadUrlSupportsProjectAndSprintScopes() throws Exception {
    UUID userId = UUID.randomUUID();
    UUID projectId = UUID.randomUUID();
    UUID sprintId = UUID.randomUUID();
    OffsetDateTime expiresAt = OffsetDateTime.now(ZoneOffset.UTC).plusMinutes(
      10
    );

    when(
      attachmentPersistenceService.authorizeTarget(
        "TF",
        AttachmentScope.project,
        null,
        null,
        userId
      )
    ).thenReturn(
      new AttachmentPersistenceService.AuthorizedTarget(
        projectId,
        "TF",
        null,
        null
      )
    );
    when(
      attachmentPersistenceService.authorizeTarget(
        "TF",
        AttachmentScope.sprint,
        sprintId,
        null,
        userId
      )
    ).thenReturn(
      new AttachmentPersistenceService.AuthorizedTarget(
        projectId,
        "TF",
        sprintId,
        null
      )
    );
    when(
      attachmentStorageService.generateUploadUrl(
        anyString(),
        eq("application/pdf"),
        eq(4_096L)
      )
    ).thenReturn(
      new AttachmentStorageService.PresignedUpload(
        "https://storage.example/pdf",
        expiresAt
      )
    );
    when(redisTemplate.opsForValue()).thenReturn(valueOperations);

    UploadUrlResponse projectUpload = service.createUploadUrl(
      userId,
      new CreateAttachmentUploadUrlRequest(
        "TF",
        AttachmentScope.project,
        null,
        null,
        AttachmentCategory.document,
        "SRS v1",
        "application/pdf",
        4_096L
      )
    );
    UploadUrlResponse sprintUpload = service.createUploadUrl(
      userId,
      new CreateAttachmentUploadUrlRequest(
        "TF",
        AttachmentScope.sprint,
        sprintId,
        null,
        AttachmentCategory.document,
        "Kickoff Deck",
        "application/pdf",
        4_096L
      )
    );

    assertNotNull(projectUpload.objectKey());
    assertNotNull(sprintUpload.objectKey());

    ArgumentCaptor<String> valueCaptor = ArgumentCaptor.forClass(String.class);
    verify(valueOperations, times(2)).set(
      anyString(),
      valueCaptor.capture(),
      eq(AttachmentUploadPolicy.UPLOAD_INTENT_TTL)
    );
    AttachmentUploadIntent projectIntent = objectMapper.readValue(
      valueCaptor.getAllValues().get(0),
      AttachmentUploadIntent.class
    );
    AttachmentUploadIntent sprintIntent = objectMapper.readValue(
      valueCaptor.getAllValues().get(1),
      AttachmentUploadIntent.class
    );
    assertEquals(AttachmentScope.project, projectIntent.attachmentScope());
    assertNull(projectIntent.sprintId());
    assertNull(projectIntent.ticketId());
    assertEquals(AttachmentScope.sprint, sprintIntent.attachmentScope());
    assertEquals(sprintId, sprintIntent.sprintId());
    assertNull(sprintIntent.ticketId());
  }

  @Test
  void createUploadUrlRejectsPolicyViolationsBeforeTouchingDependencies() {
    UUID ticketId = UUID.randomUUID();

    assertThrows(
      BadRequestException.class,
      () ->
        service.createUploadUrl(
          UUID.randomUUID(),
          new CreateAttachmentUploadUrlRequest(
            "TF",
            AttachmentScope.ticket,
            null,
            ticketId,
            AttachmentCategory.image,
            "huge",
            "image/webp",
            AttachmentUploadPolicy.MAX_UPLOAD_SIZE_BYTES + 1
          )
        )
    );

    assertThrows(
      BadRequestException.class,
      () ->
        service.createUploadUrl(
          UUID.randomUUID(),
          new CreateAttachmentUploadUrlRequest(
            "TF",
            AttachmentScope.project,
            null,
            ticketId,
            AttachmentCategory.image,
            "wrong scope",
            "image/webp",
            1_024L
          )
        )
    );

    assertThrows(
      BadRequestException.class,
      () ->
        service.createUploadUrl(
          UUID.randomUUID(),
          new CreateAttachmentUploadUrlRequest(
            "TF",
            AttachmentScope.ticket,
            null,
            ticketId,
            AttachmentCategory.link,
            "link",
            "text/plain",
            1_024L
          )
        )
    );

    assertThrows(
      BadRequestException.class,
      () ->
        service.createUploadUrl(
          UUID.randomUUID(),
          new CreateAttachmentUploadUrlRequest(
            "TF",
            AttachmentScope.ticket,
            null,
            ticketId,
            AttachmentCategory.image,
            "vector",
            "image/svg+xml",
            1_024L
          )
        )
    );

    verifyNoInteractions(
      attachmentPersistenceService,
      attachmentStorageService,
      redisTemplate
    );
  }

  @Test
  void createUploadUrlDoesNotStoreIntentWhenStorageUnavailable() {
    UUID userId = UUID.randomUUID();
    UUID projectId = UUID.randomUUID();
    UUID ticketId = UUID.randomUUID();

    when(
      attachmentPersistenceService.authorizeTarget(
        "TF",
        AttachmentScope.ticket,
        null,
        ticketId,
        userId
      )
    ).thenReturn(
      new AttachmentPersistenceService.AuthorizedTarget(
        projectId,
        "TF",
        null,
        ticketId
      )
    );
    when(
      attachmentStorageService.generateUploadUrl(
        anyString(),
        eq("image/webp"),
        eq(1_024L)
      )
    ).thenThrow(new StorageUnavailableException("disabled"));

    assertThrows(
      StorageUnavailableException.class,
      () ->
        service.createUploadUrl(
          userId,
          new CreateAttachmentUploadUrlRequest(
            "TF",
            AttachmentScope.ticket,
            null,
            ticketId,
            AttachmentCategory.image,
            "screenshot",
            "image/webp",
            1_024L
          )
        )
    );

    verifyNoInteractions(redisTemplate);
  }

  @Test
  void confirmUploadVerifiesPromotesPersistsAndCleansUpAsync() throws Exception {
    UUID userId = UUID.randomUUID();
    UUID uploadId = UUID.randomUUID();
    String temporaryKey = "tmp/" + uploadId;
    String finalKey = "attachments/" + uploadId;
    AttachmentUploadIntent intent = sprintIntent(userId, 2_048L);
    AttachmentResponse saved = attachmentResponse(finalKey);

    prepareNewUpload(temporaryKey, finalKey, userId, intent);
    when(attachmentStorageService.headObject(temporaryKey)).thenReturn(
      new AttachmentStorageService.ObjectMetadata(2_048L, "application/pdf")
    );
    when(
      attachmentPersistenceService.createConfirmedAttachment(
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
    verify(attachmentPersistenceService).authorizeUploadIntent(userId, intent);
    verify(attachmentStorageService).copyObject(
      temporaryKey,
      finalKey,
      "application/pdf"
    );
    verify(redisTemplate).delete(AttachmentUploadIntent.redisKey(temporaryKey));
    verify(attachmentStorageService).deleteObjectAsync(temporaryKey);
  }

  @Test
  void confirmUploadRejectsInvalidKeyBeforeTouchingDependencies() {
    assertThrows(
      BadRequestException.class,
      () ->
        service.confirmUpload(
          UUID.randomUUID(),
          new ConfirmAttachmentUploadRequest("tmp/../../other")
        )
    );

    verifyNoInteractions(
      attachmentPersistenceService,
      attachmentStorageService,
      redisTemplate
    );
  }

  @Test
  void confirmUploadReturnsExistingAttachmentOnIdempotentRetry() {
    UUID userId = UUID.randomUUID();
    UUID uploadId = UUID.randomUUID();
    String temporaryKey = "tmp/" + uploadId;
    String finalKey = "attachments/" + uploadId;
    AttachmentResponse existing = attachmentResponse(finalKey);

    when(
      attachmentPersistenceService.findByObjectKeyForUser(finalKey, userId)
    ).thenReturn(Optional.of(existing));

    AttachmentConfirmationResult result = service.confirmUpload(
      userId,
      new ConfirmAttachmentUploadRequest(temporaryKey)
    );

    assertFalse(result.created());
    assertEquals(existing, result.attachment());
    verifyNoInteractions(attachmentStorageService, redisTemplate);
  }

  @Test
  void confirmUploadRejectsMissingIntentAndForeignOwner() throws Exception {
    UUID userId = UUID.randomUUID();
    UUID uploadId = UUID.randomUUID();
    String temporaryKey = "tmp/" + uploadId;
    String finalKey = "attachments/" + uploadId;

    when(
      attachmentPersistenceService.findByObjectKeyForUser(finalKey, userId)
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

    AttachmentUploadIntent otherUserIntent = sprintIntent(
      UUID.randomUUID(),
      2_048L
    );
    when(valueOperations.get(AttachmentUploadIntent.redisKey(temporaryKey)))
      .thenReturn(objectMapper.writeValueAsString(otherUserIntent));

    assertThrows(
      ForbiddenException.class,
      () ->
        service.confirmUpload(
          userId,
          new ConfirmAttachmentUploadRequest(temporaryKey)
        )
    );

    verifyNoInteractions(attachmentStorageService);
  }

  @Test
  void confirmUploadRejectsMismatchedSizeOrMimeAndPreservesIntent()
    throws Exception {
    UUID userId = UUID.randomUUID();
    UUID uploadId = UUID.randomUUID();
    String temporaryKey = "tmp/" + uploadId;
    String finalKey = "attachments/" + uploadId;
    AttachmentUploadIntent intent = sprintIntent(userId, 2_048L);

    prepareNewUpload(temporaryKey, finalKey, userId, intent);
    when(attachmentStorageService.headObject(temporaryKey)).thenReturn(
      new AttachmentStorageService.ObjectMetadata(4_096L, "application/pdf")
    );
    assertThrows(
      BadRequestException.class,
      () ->
        service.confirmUpload(
          userId,
          new ConfirmAttachmentUploadRequest(temporaryKey)
        )
    );

    when(attachmentStorageService.headObject(temporaryKey)).thenReturn(
      new AttachmentStorageService.ObjectMetadata(
        2_048L,
        "application/octet-stream"
      )
    );
    assertThrows(
      BadRequestException.class,
      () ->
        service.confirmUpload(
          userId,
          new ConfirmAttachmentUploadRequest(temporaryKey)
        )
    );

    verify(attachmentStorageService, never()).copyObject(
      anyString(),
      anyString(),
      anyString()
    );
    verify(attachmentPersistenceService, never()).createConfirmedAttachment(
      eq(userId),
      any(AttachmentUploadIntent.class),
      anyString()
    );
    verify(redisTemplate, never()).delete(anyString());
    verify(attachmentStorageService, never()).deleteObjectAsync(anyString());
  }

  @Test
  void confirmUploadPreservesIntentAndTmpWhenDbFails() throws Exception {
    UUID userId = UUID.randomUUID();
    UUID uploadId = UUID.randomUUID();
    String temporaryKey = "tmp/" + uploadId;
    String finalKey = "attachments/" + uploadId;
    AttachmentUploadIntent intent = sprintIntent(userId, 2_048L);

    prepareNewUpload(temporaryKey, finalKey, userId, intent);
    when(attachmentStorageService.headObject(temporaryKey)).thenReturn(
      new AttachmentStorageService.ObjectMetadata(2_048L, "application/pdf")
    );
    when(
      attachmentPersistenceService.createConfirmedAttachment(
        userId,
        intent,
        finalKey
      )
    ).thenThrow(new IllegalStateException("db down"));

    assertThrows(
      IllegalStateException.class,
      () ->
        service.confirmUpload(
          userId,
          new ConfirmAttachmentUploadRequest(temporaryKey)
        )
    );
    verify(redisTemplate, never()).delete(anyString());
    verify(attachmentStorageService, never()).deleteObjectAsync(anyString());
  }

  @Test
  void confirmUploadResolvesConcurrentRaceToExistingAttachment()
    throws Exception {
    UUID userId = UUID.randomUUID();
    UUID uploadId = UUID.randomUUID();
    String temporaryKey = "tmp/" + uploadId;
    String finalKey = "attachments/" + uploadId;
    AttachmentUploadIntent intent = sprintIntent(userId, 2_048L);
    AttachmentResponse existing = attachmentResponse(finalKey);

    when(
      attachmentPersistenceService.findByObjectKeyForUser(finalKey, userId)
    )
      .thenReturn(Optional.empty())
      .thenReturn(Optional.of(existing));
    when(redisTemplate.opsForValue()).thenReturn(valueOperations);
    when(valueOperations.get(AttachmentUploadIntent.redisKey(temporaryKey)))
      .thenReturn(objectMapper.writeValueAsString(intent));
    when(attachmentStorageService.headObject(temporaryKey)).thenReturn(
      new AttachmentStorageService.ObjectMetadata(2_048L, "application/pdf")
    );
    when(
      attachmentPersistenceService.createConfirmedAttachment(
        userId,
        intent,
        finalKey
      )
    ).thenThrow(new DataIntegrityViolationException("duplicate object_key"));

    AttachmentConfirmationResult raceResult = service.confirmUpload(
      userId,
      new ConfirmAttachmentUploadRequest(temporaryKey)
    );

    assertFalse(raceResult.created());
    assertEquals(existing, raceResult.attachment());
    verify(redisTemplate).delete(AttachmentUploadIntent.redisKey(temporaryKey));
    verify(attachmentStorageService).deleteObjectAsync(temporaryKey);
  }

  @Test
  void createLinkNormalizesUrlTrimsTitleAndPersistsWithoutRedisOrStorage() {
    UUID userId = UUID.randomUUID();
    UUID ticketId = UUID.randomUUID();
    AttachmentResponse expected = new AttachmentResponse(
      UUID.randomUUID(),
      UUID.randomUUID(),
      null,
      ticketId,
      AttachmentScope.ticket,
      AttachmentCategory.link,
      "Figma Spec",
      null,
      "https://Figma.com/file/abc",
      null,
      null,
      OffsetDateTime.now()
    );
    when(
      attachmentPersistenceService.createLinkAttachment(
        userId,
        "TF",
        AttachmentScope.ticket,
        null,
        ticketId,
        "Figma Spec",
        "https://Figma.com/file/abc"
      )
    ).thenReturn(expected);

    AttachmentResponse actual = service.createLink(
      userId,
      new CreateAttachmentLinkRequest(
        "TF",
        AttachmentScope.ticket,
        null,
        ticketId,
        "  Figma Spec  ",
        "  HTTPS://Figma.com/file/abc  "
      )
    );

    assertEquals(expected, actual);
    verifyNoInteractions(redisTemplate, attachmentStorageService);
  }

  @Test
  void createLinkRejectsInvalidScopeOrUrlWithoutPersisting() {
    UUID userId = UUID.randomUUID();

    assertThrows(
      BadRequestException.class,
      () ->
        service.createLink(
          userId,
          new CreateAttachmentLinkRequest(
            "TF",
            AttachmentScope.sprint,
            null,
            null,
            "Sprint Link",
            "https://example.com"
          )
        )
    );
    assertThrows(
      BadRequestException.class,
      () ->
        service.createLink(
          userId,
          new CreateAttachmentLinkRequest(
            "TF",
            AttachmentScope.project,
            null,
            null,
            "Bad Link",
            "javascript:alert(1)"
          )
        )
    );

    verifyNoInteractions(
      attachmentPersistenceService,
      redisTemplate,
      attachmentStorageService
    );
  }

  private void prepareNewUpload(
    String temporaryKey,
    String finalKey,
    UUID userId,
    AttachmentUploadIntent intent
  ) throws Exception {
    when(
      attachmentPersistenceService.findByObjectKeyForUser(finalKey, userId)
    ).thenReturn(Optional.empty());
    when(redisTemplate.opsForValue()).thenReturn(valueOperations);
    when(valueOperations.get(AttachmentUploadIntent.redisKey(temporaryKey)))
      .thenReturn(objectMapper.writeValueAsString(intent));
  }

  private AttachmentUploadIntent sprintIntent(UUID userId, long sizeBytes) {
    return new AttachmentUploadIntent(
      userId,
      UUID.randomUUID(),
      "TF",
      UUID.randomUUID(),
      null,
      AttachmentScope.sprint,
      AttachmentCategory.document,
      "Kickoff Deck",
      "application/pdf",
      sizeBytes
    );
  }

  private AttachmentResponse attachmentResponse(String objectKey) {
    return new AttachmentResponse(
      UUID.randomUUID(),
      UUID.randomUUID(),
      UUID.randomUUID(),
      null,
      AttachmentScope.sprint,
      AttachmentCategory.document,
      "Kickoff Deck",
      objectKey,
      null,
      "application/pdf",
      2_048L,
      OffsetDateTime.now()
    );
  }
}
