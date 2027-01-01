package com.github.harisherdiansyah.taskflowapi.attachment;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.github.harisherdiansyah.taskflowapi.attachment.dto.CreateAttachmentUploadUrlRequest;
import com.github.harisherdiansyah.taskflowapi.attachment.dto.UploadUrlResponse;
import com.github.harisherdiansyah.taskflowapi.common.exception.BadRequestException;
import com.github.harisherdiansyah.taskflowapi.common.exception.StorageUnavailableException;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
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
    verify(valueOperations, org.mockito.Mockito.times(2)).set(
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

    // Size > 5 MB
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

    // Mismatched scope and target ID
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

    // Link category rejected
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

    // Disallowed MIME type (SVG XSS vector)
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
}
