package com.github.harisherdiansyah.taskflowapi.attachment;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.github.harisherdiansyah.taskflowapi.attachment.dto.AttachmentResponse;
import com.github.harisherdiansyah.taskflowapi.common.exception.DataNotFoundException;
import com.github.harisherdiansyah.taskflowapi.common.exception.ForbiddenException;
import com.github.harisherdiansyah.taskflowapi.project.Project;
import com.github.harisherdiansyah.taskflowapi.project.ProjectMember;
import com.github.harisherdiansyah.taskflowapi.project.ProjectMemberRepository;
import com.github.harisherdiansyah.taskflowapi.project.ProjectRepository;
import com.github.harisherdiansyah.taskflowapi.project.ProjectRole;
import com.github.harisherdiansyah.taskflowapi.project.ProjectStatus;
import com.github.harisherdiansyah.taskflowapi.project.Sprint;
import com.github.harisherdiansyah.taskflowapi.project.SprintRepository;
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
  private SprintRepository sprintRepository;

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
      sprintRepository,
      ticketRepository,
      userRepository
    );
  }

  @Test
  void authorizesProjectSprintAndVisibleTicketForRegularMember() {
    UUID userId = UUID.randomUUID();
    UUID projectId = UUID.randomUUID();
    UUID sprintId = UUID.randomUUID();
    UUID ticketId = UUID.randomUUID();
    Project project = project(projectId, ProjectStatus.on_going);
    Sprint sprint = Sprint.builder().id(sprintId).project(project).build();
    Ticket ticket = ticket(ticketId, project, true);

    when(projectRepository.findByCodePrefix("TF")).thenReturn(
      Optional.of(project)
    );
    when(
      projectMemberRepository.findByProjectIdAndUserId(projectId, userId)
    ).thenReturn(Optional.of(member(project, ProjectRole.member)));
    when(sprintRepository.findByIdAndProjectId(sprintId, projectId)).thenReturn(
      Optional.of(sprint)
    );
    when(ticketRepository.findById(ticketId)).thenReturn(Optional.of(ticket));

    assertEquals(
      new AttachmentPersistenceService.AuthorizedTarget(
        projectId,
        "TF",
        null,
        null
      ),
      service.authorizeTarget("TF", AttachmentScope.project, null, null, userId)
    );
    assertEquals(
      new AttachmentPersistenceService.AuthorizedTarget(
        projectId,
        "TF",
        sprintId,
        null
      ),
      service.authorizeTarget(
        "TF",
        AttachmentScope.sprint,
        sprintId,
        null,
        userId
      )
    );
    assertEquals(
      new AttachmentPersistenceService.AuthorizedTarget(
        projectId,
        "TF",
        null,
        ticketId
      ),
      service.authorizeTarget(
        "TF",
        AttachmentScope.ticket,
        null,
        ticketId,
        userId
      )
    );
  }

  @Test
  void createsConfirmedAttachmentForProjectSprintAndTicketScopes() {
    UUID userId = UUID.randomUUID();
    UUID projectId = UUID.randomUUID();
    UUID sprintId = UUID.randomUUID();
    UUID ticketId = UUID.randomUUID();
    Project project = project(projectId, ProjectStatus.on_going);
    Sprint sprint = Sprint.builder().id(sprintId).project(project).build();
    Ticket ticket = ticket(ticketId, project, true);
    User user = User.builder().id(userId).build();

    when(projectRepository.findById(projectId)).thenReturn(
      Optional.of(project)
    );
    when(
      projectMemberRepository.findByProjectIdAndUserId(projectId, userId)
    ).thenReturn(Optional.of(member(project, ProjectRole.member)));
    when(sprintRepository.findByIdAndProjectId(sprintId, projectId)).thenReturn(
      Optional.of(sprint)
    );
    when(ticketRepository.findById(ticketId)).thenReturn(Optional.of(ticket));
    when(userRepository.findById(userId)).thenReturn(Optional.of(user));
    when(attachmentRepository.saveAndFlush(any(Attachment.class))).thenAnswer(
      inv -> {
        Attachment saved = inv.getArgument(0);
        saved.setId(UUID.randomUUID());
        saved.setCreatedAt(OffsetDateTime.now());
        return saved;
      }
    );

    AttachmentResponse projectSaved = service.createConfirmedAttachment(
      userId,
      new AttachmentUploadIntent(
        userId,
        projectId,
        "TF",
        null,
        null,
        AttachmentScope.project,
        AttachmentCategory.document,
        "SRS v1",
        "application/pdf",
        4_096L
      ),
      "attachments/" + UUID.randomUUID()
    );
    assertEquals(AttachmentScope.project, projectSaved.attachmentScope());
    assertNull(projectSaved.sprintId());
    assertNull(projectSaved.ticketId());

    AttachmentResponse sprintSaved = service.createConfirmedAttachment(
      userId,
      new AttachmentUploadIntent(
        userId,
        projectId,
        "TF",
        sprintId,
        null,
        AttachmentScope.sprint,
        AttachmentCategory.document,
        "Kickoff",
        "application/pdf",
        2_048L
      ),
      "attachments/" + UUID.randomUUID()
    );
    assertEquals(AttachmentScope.sprint, sprintSaved.attachmentScope());
    assertEquals(sprintId, sprintSaved.sprintId());
    assertNull(sprintSaved.ticketId());

    String ticketKey = "attachments/" + UUID.randomUUID();
    AttachmentResponse ticketSaved = service.createConfirmedAttachment(
      userId,
      new AttachmentUploadIntent(
        userId,
        projectId,
        "TF",
        null,
        ticketId,
        AttachmentScope.ticket,
        AttachmentCategory.image,
        "Screenshot",
        "image/webp",
        1_024L
      ),
      ticketKey
    );
    assertEquals(AttachmentScope.ticket, ticketSaved.attachmentScope());
    assertNull(ticketSaved.sprintId());
    assertEquals(ticketId, ticketSaved.ticketId());
    assertEquals(ticketKey, ticketSaved.objectKey());

    ArgumentCaptor<Attachment> captor = ArgumentCaptor.forClass(
      Attachment.class
    );
    verify(attachmentRepository, org.mockito.Mockito.times(3)).saveAndFlush(
      captor.capture()
    );
    assertEquals(user, captor.getAllValues().get(2).getUploadedBy());
  }

  @Test
  void createsLinkAttachmentForProjectSprintAndTicketScopes() {
    UUID userId = UUID.randomUUID();
    UUID projectId = UUID.randomUUID();
    UUID sprintId = UUID.randomUUID();
    UUID ticketId = UUID.randomUUID();
    Project project = project(projectId, ProjectStatus.on_going);
    Sprint sprint = Sprint.builder().id(sprintId).project(project).build();
    Ticket ticket = ticket(ticketId, project, true);
    User user = User.builder().id(userId).build();

    when(projectRepository.findByCodePrefix("TF")).thenReturn(
      Optional.of(project)
    );
    when(
      projectMemberRepository.findByProjectIdAndUserId(projectId, userId)
    ).thenReturn(Optional.of(member(project, ProjectRole.member)));
    when(sprintRepository.findByIdAndProjectId(sprintId, projectId)).thenReturn(
      Optional.of(sprint)
    );
    when(ticketRepository.findById(ticketId)).thenReturn(Optional.of(ticket));
    when(userRepository.findById(userId)).thenReturn(Optional.of(user));
    when(attachmentRepository.saveAndFlush(any(Attachment.class))).thenAnswer(
      inv -> {
        Attachment saved = inv.getArgument(0);
        saved.setId(UUID.randomUUID());
        saved.setCreatedAt(OffsetDateTime.now());
        return saved;
      }
    );

    AttachmentResponse projectLink = service.createLinkAttachment(
      userId,
      "TF",
      AttachmentScope.project,
      null,
      null,
      "Architecture Wiki",
      "https://example.com/wiki"
    );
    assertEquals(AttachmentScope.project, projectLink.attachmentScope());
    assertEquals(AttachmentCategory.link, projectLink.category());
    assertEquals("https://example.com/wiki", projectLink.externalUrl());
    assertNull(projectLink.sprintId());
    assertNull(projectLink.ticketId());
    assertNull(projectLink.objectKey());
    assertNull(projectLink.mimeType());
    assertNull(projectLink.sizeBytes());

    AttachmentResponse sprintLink = service.createLinkAttachment(
      userId,
      "TF",
      AttachmentScope.sprint,
      sprintId,
      null,
      "Sprint Board",
      "https://example.com/sprint-1"
    );
    assertEquals(AttachmentScope.sprint, sprintLink.attachmentScope());
    assertEquals(sprintId, sprintLink.sprintId());
    assertNull(sprintLink.ticketId());

    AttachmentResponse ticketLink = service.createLinkAttachment(
      userId,
      "TF",
      AttachmentScope.ticket,
      null,
      ticketId,
      "Figma Design",
      "https://figma.com/file/123"
    );
    assertEquals(AttachmentScope.ticket, ticketLink.attachmentScope());
    assertNull(ticketLink.sprintId());
    assertEquals(ticketId, ticketLink.ticketId());
    assertEquals("https://figma.com/file/123", ticketLink.externalUrl());
  }

  @Test
  void findByObjectKeyForUserValidatesAccessForExistingAttachment() {
    UUID userId = UUID.randomUUID();
    UUID projectId = UUID.randomUUID();
    UUID sprintId = UUID.randomUUID();
    String finalKey = "attachments/" + UUID.randomUUID();
    Project project = project(projectId, ProjectStatus.on_going);
    Sprint sprint = Sprint.builder().id(sprintId).project(project).build();
    Attachment stored = Attachment.builder()
      .id(UUID.randomUUID())
      .project(project)
      .sprint(sprint)
      .scope(AttachmentScope.sprint)
      .category(AttachmentCategory.document)
      .title("Kickoff")
      .objectKey(finalKey)
      .mimeType("application/pdf")
      .sizeBytes(2_048L)
      .createdAt(OffsetDateTime.now())
      .build();

    when(attachmentRepository.findByObjectKey(finalKey)).thenReturn(
      Optional.of(stored)
    );
    when(
      projectMemberRepository.findByProjectIdAndUserId(projectId, userId)
    ).thenReturn(Optional.of(member(project, ProjectRole.member)));
    when(sprintRepository.findByIdAndProjectId(sprintId, projectId)).thenReturn(
      Optional.of(sprint)
    );

    Optional<AttachmentResponse> found = service.findByObjectKeyForUser(
      finalKey,
      userId
    );
    assertTrue(found.isPresent());
    assertEquals(stored.getId(), found.get().id());
    assertEquals(sprintId, found.get().sprintId());
    assertNull(found.get().ticketId());
  }

  @Test
  void rejectsHiddenTicketForMemberButAllowsAdmin() {
    UUID memberId = UUID.randomUUID();
    UUID adminId = UUID.randomUUID();
    UUID projectId = UUID.randomUUID();
    UUID ticketId = UUID.randomUUID();
    Project project = project(projectId, ProjectStatus.on_going);
    Ticket hiddenTicket = ticket(ticketId, project, false);

    when(projectRepository.findByCodePrefix("TF")).thenReturn(
      Optional.of(project)
    );
    when(
      projectMemberRepository.findByProjectIdAndUserId(projectId, memberId)
    ).thenReturn(Optional.of(member(project, ProjectRole.member)));
    when(
      projectMemberRepository.findByProjectIdAndUserId(projectId, adminId)
    ).thenReturn(Optional.of(member(project, ProjectRole.admin)));
    when(ticketRepository.findById(ticketId)).thenReturn(
      Optional.of(hiddenTicket)
    );

    assertThrows(
      ForbiddenException.class,
      () ->
        service.authorizeTarget(
          "TF",
          AttachmentScope.ticket,
          null,
          ticketId,
          memberId
        )
    );

    assertEquals(
      new AttachmentPersistenceService.AuthorizedTarget(
        projectId,
        "TF",
        null,
        ticketId
      ),
      service.authorizeTarget(
        "TF",
        AttachmentScope.ticket,
        null,
        ticketId,
        adminId
      )
    );
  }

  @Test
  void rejectsArchivedProjectNonMemberAndForeignTargets() {
    UUID userId = UUID.randomUUID();
    UUID projectId = UUID.randomUUID();
    UUID otherProjectId = UUID.randomUUID();
    UUID missingSprintId = UUID.randomUUID();
    UUID foreignTicketId = UUID.randomUUID();

    Project archivedProject = project(projectId, ProjectStatus.archived);
    when(projectRepository.findByCodePrefix("ARCH")).thenReturn(
      Optional.of(archivedProject)
    );
    assertThrows(
      ForbiddenException.class,
      () ->
        service.authorizeTarget(
          "ARCH",
          AttachmentScope.project,
          null,
          null,
          userId
        )
    );
    verifyNoInteractions(projectMemberRepository);

    Project activeProject = project(projectId, ProjectStatus.on_going);
    Project otherProject = project(otherProjectId, ProjectStatus.on_going);
    when(projectRepository.findByCodePrefix("TF")).thenReturn(
      Optional.of(activeProject)
    );
    when(
      projectMemberRepository.findByProjectIdAndUserId(projectId, userId)
    ).thenReturn(Optional.empty());
    assertThrows(
      ForbiddenException.class,
      () ->
        service.authorizeTarget(
          "TF",
          AttachmentScope.project,
          null,
          null,
          userId
        )
    );

    when(
      projectMemberRepository.findByProjectIdAndUserId(projectId, userId)
    ).thenReturn(Optional.of(member(activeProject, ProjectRole.member)));
    when(
      sprintRepository.findByIdAndProjectId(missingSprintId, projectId)
    ).thenReturn(Optional.empty());
    assertThrows(
      DataNotFoundException.class,
      () ->
        service.authorizeTarget(
          "TF",
          AttachmentScope.sprint,
          missingSprintId,
          null,
          userId
        )
    );

    when(ticketRepository.findById(foreignTicketId)).thenReturn(
      Optional.of(ticket(foreignTicketId, otherProject, true))
    );
    assertThrows(
      DataNotFoundException.class,
      () ->
        service.authorizeTarget(
          "TF",
          AttachmentScope.ticket,
          null,
          foreignTicketId,
          userId
        )
    );
  }

  private Project project(UUID id, ProjectStatus status) {
    return Project.builder()
      .id(id)
      .codePrefix("TF")
      .status(status)
      .build();
  }

  private ProjectMember member(Project project, ProjectRole role) {
    return ProjectMember.builder().project(project).role(role).build();
  }

  private Ticket ticket(UUID id, Project project, boolean visible) {
    Ticket ticket = new Ticket();
    ticket.setId(id);
    ticket.setProject(project);
    ticket.setVisibleToMember(visible);
    return ticket;
  }
}
