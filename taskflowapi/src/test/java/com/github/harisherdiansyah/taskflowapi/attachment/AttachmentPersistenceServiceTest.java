package com.github.harisherdiansyah.taskflowapi.attachment;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.github.harisherdiansyah.taskflowapi.attachment.dto.AttachmentResponse;
import com.github.harisherdiansyah.taskflowapi.attachment.dto.CreateAttachmentLinkRequest;
import com.github.harisherdiansyah.taskflowapi.common.exception.ForbiddenException;
import com.github.harisherdiansyah.taskflowapi.project.Project;
import com.github.harisherdiansyah.taskflowapi.project.ProjectMember;
import com.github.harisherdiansyah.taskflowapi.project.ProjectMemberRepository;
import com.github.harisherdiansyah.taskflowapi.project.ProjectRepository;
import com.github.harisherdiansyah.taskflowapi.project.ProjectRole;
import com.github.harisherdiansyah.taskflowapi.project.ProjectStatus;
import com.github.harisherdiansyah.taskflowapi.ticket.Ticket;
import com.github.harisherdiansyah.taskflowapi.ticket.TicketRepository;
import com.github.harisherdiansyah.taskflowapi.user.User;
import com.github.harisherdiansyah.taskflowapi.user.UserRepository;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AttachmentPersistenceServiceTest {

  @Mock
  private AttachmentRepository attachmentRepository;

  @Mock
  private ProjectRepository projectRepository;

  @Mock
  private ProjectMemberRepository projectMemberRepository;

  @Mock
  private TicketRepository ticketRepository;

  @Mock
  private UserRepository userRepository;

  private AttachmentPersistenceService service;

  @BeforeEach
  void setUp() {
    service = new AttachmentPersistenceService(
      attachmentRepository,
      projectRepository,
      projectMemberRepository,
      ticketRepository,
      userRepository
    );
  }

  @Test
  void createsAttachmentUsingAuthorizedIntentMetadata() {
    UUID userId = UUID.randomUUID();
    UUID projectId = UUID.randomUUID();
    UUID ticketId = UUID.randomUUID();
    UUID attachmentId = UUID.randomUUID();
    OffsetDateTime createdAt = OffsetDateTime.now();
    Project project = project(projectId, ProjectStatus.on_going);
    Ticket ticket = ticket(ticketId, project, true);
    User user = User.builder().id(userId).build();

    stubAuthorizedTicket(userId, project, ticket);
    when(userRepository.findById(userId)).thenReturn(Optional.of(user));
    when(attachmentRepository.saveAndFlush(any(Attachment.class))).thenAnswer(
      invocation -> {
        Attachment attachment = invocation.getArgument(0);
        attachment.setId(attachmentId);
        attachment.setCreatedAt(createdAt);
        return attachment;
      }
    );

    AttachmentUploadIntent intent = new AttachmentUploadIntent(
      userId,
      projectId,
      "TF",
      ticketId,
      AttachmentScope.ticket,
      AttachmentCategory.image,
      "Screenshot",
      "image/webp",
      1_024L
    );
    String finalObjectKey = "attachments/" + UUID.randomUUID();
    AttachmentResponse saved = service.createConfirmedAttachment(
      userId,
      intent,
      finalObjectKey
    );

    assertEquals(attachmentId, saved.id());
    assertEquals(projectId, saved.projectId());
    assertEquals(ticketId, saved.ticketId());
    assertEquals(AttachmentScope.ticket, saved.attachmentScope());
    assertEquals(AttachmentCategory.image, saved.category());
    assertEquals("Screenshot", saved.title());
    assertEquals("image/webp", saved.mimeType());
    assertEquals(1_024L, saved.sizeBytes());
    assertEquals(createdAt, saved.createdAt());

    ArgumentCaptor<Attachment> attachmentCaptor = ArgumentCaptor.forClass(
      Attachment.class
    );
    verify(attachmentRepository).saveAndFlush(attachmentCaptor.capture());
    Attachment persisted = attachmentCaptor.getValue();
    assertEquals(project, persisted.getProject());
    assertEquals(ticket, persisted.getTicket());
    assertEquals(user, persisted.getUploadedBy());
    assertEquals(finalObjectKey, persisted.getObjectKey());
  }

  @Test
  void authorizesTicketTargetByProjectCodePrefix() {
    UUID userId = UUID.randomUUID();
    UUID projectId = UUID.randomUUID();
    UUID ticketId = UUID.randomUUID();
    Project project = project(projectId, ProjectStatus.on_going);
    Ticket ticket = ticket(ticketId, project, true);
    when(projectRepository.findByCodePrefix("TF")).thenReturn(
      Optional.of(project)
    );
    when(
      projectMemberRepository.findByProjectIdAndUserId(projectId, userId)
    ).thenReturn(
      Optional.of(
        ProjectMember.builder()
          .project(project)
          .role(ProjectRole.member)
          .build()
      )
    );
    when(ticketRepository.findById(ticketId)).thenReturn(Optional.of(ticket));

    AttachmentPersistenceService.AuthorizedTarget target =
      service.authorizeTicketTarget("TF", ticketId, userId);

    assertEquals(
      new AttachmentPersistenceService.AuthorizedTarget(
        projectId,
        "TF",
        ticketId
      ),
      target
    );
  }

  @Test
  void createsLinkAttachmentForAuthorizedTicket() {
    UUID userId = UUID.randomUUID();
    UUID projectId = UUID.randomUUID();
    UUID ticketId = UUID.randomUUID();
    Project project = project(projectId, ProjectStatus.on_going);
    Ticket ticket = ticket(ticketId, project, true);
    User user = User.builder().id(userId).build();
    when(projectRepository.findByCodePrefix("TF")).thenReturn(
      Optional.of(project)
    );
    when(
      projectMemberRepository.findByProjectIdAndUserId(projectId, userId)
    ).thenReturn(
      Optional.of(
        ProjectMember.builder()
          .project(project)
          .role(ProjectRole.member)
          .build()
      )
    );
    when(ticketRepository.findById(ticketId)).thenReturn(Optional.of(ticket));
    when(userRepository.findById(userId)).thenReturn(Optional.of(user));
    when(attachmentRepository.saveAndFlush(any(Attachment.class))).thenAnswer(
      invocation -> {
        Attachment attachment = invocation.getArgument(0);
        attachment.setId(UUID.randomUUID());
        attachment.setCreatedAt(OffsetDateTime.now());
        return attachment;
      }
    );

    AttachmentResponse response = service.createLinkAttachment(
      userId,
      new CreateAttachmentLinkRequest(
        "TF",
        AttachmentScope.ticket,
        ticketId,
        "  Design document  ",
        " https://example.com/spec "
      )
    );

    assertEquals(AttachmentScope.ticket, response.attachmentScope());
    assertEquals(AttachmentCategory.link, response.category());
    assertEquals("Design document", response.title());
    assertEquals("https://example.com/spec", response.externalUrl());
    assertNull(response.objectKey());
    assertNull(response.mimeType());
    assertNull(response.sizeBytes());
  }

  @Test
  void rejectsHiddenTicketForRegularProjectMember() {
    UUID userId = UUID.randomUUID();
    UUID projectId = UUID.randomUUID();
    UUID ticketId = UUID.randomUUID();
    Project project = project(projectId, ProjectStatus.on_going);
    Ticket ticket = ticket(ticketId, project, false);
    stubAuthorizedTicket(userId, project, ticket);

    assertThrows(
      ForbiddenException.class,
      () ->
        service.authorizeUploadIntent(
          userId,
          intent(userId, projectId, ticketId)
        )
    );

    verify(userRepository, never()).findById(any(UUID.class));
    verify(attachmentRepository, never()).saveAndFlush(any(Attachment.class));
  }

  @Test
  void rejectsArchivedProjectBeforeSavingAttachment() {
    UUID userId = UUID.randomUUID();
    UUID projectId = UUID.randomUUID();
    UUID ticketId = UUID.randomUUID();
    Project project = project(projectId, ProjectStatus.archived);
    when(projectRepository.findById(projectId)).thenReturn(Optional.of(project));

    assertThrows(
      ForbiddenException.class,
      () ->
        service.authorizeUploadIntent(
          userId,
          intent(userId, projectId, ticketId)
        )
    );

    verify(projectMemberRepository, never()).findByProjectIdAndUserId(
      projectId,
      userId
    );
    verify(attachmentRepository, never()).saveAndFlush(any(Attachment.class));
  }

  private void stubAuthorizedTicket(
    UUID userId,
    Project project,
    Ticket ticket
  ) {
    when(projectRepository.findById(project.getId())).thenReturn(
      Optional.of(project)
    );
    when(
      projectMemberRepository.findByProjectIdAndUserId(
        project.getId(),
        userId
      )
    ).thenReturn(
      Optional.of(
        ProjectMember.builder()
          .project(project)
          .role(ProjectRole.member)
          .build()
      )
    );
    when(ticketRepository.findById(ticket.getId())).thenReturn(
      Optional.of(ticket)
    );
  }

  private Project project(UUID id, ProjectStatus status) {
    return Project.builder()
      .id(id)
      .codePrefix("TF")
      .status(status)
      .build();
  }

  private Ticket ticket(UUID id, Project project, boolean visible) {
    Ticket ticket = new Ticket();
    ticket.setId(id);
    ticket.setProject(project);
    ticket.setVisibleToMember(visible);
    return ticket;
  }

  private AttachmentUploadIntent intent(
    UUID userId,
    UUID projectId,
    UUID ticketId
  ) {
    return new AttachmentUploadIntent(
      userId,
      projectId,
      "TF",
      ticketId,
      AttachmentScope.ticket,
      AttachmentCategory.image,
      "Screenshot",
      "image/webp",
      1_024L
    );
  }
}
