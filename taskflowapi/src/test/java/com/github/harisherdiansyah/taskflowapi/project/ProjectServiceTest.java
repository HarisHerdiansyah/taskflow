package com.github.harisherdiansyah.taskflowapi.project;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.github.harisherdiansyah.taskflowapi.common.event.ProjectCreatedEvent;
import com.github.harisherdiansyah.taskflowapi.common.exception.BadRequestException;
import com.github.harisherdiansyah.taskflowapi.common.exception.DataNotFoundException;
import com.github.harisherdiansyah.taskflowapi.common.exception.DuplicateResourceException;
import com.github.harisherdiansyah.taskflowapi.common.exception.ForbiddenException;
import com.github.harisherdiansyah.taskflowapi.project.dto.NewProjectRequest;
import com.github.harisherdiansyah.taskflowapi.project.dto.ProjectAggregateResponse;
import com.github.harisherdiansyah.taskflowapi.project.dto.ProjectInfoResponse;
import com.github.harisherdiansyah.taskflowapi.project.dto.ProjectMemberResponse;
import com.github.harisherdiansyah.taskflowapi.project.dto.UpdateProjectRequest;
import com.github.harisherdiansyah.taskflowapi.ticket.TicketRepository;
import com.github.harisherdiansyah.taskflowapi.user.User;
import jakarta.persistence.EntityManager;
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

@ExtendWith(MockitoExtension.class)
class ProjectServiceTest {

  @Mock
  private ProjectRepository projectRepo;

  @Mock
  private ProjectMemberRepository projectMemberRepo;

  @Mock
  private TicketRepository ticketRepo;

  @Mock
  private EntityManager entityManager;

  @Mock
  private ApplicationEventPublisher eventPublisher;

  private ProjectService projectService;

  @BeforeEach
  void setUp() {
    projectService = new ProjectService(
      projectRepo,
      projectMemberRepo,
      ticketRepo,
      entityManager,
      eventPublisher
    );
  }

  @Test
  void createProject_savesProjectAndAdminMemberWhenPrefixUnique() {
    UUID creatorId = UUID.randomUUID();
    UUID projectId = UUID.randomUUID();
    User creatorRef = User.builder()
      .id(creatorId)
      .username("harisdev")
      .email("haris@example.com")
      .build();
    NewProjectRequest request = new NewProjectRequest(
      "Taskflow Core",
      "TFC",
      "Core backend project"
    );

    when(projectRepo.existsByCodePrefix("TFC")).thenReturn(false);
    when(entityManager.getReference(User.class, creatorId)).thenReturn(
      creatorRef
    );
    when(projectRepo.save(any(Project.class))).thenAnswer(inv -> {
      Project p = inv.getArgument(0);
      p.setId(projectId);
      return p;
    });

    projectService.createProject(request, creatorId);

    ArgumentCaptor<Project> projectCaptor = ArgumentCaptor.forClass(
      Project.class
    );
    verify(projectRepo).save(projectCaptor.capture());
    assertEquals("Taskflow Core", projectCaptor.getValue().getName());
    assertEquals("TFC", projectCaptor.getValue().getCodePrefix());
    assertEquals(creatorRef, projectCaptor.getValue().getCreator());

    ArgumentCaptor<ProjectMember> memberCaptor = ArgumentCaptor.forClass(
      ProjectMember.class
    );
    verify(projectMemberRepo).save(memberCaptor.capture());
    assertEquals(ProjectRole.admin, memberCaptor.getValue().getRole());
    assertEquals(creatorRef, memberCaptor.getValue().getUser());
    verify(eventPublisher).publishEvent(new ProjectCreatedEvent(projectId));
  }

  @Test
  void createProject_throwsDuplicateResourceWhenCodePrefixExists() {
    when(projectRepo.existsByCodePrefix("TFC")).thenReturn(true);

    assertThrows(DuplicateResourceException.class, () ->
      projectService.createProject(
        new NewProjectRequest("Taskflow", "TFC", "Desc"),
        UUID.randomUUID()
      )
    );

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

    assertThrows(DataNotFoundException.class, () ->
      projectService.getProjectInfo("MISSING")
    );
  }

  @Test
  void getProjectMembers_returnsMembersWhenProjectExistsAndThrowsWhenMissing() {
    List<ProjectMemberResponse> expected = List.of(
      new ProjectMemberResponse(
        UUID.randomUUID(),
        "Haris Herdiansyah",
        "haris@example.com",
        ProjectRole.admin,
        OffsetDateTime.now()
      )
    );
    when(projectRepo.existsByCodePrefix("TFC")).thenReturn(true);
    when(projectRepo.findProjectMembersByProjectCodePrefix("TFC")).thenReturn(
      expected
    );
    when(projectRepo.existsByCodePrefix("MISSING")).thenReturn(false);

    List<ProjectMemberResponse> members = projectService.getProjectMembers(
      "TFC"
    );
    assertEquals(1, members.size());
    assertEquals("Haris Herdiansyah", members.get(0).userName());
    assertEquals(ProjectRole.admin, members.get(0).role());

    assertThrows(DataNotFoundException.class, () ->
      projectService.getProjectMembers("MISSING")
    );
  }

  @Test
  void getProjectList_returnsAggregatedProjectsForUser() {
    UUID userId = UUID.randomUUID();
    List<ProjectAggregateResponse> expected = List.of(
      new ProjectAggregateResponse(
        "Taskflow Core",
        "TFC",
        "Core backend",
        ProjectStatus.on_going,
        5L,
        3L
      )
    );
    when(projectRepo.findProjectListAgg(userId)).thenReturn(expected);

    List<ProjectAggregateResponse> result = projectService.getProjectList(
      userId
    );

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
      new UpdateProjectRequest(
        "  New Name ",
        " New desc ",
        ProjectStatus.on_hold
      )
    );

    assertEquals("New Name", updated.name());
    assertEquals("New desc", updated.description());
    assertEquals(ProjectStatus.on_hold, updated.status());

    // Option 1: setting archived via PATCH is rejected
    assertThrows(BadRequestException.class, () ->
      projectService.updateProject(
        "TFC",
        new UpdateProjectRequest("New Name", "New desc", ProjectStatus.archived)
      )
    );

    // Already archived project rejected
    project.setStatus(ProjectStatus.archived);
    assertThrows(ForbiddenException.class, () ->
      projectService.updateProject(
        "TFC",
        new UpdateProjectRequest("New Name", "New desc", ProjectStatus.on_going)
      )
    );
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
    assertThrows(BadRequestException.class, () ->
      projectService.unarchiveProject("TFC")
    );

    // Archive sets status to archived without SQL delete
    projectService.archiveProject("TFC");
    assertEquals(ProjectStatus.archived, project.getStatus());
    verify(projectRepo, never()).delete(any());

    // Archive again throws ForbiddenException
    assertThrows(ForbiddenException.class, () ->
      projectService.archiveProject("TFC")
    );

    // Unarchive restores fallback to on_going
    ProjectInfoResponse restored = projectService.unarchiveProject("TFC");
    assertEquals(ProjectStatus.on_going, restored.status());
  }

  @Test
  void leaveProject_removesNonAdminAndRejectsAdmin() {
    UUID projectId = UUID.randomUUID();
    UUID adminId = UUID.randomUUID();
    UUID maintainerId = UUID.randomUUID();
    UUID memberId = UUID.randomUUID();
    Project archivedProject = Project.builder()
      .id(projectId)
      .codePrefix("TFC")
      .status(ProjectStatus.archived)
      .build();
    ProjectMember adminMember = ProjectMember.builder()
      .id(UUID.randomUUID())
      .project(archivedProject)
      .role(ProjectRole.admin)
      .build();
    ProjectMember maintainerMember = ProjectMember.builder()
      .id(UUID.randomUUID())
      .project(archivedProject)
      .role(ProjectRole.maintainer)
      .build();
    ProjectMember regularMember = ProjectMember.builder()
      .id(UUID.randomUUID())
      .project(archivedProject)
      .role(ProjectRole.member)
      .build();

    when(projectRepo.findByCodePrefix("TFC")).thenReturn(
      Optional.of(archivedProject)
    );
    when(
      projectMemberRepo.findByProjectIdAndUserId(projectId, adminId)
    ).thenReturn(Optional.of(adminMember));
    when(
      projectMemberRepo.findByProjectIdAndUserId(projectId, maintainerId)
    ).thenReturn(Optional.of(maintainerMember));
    when(
      projectMemberRepo.findByProjectIdAndUserId(projectId, memberId)
    ).thenReturn(Optional.of(regularMember));

    assertThrows(BadRequestException.class, () ->
      projectService.leaveProject("TFC", adminId)
    );
    verify(projectMemberRepo, never()).deleteById(adminMember.getId());

    projectService.leaveProject("TFC", maintainerId);
    verify(ticketRepo).unassignTicketsByAssigneeMemberId(
      maintainerMember.getId()
    );
    verify(ticketRepo).clearReporterByMemberId(maintainerMember.getId());
    verify(projectMemberRepo).deleteById(maintainerMember.getId());

    projectService.leaveProject("TFC", memberId);
    verify(ticketRepo).unassignTicketsByAssigneeMemberId(regularMember.getId());
    verify(ticketRepo).clearReporterByMemberId(regularMember.getId());
    verify(projectMemberRepo).deleteById(regularMember.getId());
  }

  @Test
  void transferAdmin_updatesRolesAndProjectCreatorAndValidatesTarget() {
    UUID projectId = UUID.randomUUID();
    UUID adminId = UUID.randomUUID();
    UUID targetId = UUID.randomUUID();
    UUID missingId = UUID.randomUUID();
    Project project = Project.builder()
      .id(projectId)
      .codePrefix("TFC")
      .status(ProjectStatus.archived)
      .build();
    User targetUserRef = User.builder()
      .id(targetId)
      .username("next_owner")
      .build();
    ProjectMember currentAdmin = ProjectMember.builder()
      .id(UUID.randomUUID())
      .project(project)
      .role(ProjectRole.admin)
      .build();
    ProjectMember targetMember = ProjectMember.builder()
      .id(UUID.randomUUID())
      .project(project)
      .role(ProjectRole.maintainer)
      .build();

    when(projectRepo.findByCodePrefix("TFC")).thenReturn(Optional.of(project));
    when(
      projectMemberRepo.findByProjectIdAndUserId(projectId, adminId)
    ).thenReturn(Optional.of(currentAdmin));
    when(
      projectMemberRepo.findByProjectIdAndUserId(projectId, targetId)
    ).thenReturn(Optional.of(targetMember));
    when(
      projectMemberRepo.findByProjectIdAndUserId(projectId, missingId)
    ).thenReturn(Optional.empty());
    when(entityManager.getReference(User.class, targetId)).thenReturn(
      targetUserRef
    );

    assertThrows(BadRequestException.class, () ->
      projectService.transferAdmin("TFC", adminId, adminId)
    );
    assertThrows(DataNotFoundException.class, () ->
      projectService.transferAdmin("TFC", adminId, missingId)
    );

    projectService.transferAdmin("TFC", adminId, targetId);

    assertEquals(ProjectRole.member, currentAdmin.getRole());
    assertEquals(ProjectRole.admin, targetMember.getRole());
    assertEquals(targetUserRef, project.getCreator());
    verify(projectMemberRepo).save(currentAdmin);
    verify(projectMemberRepo).save(targetMember);
    verify(projectRepo).save(project);
  }

  @Test
  void updateMemberRole_updatesBetweenMaintainerAndMemberAndEnforcesGuards() {
    UUID projectId = UUID.randomUUID();
    UUID adminId = UUID.randomUUID();
    UUID targetId = UUID.randomUUID();
    UUID missingId = UUID.randomUUID();
    Project activeProject = Project.builder()
      .id(projectId)
      .codePrefix("TFC")
      .status(ProjectStatus.on_going)
      .build();
    Project archivedProject = Project.builder()
      .id(projectId)
      .codePrefix("TFC")
      .status(ProjectStatus.archived)
      .build();
    ProjectMember targetMember = ProjectMember.builder()
      .project(activeProject)
      .role(ProjectRole.member)
      .build();

    assertThrows(BadRequestException.class, () ->
      projectService.updateMemberRole(
        "TFC",
        adminId,
        adminId,
        ProjectRole.maintainer
      )
    );
    assertThrows(BadRequestException.class, () ->
      projectService.updateMemberRole(
        "TFC",
        adminId,
        targetId,
        ProjectRole.admin
      )
    );

    when(projectRepo.findByCodePrefix("TFC")).thenReturn(
      Optional.of(archivedProject)
    );
    assertThrows(ForbiddenException.class, () ->
      projectService.updateMemberRole(
        "TFC",
        adminId,
        targetId,
        ProjectRole.maintainer
      )
    );

    when(projectRepo.findByCodePrefix("TFC")).thenReturn(
      Optional.of(activeProject)
    );
    when(
      projectMemberRepo.findByProjectIdAndUserId(projectId, missingId)
    ).thenReturn(Optional.empty());
    assertThrows(DataNotFoundException.class, () ->
      projectService.updateMemberRole(
        "TFC",
        adminId,
        missingId,
        ProjectRole.maintainer
      )
    );

    when(
      projectMemberRepo.findByProjectIdAndUserId(projectId, targetId)
    ).thenReturn(Optional.of(targetMember));
    projectService.updateMemberRole(
      "TFC",
      adminId,
      targetId,
      ProjectRole.maintainer
    );
    assertEquals(ProjectRole.maintainer, targetMember.getRole());

    projectService.updateMemberRole(
      "TFC",
      adminId,
      targetId,
      ProjectRole.member
    );
    assertEquals(ProjectRole.member, targetMember.getRole());
  }

  @Test
  void kickMember_allowsAdminToKickMaintainerAndMemberAndMaintainerToKickMember() {
    UUID projectId = UUID.randomUUID();
    UUID adminId = UUID.randomUUID();
    UUID maintainerId = UUID.randomUUID();
    UUID memberId = UUID.randomUUID();
    Project activeProject = Project.builder()
      .id(projectId)
      .codePrefix("TFC")
      .status(ProjectStatus.on_going)
      .build();
    ProjectMember admin = ProjectMember.builder()
      .id(UUID.randomUUID())
      .project(activeProject)
      .role(ProjectRole.admin)
      .build();
    ProjectMember maintainer = ProjectMember.builder()
      .id(UUID.randomUUID())
      .project(activeProject)
      .role(ProjectRole.maintainer)
      .build();
    ProjectMember regularMember = ProjectMember.builder()
      .id(UUID.randomUUID())
      .project(activeProject)
      .role(ProjectRole.member)
      .build();

    when(projectRepo.findByCodePrefix("TFC")).thenReturn(
      Optional.of(activeProject)
    );
    when(
      projectMemberRepo.findByProjectIdAndUserId(projectId, adminId)
    ).thenReturn(Optional.of(admin));
    when(
      projectMemberRepo.findByProjectIdAndUserId(projectId, maintainerId)
    ).thenReturn(Optional.of(maintainer));
    when(
      projectMemberRepo.findByProjectIdAndUserId(projectId, memberId)
    ).thenReturn(Optional.of(regularMember));

    projectService.kickMember("TFC", maintainerId, memberId);
    verify(ticketRepo).unassignTicketsByAssigneeMemberId(regularMember.getId());
    verify(ticketRepo).clearReporterByMemberId(regularMember.getId());
    verify(projectMemberRepo).deleteById(regularMember.getId());

    projectService.kickMember("TFC", adminId, maintainerId);
    verify(ticketRepo).unassignTicketsByAssigneeMemberId(maintainer.getId());
    verify(ticketRepo).clearReporterByMemberId(maintainer.getId());
    verify(projectMemberRepo).deleteById(maintainer.getId());
  }

  @Test
  void kickMember_rejectsAdminTargetMaintainerVsMaintainerSelfKickAndArchivedProject() {
    UUID projectId = UUID.randomUUID();
    UUID adminId = UUID.randomUUID();
    UUID maintainerAId = UUID.randomUUID();
    UUID maintainerBId = UUID.randomUUID();
    UUID missingId = UUID.randomUUID();
    Project activeProject = Project.builder()
      .id(projectId)
      .codePrefix("TFC")
      .status(ProjectStatus.on_going)
      .build();
    Project archivedProject = Project.builder()
      .id(projectId)
      .codePrefix("TFC")
      .status(ProjectStatus.archived)
      .build();
    ProjectMember admin = ProjectMember.builder()
      .id(UUID.randomUUID())
      .project(activeProject)
      .role(ProjectRole.admin)
      .build();
    ProjectMember maintainerA = ProjectMember.builder()
      .id(UUID.randomUUID())
      .project(activeProject)
      .role(ProjectRole.maintainer)
      .build();
    ProjectMember maintainerB = ProjectMember.builder()
      .id(UUID.randomUUID())
      .project(activeProject)
      .role(ProjectRole.maintainer)
      .build();

    assertThrows(BadRequestException.class, () ->
      projectService.kickMember("TFC", adminId, adminId)
    );

    when(projectRepo.findByCodePrefix("TFC")).thenReturn(
      Optional.of(archivedProject)
    );
    assertThrows(ForbiddenException.class, () ->
      projectService.kickMember("TFC", adminId, maintainerAId)
    );

    when(projectRepo.findByCodePrefix("TFC")).thenReturn(
      Optional.of(activeProject)
    );
    when(
      projectMemberRepo.findByProjectIdAndUserId(projectId, adminId)
    ).thenReturn(Optional.of(admin));
    when(
      projectMemberRepo.findByProjectIdAndUserId(projectId, maintainerAId)
    ).thenReturn(Optional.of(maintainerA));
    when(
      projectMemberRepo.findByProjectIdAndUserId(projectId, maintainerBId)
    ).thenReturn(Optional.of(maintainerB));
    when(
      projectMemberRepo.findByProjectIdAndUserId(projectId, missingId)
    ).thenReturn(Optional.empty());

    assertThrows(DataNotFoundException.class, () ->
      projectService.kickMember("TFC", adminId, missingId)
    );
    assertThrows(ForbiddenException.class, () ->
      projectService.kickMember("TFC", maintainerAId, adminId)
    );
    assertThrows(ForbiddenException.class, () ->
      projectService.kickMember("TFC", maintainerAId, maintainerBId)
    );
    verify(projectMemberRepo, never()).deleteById(any());
    verify(ticketRepo, never()).unassignTicketsByAssigneeMemberId(any());
  }
}
