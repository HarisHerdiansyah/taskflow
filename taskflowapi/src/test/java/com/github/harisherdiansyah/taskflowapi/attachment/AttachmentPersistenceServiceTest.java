package com.github.harisherdiansyah.taskflowapi.attachment;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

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
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AttachmentPersistenceServiceTest {

  @Mock
  private ProjectRepository projectRepository;

  @Mock
  private ProjectMemberRepository projectMemberRepository;

  @Mock
  private SprintRepository sprintRepository;

  @Mock
  private TicketRepository ticketRepository;

  private AttachmentPersistenceService service;

  @BeforeEach
  void setUp() {
    service = new AttachmentPersistenceService(
      projectRepository,
      projectMemberRepository,
      sprintRepository,
      ticketRepository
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
