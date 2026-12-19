package com.github.harisherdiansyah.taskflowapi.project;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

import com.github.harisherdiansyah.taskflowapi.common.event.ProjectCreatedEvent;

import com.github.harisherdiansyah.taskflowapi.common.exception.BadRequestException;
import com.github.harisherdiansyah.taskflowapi.common.exception.DataNotFoundException;
import com.github.harisherdiansyah.taskflowapi.common.exception.DuplicateResourceException;
import com.github.harisherdiansyah.taskflowapi.common.exception.ForbiddenException;
import com.github.harisherdiansyah.taskflowapi.common.service.EmailService;
import com.github.harisherdiansyah.taskflowapi.common.service.SendEmailDTO;
import com.github.harisherdiansyah.taskflowapi.project.dto.CreateInvitationRequest;
import com.github.harisherdiansyah.taskflowapi.project.dto.NewProjectRequest;
import com.github.harisherdiansyah.taskflowapi.project.dto.ProjectAggregateResponse;
import com.github.harisherdiansyah.taskflowapi.project.dto.ProjectInfoResponse;
import com.github.harisherdiansyah.taskflowapi.project.dto.ProjectMemberResponse;
import com.github.harisherdiansyah.taskflowapi.project.dto.UpdateProjectRequest;
import com.github.harisherdiansyah.taskflowapi.user.User;

import jakarta.persistence.EntityManager;

@ExtendWith(MockitoExtension.class)
class ProjectServiceTest {

  @Mock
  private ProjectRepository projectRepo;

  @Mock
  private ProjectMemberRepository projectMemberRepo;

  @Mock
  private InvitationRepository invitationRepo;

  @Mock
  private EntityManager entityManager;

  @Mock
  private ApplicationEventPublisher eventPublisher;

  @Mock
  private EmailService emailService;

  @Mock
  private TransactionTemplate transactionTemplate;

  private ProjectService projectService;

  @BeforeEach
  void setUp() {
    projectService = new ProjectService(
        projectRepo,
        projectMemberRepo,
        invitationRepo,
        entityManager,
        eventPublisher,
        emailService,
        transactionTemplate);
    ReflectionTestUtils.setField(projectService, "frontendOrigin", "http://localhost:3000");
    ReflectionTestUtils.setField(projectService, "invitationExpirationDays", 7L);
    lenient().when(transactionTemplate.execute(any())).thenAnswer(invocation -> {
      TransactionCallback<?> callback = invocation.getArgument(0);
      return callback.doInTransaction(null);
    });
  }

  @Test
  void createProject_savesProjectAndAdminMemberWhenPrefixUnique() {
    UUID creatorId = UUID.randomUUID();
    UUID projectId = UUID.randomUUID();
    User creatorRef = User.builder().id(creatorId).username("harisdev").email("haris@example.com").build();
    NewProjectRequest request = new NewProjectRequest("Taskflow Core", "TFC", "Core backend project");

    when(projectRepo.existsByCodePrefix("TFC")).thenReturn(false);
    when(entityManager.getReference(User.class, creatorId)).thenReturn(creatorRef);
    when(projectRepo.save(any(Project.class))).thenAnswer(inv -> {
      Project p = inv.getArgument(0);
      p.setId(projectId);
      return p;
    });

    projectService.createProject(request, creatorId);

    ArgumentCaptor<Project> projectCaptor = ArgumentCaptor.forClass(Project.class);
    verify(projectRepo).save(projectCaptor.capture());
    assertEquals("Taskflow Core", projectCaptor.getValue().getName());
    assertEquals("TFC", projectCaptor.getValue().getCodePrefix());
    assertEquals(creatorRef, projectCaptor.getValue().getCreator());

    ArgumentCaptor<ProjectMember> memberCaptor = ArgumentCaptor.forClass(ProjectMember.class);
    verify(projectMemberRepo).save(memberCaptor.capture());
    assertEquals(ProjectRole.admin, memberCaptor.getValue().getRole());
    assertEquals(creatorRef, memberCaptor.getValue().getUser());
    verify(eventPublisher).publishEvent(new ProjectCreatedEvent(projectId));
  }

  @Test
  void createProject_throwsDuplicateResourceWhenCodePrefixExists() {
    when(projectRepo.existsByCodePrefix("TFC")).thenReturn(true);

    assertThrows(
        DuplicateResourceException.class,
        () -> projectService.createProject(
            new NewProjectRequest("Taskflow", "TFC", "Desc"),
            UUID.randomUUID()));

    verify(projectRepo, never()).save(any());
    verify(projectMemberRepo, never()).save(any());
  }

  @Test
  void getProjectInfo_returnsResponseWhenFoundAndThrowsWhenMissing() {
    Project project = Project.builder()
        .name("Taskflow Core")
        .codePrefix("TFC")
        .description("Core backend")
        .status(ProjectStatus.on_going)
        .build();
    when(projectRepo.findByCodePrefix("TFC")).thenReturn(Optional.of(project));
    when(projectRepo.findByCodePrefix("MISSING")).thenReturn(Optional.empty());

    ProjectInfoResponse info = projectService.getProjectInfo("TFC");
    assertEquals("Taskflow Core", info.name());
    assertEquals("Core backend", info.description());
    assertEquals(ProjectStatus.on_going, info.status());

    assertThrows(DataNotFoundException.class, () -> projectService.getProjectInfo("MISSING"));
  }

  @Test
  void getProjectMembers_returnsMembersWhenProjectExistsAndThrowsWhenMissing() {
    List<ProjectMemberResponse> expected = List.of(
        new ProjectMemberResponse("Haris Herdiansyah", "haris@example.com", ProjectRole.admin, OffsetDateTime.now()));
    when(projectRepo.existsByCodePrefix("TFC")).thenReturn(true);
    when(projectRepo.findProjectMembersByProjectCodePrefix("TFC")).thenReturn(expected);
    when(projectRepo.existsByCodePrefix("MISSING")).thenReturn(false);

    List<ProjectMemberResponse> members = projectService.getProjectMembers("TFC");
    assertEquals(1, members.size());
    assertEquals("Haris Herdiansyah", members.get(0).userName());
    assertEquals(ProjectRole.admin, members.get(0).role());

    assertThrows(DataNotFoundException.class, () -> projectService.getProjectMembers("MISSING"));
  }

  @Test
  void getProjectList_returnsAggregatedProjectsForUser() {
    UUID userId = UUID.randomUUID();
    List<ProjectAggregateResponse> expected = List.of(
        new ProjectAggregateResponse("Taskflow Core", "TFC", "Core backend", ProjectStatus.on_going, 5L, 3L));
    when(projectRepo.findProjectListAgg(userId)).thenReturn(expected);

    List<ProjectAggregateResponse> result = projectService.getProjectList(userId);

    assertEquals(1, result.size());
    assertEquals("Taskflow Core", result.get(0).projectName());
    assertEquals("TFC", result.get(0).codePrefix());
    assertEquals("Core backend", result.get(0).description());
    assertEquals(5L, result.get(0).totalTicket());
    assertEquals(3L, result.get(0).totalMember());
  }

  @Test
  void updateProject_updatesMetadataWhenActiveAndRejectsInvalidStates() {
    UUID projectId = UUID.randomUUID();
    Project project = Project.builder()
        .id(projectId)
        .name("Old Name")
        .codePrefix("TFC")
        .description("Old desc")
        .status(ProjectStatus.on_going)
        .build();

    when(projectRepo.findByCodePrefix("TFC")).thenReturn(Optional.of(project));
    when(projectRepo.save(project)).thenReturn(project);

    ProjectInfoResponse updated = projectService.updateProject(
        "TFC",
        new UpdateProjectRequest("  New Name ", " New desc ", ProjectStatus.on_hold));

    assertEquals("New Name", updated.name());
    assertEquals("New desc", updated.description());
    assertEquals(ProjectStatus.on_hold, updated.status());

    // Option 1: setting archived via PATCH is rejected
    assertThrows(
        BadRequestException.class,
        () -> projectService.updateProject(
            "TFC",
            new UpdateProjectRequest("New Name", "New desc", ProjectStatus.archived)));

    // Already archived project rejected
    project.setStatus(ProjectStatus.archived);
    assertThrows(
        ForbiddenException.class,
        () -> projectService.updateProject(
            "TFC",
            new UpdateProjectRequest("New Name", "New desc", ProjectStatus.on_going)));
  }

  @Test
  void archiveAndUnarchiveProject_togglesArchivedStatusWithoutDeletingRow() {
    UUID projectId = UUID.randomUUID();
    Project project = Project.builder()
        .id(projectId)
        .name("Taskflow Core")
        .codePrefix("TFC")
        .description("Core backend")
        .status(ProjectStatus.on_going)
        .build();

    when(projectRepo.findByCodePrefix("TFC")).thenReturn(Optional.of(project));
    when(projectRepo.save(project)).thenReturn(project);

    // Unarchive fails while not archived
    assertThrows(BadRequestException.class, () -> projectService.unarchiveProject("TFC"));

    // Archive sets status to archived without SQL delete
    projectService.archiveProject("TFC");
    assertEquals(ProjectStatus.archived, project.getStatus());
    verify(projectRepo, never()).delete(any());

    // Archive again throws ForbiddenException
    assertThrows(ForbiddenException.class, () -> projectService.archiveProject("TFC"));

    // Unarchive restores fallback to on_going
    ProjectInfoResponse restored = projectService.unarchiveProject("TFC");
    assertEquals(ProjectStatus.on_going, restored.status());
  }

  @Test
  void createInvitation_persistsTokenAndDispatchesEmailWhenEligible() {
    UUID projectId = UUID.randomUUID();
    UUID inviterId = UUID.randomUUID();
    Project project = Project.builder().id(projectId).name("Taskflow Core").codePrefix("TFC").build();
    User inviterRef = User.builder().id(inviterId).username("harisdev").build();

    when(projectRepo.findByCodePrefix("TFC")).thenReturn(Optional.of(project));
    when(projectMemberRepo.existsByProjectIdAndUserEmailIgnoreCase(projectId, "invitee@example.com"))
        .thenReturn(false);
    when(entityManager.getReference(User.class, inviterId)).thenReturn(inviterRef);

    projectService.createInvitation(new CreateInvitationRequest("  Invitee@Example.com "), "TFC", inviterId);

    ArgumentCaptor<ProjectInvitation> invitationCaptor = ArgumentCaptor.forClass(ProjectInvitation.class);
    verify(invitationRepo).saveAndFlush(invitationCaptor.capture());
    ProjectInvitation saved = invitationCaptor.getValue();
    assertEquals(project, saved.getProject());
    assertEquals("invitee@example.com", saved.getEmail());
    assertEquals(inviterRef, saved.getInvitedBy());
    assertNotNull(saved.getInvitationToken());
    assertEquals(43, saved.getInvitationToken().length());
    assertTrue(saved.getExpiresAt().isAfter(OffsetDateTime.now().plusDays(6)));

    ArgumentCaptor<SendEmailDTO> emailCaptor = ArgumentCaptor.forClass(SendEmailDTO.class);
    verify(emailService).sendEmail(emailCaptor.capture());
    assertEquals("invitee@example.com", emailCaptor.getValue().to());
    assertTrue(emailCaptor.getValue().content().contains(
        "http://localhost:3000/invitations/" + saved.getInvitationToken()));
  }

  @Test
  void createInvitation_rejectsExistingMember() {
    UUID projectId = UUID.randomUUID();
    UUID inviterId = UUID.randomUUID();
    Project project = Project.builder().id(projectId).name("Taskflow Core").codePrefix("TFC").build();
    when(projectRepo.findByCodePrefix("TFC")).thenReturn(Optional.of(project));

    when(projectMemberRepo.existsByProjectIdAndUserEmailIgnoreCase(projectId, "member@example.com"))
        .thenReturn(true);
    assertThrows(
        DuplicateResourceException.class,
        () -> projectService.createInvitation(new CreateInvitationRequest("member@example.com"), "TFC", inviterId));

    verify(invitationRepo, never()).saveAndFlush(any());
    verify(emailService, never()).sendEmail(any());
  }

  @Test
  void deleteInvitation_deletesWhenFoundAndThrowsNotFoundWhenMissing() {
    UUID invitationId = UUID.randomUUID();
    ProjectInvitation invitation = ProjectInvitation.builder().id(invitationId).build();

    when(invitationRepo.findByIdAndProjectCodePrefix(invitationId, "TFC"))
        .thenReturn(Optional.of(invitation))
        .thenReturn(Optional.empty());

    projectService.deleteInvitation("TFC", invitationId);
    verify(invitationRepo).delete(invitation);

    assertThrows(DataNotFoundException.class, () -> projectService.deleteInvitation("TFC", invitationId));
    verify(invitationRepo).delete(any());
  }
}

