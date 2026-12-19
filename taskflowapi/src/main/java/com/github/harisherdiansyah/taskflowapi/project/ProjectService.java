package com.github.harisherdiansyah.taskflowapi.project;

import java.security.SecureRandom;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import com.github.harisherdiansyah.taskflowapi.common.event.ProjectCreatedEvent;
import com.github.harisherdiansyah.taskflowapi.common.exception.BadRequestException;
import com.github.harisherdiansyah.taskflowapi.common.exception.DataNotFoundException;
import com.github.harisherdiansyah.taskflowapi.common.exception.DuplicateResourceException;
import com.github.harisherdiansyah.taskflowapi.common.exception.ForbiddenException;
import com.github.harisherdiansyah.taskflowapi.common.service.EmailService;
import com.github.harisherdiansyah.taskflowapi.common.service.EmailTemplates;
import com.github.harisherdiansyah.taskflowapi.common.service.SendEmailDTO;
import com.github.harisherdiansyah.taskflowapi.project.dto.CreateInvitationRequest;
import com.github.harisherdiansyah.taskflowapi.project.dto.InvitationResponse;
import com.github.harisherdiansyah.taskflowapi.project.dto.NewProjectRequest;
import com.github.harisherdiansyah.taskflowapi.project.dto.ProjectAggregateResponse;
import com.github.harisherdiansyah.taskflowapi.project.dto.ProjectInfoResponse;
import com.github.harisherdiansyah.taskflowapi.project.dto.ProjectMemberResponse;
import com.github.harisherdiansyah.taskflowapi.project.dto.UpdateProjectRequest;
import com.github.harisherdiansyah.taskflowapi.user.User;

import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ProjectService {
  private static final SecureRandom SECURE_RANDOM = new SecureRandom();

  @Value("${app.frontend-origin:http://localhost:3000}")
  private String frontendOrigin = "http://localhost:3000";

  @Value("${app.project.invitation-expiration-days:7}")
  private long invitationExpirationDays = 7;

  private final ProjectRepository projectRepo;
  private final ProjectMemberRepository projectMemberRepo;
  private final InvitationRepository invitationRepo;
  private final EntityManager entityManager;
  private final ApplicationEventPublisher eventPublisher;
  private final EmailService emailService;
  private final TransactionTemplate transactionTemplate;

  private record InvitationDispatch(String email, String projectName, String token) {
  }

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

  @Transactional(readOnly = true)
  public List<InvitationResponse> getInvitationList(String codePrefix) {
    return invitationRepo.findProjectInvitationsByCodePrefix(codePrefix);
  }

  /**
   * Validates and persists a project invitation in a committed transaction, then
   * dispatches an asynchronous invitation email pointing to {@code /invitations/{token}}.
   */
  public void createInvitation(
      CreateInvitationRequest invitationRequest, String codePrefix, UUID userId) {
    InvitationDispatch dispatch = transactionTemplate.execute(
        status -> saveInvitation(invitationRequest, codePrefix, userId));
    if (dispatch != null) {
      sendInvitationEmail(dispatch);
    }
  }

  private InvitationDispatch saveInvitation(
      CreateInvitationRequest invitationRequest, String codePrefix, UUID userId) {
    Project project = findProjectOrThrow(codePrefix);
    String normalizedEmail = invitationRequest.email().trim().toLowerCase(Locale.ROOT);

    if (projectMemberRepo.existsByProjectIdAndUserEmailIgnoreCase(project.getId(), normalizedEmail)) {
      throw new DuplicateResourceException("User is already a member of this project.");
    }

    OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
    User inviterRef = entityManager.getReference(User.class, userId);
    String token = generateInvitationToken();
    ProjectInvitation invitation = ProjectInvitation.builder()
        .project(project)
        .invitationToken(token)
        .email(normalizedEmail)
        .invitedBy(inviterRef)
        .expiresAt(now.plusDays(invitationExpirationDays))
        .build();
    invitationRepo.saveAndFlush(invitation);

    return new InvitationDispatch(normalizedEmail, project.getName(), token);
  }

  private String generateInvitationToken() {
    byte[] bytes = new byte[32];
    SECURE_RANDOM.nextBytes(bytes);
    return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
  }

  private void sendInvitationEmail(InvitationDispatch dispatch) {
    String invitationLink = String.format("%s/invitations/%s", frontendOrigin, dispatch.token());
    String htmlContent = EmailTemplates.renderActionEmail(
        "You're invited to join " + dispatch.projectName(),
        String.format(
            "You have been invited to collaborate on %s in Taskflow. This invitation will expire in %d days.",
            dispatch.projectName(),
            invitationExpirationDays),
        "View Invitation",
        invitationLink);

    emailService.sendEmail(new SendEmailDTO(
        dispatch.email(),
        "Project Invitation: " + dispatch.projectName(),
        htmlContent));
  }

  /** Deletes a project invitation scoped to {@code codePrefix}. */
  @Transactional
  public void deleteInvitation(String codePrefix, UUID invitationId) {
    ProjectInvitation invitation = invitationRepo.findByIdAndProjectCodePrefix(invitationId, codePrefix)
        .orElseThrow(() -> new DataNotFoundException("Invitation not found."));
    invitationRepo.delete(invitation);
  }
}
