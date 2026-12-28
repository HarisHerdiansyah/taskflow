package com.github.harisherdiansyah.taskflowapi.project;

import java.util.List;
import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
import lombok.RequiredArgsConstructor;

/**
 * Handles core project lifecycle operations including creation, updates,
 * archiving, and member listing.
 */
@Service
@RequiredArgsConstructor
public class ProjectService {
  private final ProjectRepository projectRepo;
  private final ProjectMemberRepository projectMemberRepo;
  private final TicketRepository ticketRepo;
  private final EntityManager entityManager;
  private final ApplicationEventPublisher eventPublisher;

  /**
   * Creates a new project, assigns the creator as {@code admin}, and publishes a
   * {@link ProjectCreatedEvent} to initialize default ticket statuses.
   */
  @Transactional
  public void createProject(NewProjectRequest newProjectRequest, UUID creatorId) {
    String codePrefix = newProjectRequest.codePrefix().trim();
    if (projectRepo.existsByCodePrefix(codePrefix)) {
      throw new DuplicateResourceException(String.format("Project (%s) already exists.", codePrefix));
    }

    User creatorRef = entityManager.getReference(User.class, creatorId);

    Project project = Project.builder()
        .name(newProjectRequest.name().trim())
        .codePrefix(codePrefix)
        .description(newProjectRequest.description().trim())
        .creator(creatorRef)
        .build();

    Project savedProject = projectRepo.save(project);
    ProjectMember projectAdmin = ProjectMember.builder()
        .project(savedProject)
        .user(creatorRef)
        .role(ProjectRole.admin)
        .build();

    projectMemberRepo.save(projectAdmin);
    eventPublisher.publishEvent(new ProjectCreatedEvent(savedProject.getId()));
  }

  /** Returns aggregated project summaries visible to the authenticated user. */
  @Transactional(readOnly = true)
  public List<ProjectAggregateResponse> getProjectList(UUID userId) {
    return projectRepo.findProjectListAgg(userId);
  }

  /**
   * Returns basic metadata and status for the project matching
   * {@code codePrefix}.
   */
  @Transactional(readOnly = true)
  public ProjectInfoResponse getProjectInfo(String codePrefix) {
    Project project = findProjectOrThrow(codePrefix);
    return toProjectInfoResponse(project);
  }

  /** Updates metadata and active status for an unarchived project. */
  @Transactional
  public ProjectInfoResponse updateProject(String codePrefix, UpdateProjectRequest request) {
    Project project = findProjectOrThrow(codePrefix);

    if (project.isArchived()) {
      throw new ForbiddenException(String.format("Project (%s) is archived and cannot be modified.", codePrefix));
    }
    if (request.status() == ProjectStatus.archived) {
      throw new BadRequestException("Use the archive endpoint to archive a project.");
    }

    project.setName(request.name().trim());
    project.setDescription(request.description().trim());
    project.setStatus(request.status());

    Project saved = projectRepo.save(project);
    return toProjectInfoResponse(saved);
  }

  /** Soft-archives a project by updating its status to {@code archived}. */
  @Transactional
  public void archiveProject(String codePrefix) {
    Project project = findProjectOrThrow(codePrefix);

    if (project.isArchived()) {
      throw new ForbiddenException(String.format("Project (%s) is already archived.", codePrefix));
    }

    project.setStatus(ProjectStatus.archived);
    projectRepo.save(project);
  }

  /** Restores an archived project back to {@code on_going} status. */
  @Transactional
  public ProjectInfoResponse unarchiveProject(String codePrefix) {
    Project project = findProjectOrThrow(codePrefix);

    if (!project.isArchived()) {
      throw new BadRequestException(String.format("Project (%s) is not archived.", codePrefix));
    }

    project.setStatus(ProjectStatus.on_going);
    Project saved = projectRepo.save(project);
    return toProjectInfoResponse(saved);
  }

  /**
   * Returns all members and their roles for the project matching
   * {@code codePrefix}.
   */
  @Transactional(readOnly = true)
  public List<ProjectMemberResponse> getProjectMembers(String codePrefix) {
    if (!projectRepo.existsByCodePrefix(codePrefix)) {
      throw new DataNotFoundException(String.format("Project (%s) not found.", codePrefix));
    }
    return projectRepo.findProjectMembersByProjectCodePrefix(codePrefix);
  }

  /**
   * Removes the authenticated user from the project. Non-admin members may leave
   * even when the project is archived, while the single project admin must
   * transfer ownership first.
   */
  @Transactional
  public void leaveProject(String codePrefix, UUID userId) {
    Project project = findProjectOrThrow(codePrefix);
    ProjectMember membership = projectMemberRepo.findByProjectIdAndUserId(project.getId(), userId)
        .orElseThrow(() -> new DataNotFoundException("Project membership not found."));

    if (membership.getRole() == ProjectRole.admin) {
      throw new BadRequestException("Project admin must transfer ownership before leaving the project.");
    }

    removeMembership(membership);
  }

  /**
   * Transfers the single {@code admin} ownership role and
   * {@code projects.creator_id} to {@code targetUserId}, demoting the previous
   * admin to {@code member}. Allowed even when the project is archived.
   */
  @Transactional
  public void transferAdmin(String codePrefix, UUID currentAdminId, UUID targetUserId) {
    if (currentAdminId.equals(targetUserId)) {
      throw new BadRequestException("Cannot transfer admin role to yourself.");
    }

    Project project = findProjectOrThrow(codePrefix);
    ProjectMember currentAdmin = projectMemberRepo.findByProjectIdAndUserId(project.getId(), currentAdminId)
        .orElseThrow(() -> new DataNotFoundException("Project membership not found."));
    if (currentAdmin.getRole() != ProjectRole.admin) {
      throw new ForbiddenException("Only the project admin can transfer ownership.");
    }

    ProjectMember targetMember = projectMemberRepo.findByProjectIdAndUserId(project.getId(), targetUserId)
        .orElseThrow(() -> new DataNotFoundException("Target user is not a member of this project."));

    currentAdmin.setRole(ProjectRole.member);
    targetMember.setRole(ProjectRole.admin);
    project.setCreator(entityManager.getReference(User.class, targetUserId));

    projectMemberRepo.save(currentAdmin);
    projectMemberRepo.save(targetMember);
    projectRepo.save(project);
  }

  /**
   * Updates another project member's role between {@code maintainer} and
   * {@code member}. Rejects self-changes, assigning {@code admin}, and edits on
   * archived projects.
   */
  @Transactional
  public void updateMemberRole(String codePrefix, UUID adminId, UUID targetUserId, ProjectRole newRole) {
    if (adminId.equals(targetUserId)) {
      throw new BadRequestException("You cannot change your own role.");
    }
    if (newRole == ProjectRole.admin) {
      throw new BadRequestException("Use the transfer endpoint to assign the admin role.");
    }

    Project project = findProjectOrThrow(codePrefix);
    if (project.isArchived()) {
      throw new ForbiddenException(String.format("Project (%s) is archived and cannot be modified.", codePrefix));
    }

    ProjectMember targetMember = projectMemberRepo.findByProjectIdAndUserId(project.getId(), targetUserId)
        .orElseThrow(() -> new DataNotFoundException("Target user is not a member of this project."));
    if (targetMember.getRole() == ProjectRole.admin) {
      throw new ForbiddenException("Cannot change the role of the project admin.");
    }

    targetMember.setRole(newRole);
    projectMemberRepo.save(targetMember);
  }

  /**
   * Removes {@code targetUserId} from an active project when requested by an
   * {@code admin} or {@code maintainer}. Target must be {@code maintainer} or
   * {@code member} (never {@code admin}), and maintainers may only kick
   * {@code member} accounts.
   */
  @Transactional
  public void kickMember(String codePrefix, UUID actorId, UUID targetUserId) {
    if (actorId.equals(targetUserId)) {
      throw new BadRequestException("You cannot kick yourself. Use the leave endpoint instead.");
    }

    Project project = findProjectOrThrow(codePrefix);
    if (project.isArchived()) {
      throw new ForbiddenException(String.format("Project (%s) is archived and cannot be modified.", codePrefix));
    }

    ProjectMember actorMembership = projectMemberRepo.findByProjectIdAndUserId(project.getId(), actorId)
        .orElseThrow(() -> new DataNotFoundException("Project membership not found."));
    ProjectMember targetMembership = projectMemberRepo.findByProjectIdAndUserId(project.getId(), targetUserId)
        .orElseThrow(() -> new DataNotFoundException("Target user is not a member of this project."));

    ProjectRole targetRole = targetMembership.getRole();
    if (targetRole != ProjectRole.maintainer && targetRole != ProjectRole.member) {
      throw new ForbiddenException("Cannot kick the project admin.");
    }
    if (actorMembership.getRole() == ProjectRole.maintainer && targetRole != ProjectRole.member) {
      throw new ForbiddenException("Maintainers can only kick regular members.");
    }

    removeMembership(targetMembership);
  }

  private void removeMembership(ProjectMember membership) {
    UUID membershipId = membership.getId();
    ticketRepo.unassignTicketsByAssigneeMemberId(membershipId);
    ticketRepo.clearReporterByMemberId(membershipId);
    projectMemberRepo.deleteById(membershipId);
  }

  /**
   * Finds a project by {@code codePrefix} or throws
   * {@link DataNotFoundException}.
   */
  private Project findProjectOrThrow(String codePrefix) {
    return projectRepo.findByCodePrefix(codePrefix)
        .orElseThrow(() -> new DataNotFoundException(String.format("Project (%s) not found.", codePrefix)));
  }

  private ProjectInfoResponse toProjectInfoResponse(Project project) {
    return new ProjectInfoResponse(
        project.getName(),
        project.getDescription(),
        project.getStatus());
  }
}
