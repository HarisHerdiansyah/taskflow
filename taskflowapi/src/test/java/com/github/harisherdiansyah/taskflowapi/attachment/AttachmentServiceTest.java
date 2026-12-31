package com.github.harisherdiansyah.taskflowapi.attachment;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.github.harisherdiansyah.taskflowapi.attachment.dto.CreateAttachmentUploadUrlRequest;
import com.github.harisherdiansyah.taskflowapi.attachment.dto.UploadUrlResponse;
import com.github.harisherdiansyah.taskflowapi.common.exception.BadRequestException;
import com.github.harisherdiansyah.taskflowapi.common.exception.ForbiddenException;
import com.github.harisherdiansyah.taskflowapi.common.exception.StorageUnavailableException;
import com.github.harisherdiansyah.taskflowapi.project.Project;
import com.github.harisherdiansyah.taskflowapi.project.ProjectMember;
import com.github.harisherdiansyah.taskflowapi.project.ProjectMemberRepository;
import com.github.harisherdiansyah.taskflowapi.project.ProjectRepository;
import com.github.harisherdiansyah.taskflowapi.project.ProjectRole;
import com.github.harisherdiansyah.taskflowapi.ticket.Ticket;
import com.github.harisherdiansyah.taskflowapi.ticket.TicketRepository;
import java.net.URI;
import java.net.URL;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.test.util.ReflectionTestUtils;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.PresignedPutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

@ExtendWith(MockitoExtension.class)
class AttachmentServiceTest {

  @Mock
  private ProjectRepository projectRepository;

  @Mock
  private ProjectMemberRepository projectMemberRepository;

  @Mock
  private TicketRepository ticketRepository;

  @Mock
  private StringRedisTemplate redisTemplate;

  @Mock
  private ValueOperations<String, String> valueOperations;

  @Mock
  private ObjectProvider<S3Presigner> presignerProvider;

  @Mock
  private S3Presigner presigner;

  @Mock
  private PresignedPutObjectRequest presignedRequest;

  private final ObjectMapper objectMapper = JsonMapper.builder().build();
  private AttachmentService service;

  @BeforeEach
  void setUp() {
    service = new AttachmentService(
      projectRepository,
      projectMemberRepository,
      ticketRepository,
      redisTemplate,
      presignerProvider,
      objectMapper
    );
    ReflectionTestUtils.setField(service, "bucket", "taskflow-attachments");
  }

  @Test
  void createUploadUrlPresignsPutAndStoresUploadIntent() throws Exception {
    UUID userId = UUID.randomUUID();
    UUID projectId = UUID.randomUUID();
    UUID ticketId = UUID.randomUUID();
    Project project = Project.builder()
      .id(projectId)
      .codePrefix("TF")
      .build();
    ProjectMember member = ProjectMember.builder()
      .project(project)
      .role(ProjectRole.member)
      .build();
    Ticket ticket = ticket(ticketId, project, true);

    when(projectRepository.findByCodePrefix("TF")).thenReturn(
      Optional.of(project)
    );
    when(
      projectMemberRepository.findByProjectIdAndUserId(projectId, userId)
    ).thenReturn(Optional.of(member));
    when(ticketRepository.findById(ticketId)).thenReturn(Optional.of(ticket));
    when(presignerProvider.getIfAvailable()).thenReturn(presigner);
    when(presigner.presignPutObject(any(PutObjectPresignRequest.class)))
      .thenReturn(presignedRequest);
    when(presignedRequest.url()).thenReturn(
      new URL("https://storage.example/upload")
    );
    when(redisTemplate.opsForValue()).thenReturn(valueOperations);

    UploadUrlResponse response = service.createUploadUrl(
      userId,
      uploadRequest(ticketId, AttachmentCategory.image, 1_024L)
    );

    assertEquals("https://storage.example/upload", response.uploadUrl());
    assertEquals("image/webp", response.requiredHeaders().get("Content-Type"));
    assertNotNull(response.expiresAt());

    ArgumentCaptor<PutObjectPresignRequest> presignCaptor = ArgumentCaptor.forClass(
      PutObjectPresignRequest.class
    );
    verify(presigner).presignPutObject(presignCaptor.capture());
    PutObjectRequest putObjectRequest = presignCaptor
      .getValue()
      .putObjectRequest();
    assertEquals("taskflow-attachments", putObjectRequest.bucket());
    assertEquals(response.objectKey(), putObjectRequest.key());
    assertEquals("image/webp", putObjectRequest.contentType());
    assertEquals(1_024L, putObjectRequest.contentLength());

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
    assertEquals(ticketId, intent.ticketId());
    assertEquals("TF", intent.codePrefix());
    assertEquals("screenshot", intent.title());
    assertEquals(1_024L, intent.sizeBytes());
  }

  @Test
  void createUploadUrlRejectsFilesAboveFiveMegabytes() {
    assertThrows(
      BadRequestException.class,
      () ->
        service.createUploadUrl(
          UUID.randomUUID(),
          uploadRequest(
            UUID.randomUUID(),
            AttachmentCategory.image,
            AttachmentUploadPolicy.MAX_UPLOAD_SIZE_BYTES + 1
          )
        )
    );

    verifyNoInteractions(
      projectRepository,
      projectMemberRepository,
      ticketRepository,
      redisTemplate,
      presignerProvider
    );
  }

  @Test
  void createUploadUrlRejectsUnsupportedScopeAndLinkCategory() {
    UUID ticketId = UUID.randomUUID();

    assertThrows(
      BadRequestException.class,
      () ->
        service.createUploadUrl(
          UUID.randomUUID(),
          new CreateAttachmentUploadUrlRequest(
            "TF",
            AttachmentScope.project,
            ticketId,
            AttachmentCategory.image,
            "screenshot",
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
          uploadRequest(ticketId, AttachmentCategory.link, 1_024L)
        )
    );

    verifyNoInteractions(
      projectRepository,
      projectMemberRepository,
      ticketRepository,
      redisTemplate,
      presignerProvider
    );
  }

  @Test
  void createUploadUrlRejectsHiddenTicketForRegularMember() {
    UUID userId = UUID.randomUUID();
    UUID projectId = UUID.randomUUID();
    UUID ticketId = UUID.randomUUID();
    Project project = Project.builder()
      .id(projectId)
      .codePrefix("TF")
      .build();
    ProjectMember member = ProjectMember.builder()
      .project(project)
      .role(ProjectRole.member)
      .build();

    when(projectRepository.findByCodePrefix("TF")).thenReturn(
      Optional.of(project)
    );
    when(
      projectMemberRepository.findByProjectIdAndUserId(projectId, userId)
    ).thenReturn(Optional.of(member));
    when(ticketRepository.findById(ticketId)).thenReturn(
      Optional.of(ticket(ticketId, project, false))
    );

    assertThrows(
      ForbiddenException.class,
      () ->
        service.createUploadUrl(
          userId,
          uploadRequest(ticketId, AttachmentCategory.image, 1_024L)
        )
    );

    verifyNoInteractions(redisTemplate, presignerProvider);
  }

  @Test
  void createUploadUrlReturnsUnavailableWhenStorageIsDisabled() {
    UUID userId = UUID.randomUUID();
    UUID projectId = UUID.randomUUID();
    UUID ticketId = UUID.randomUUID();
    Project project = Project.builder()
      .id(projectId)
      .codePrefix("TF")
      .build();
    ProjectMember member = ProjectMember.builder()
      .project(project)
      .role(ProjectRole.member)
      .build();

    when(projectRepository.findByCodePrefix("TF")).thenReturn(
      Optional.of(project)
    );
    when(
      projectMemberRepository.findByProjectIdAndUserId(projectId, userId)
    ).thenReturn(Optional.of(member));
    when(ticketRepository.findById(ticketId)).thenReturn(
      Optional.of(ticket(ticketId, project, true))
    );
    when(presignerProvider.getIfAvailable()).thenReturn(null);

    assertThrows(
      StorageUnavailableException.class,
      () ->
        service.createUploadUrl(
          userId,
          uploadRequest(ticketId, AttachmentCategory.image, 1_024L)
        )
    );

    verifyNoInteractions(redisTemplate);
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

  private CreateAttachmentUploadUrlRequest uploadRequest(
    UUID ticketId,
    AttachmentCategory category,
    long sizeBytes
  ) {
    return new CreateAttachmentUploadUrlRequest(
      "TF",
      AttachmentScope.ticket,
      ticketId,
      category,
      "screenshot",
      "image/webp",
      sizeBytes
    );
  }

  private Ticket ticket(UUID ticketId, Project project, boolean visible) {
    Ticket ticket = new Ticket();
    ticket.setId(ticketId);
    ticket.setProject(project);
    ticket.setVisibleToMember(visible);
    return ticket;
  }
}
