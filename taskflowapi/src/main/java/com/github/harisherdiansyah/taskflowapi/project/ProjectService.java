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
import com.github.harisherdiansyah.taskflowapi.user.User;

import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ProjectService {
  private final ProjectRepository projectRepo;
  private final ProjectMemberRepository projectMemberRepo;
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

  /** Returns basic metadata and status for the project matching {@code codePrefix}. */
  @Transactional(readOnly = true)
  public ProjectInfoResponse getProjectInfo(String codePrefix) {
    Project project = findProjectOrThrow(codePrefix);
    return toProjectInfoResponse(project);
  }

  /** Updates metadata and active status for an unarchived project ({@code admin} only). */
  @Transactional
  public ProjectInfoResponse updateProject(String codePrefix, UpdateProjectRequest request, UUID userId) {
    Project project = findProjectOrThrow(codePrefix);
    requireProjectAdmin(project.getId(), userId);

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

  /** Soft-archives a project by updating its status to {@code archived} ({@code admin} only). */
  @Transactional
  public void archiveProject(String codePrefix, UUID userId) {
    Project project = findProjectOrThrow(codePrefix);
    requireProjectAdmin(project.getId(), userId);

    if (project.isArchived()) {
      throw new ForbiddenException(String.format("Project (%s) is already archived.", codePrefix));
    }

    project.setStatus(ProjectStatus.archived);
    projectRepo.save(project);
  }

  /** Restores an archived project back to {@code on_going} status ({@code admin} only). */
  @Transactional
  public ProjectInfoResponse unarchiveProject(String codePrefix, UUID userId) {
    Project project = findProjectOrThrow(codePrefix);
    requireProjectAdmin(project.getId(), userId);

    if (!project.isArchived()) {
      throw new BadRequestException(String.format("Project (%s) is not archived.", codePrefix));
    }

    project.setStatus(ProjectStatus.on_going);
    Project saved = projectRepo.save(project);
    return toProjectInfoResponse(saved);
  }

  /** Returns all members and their roles for the project matching {@code codePrefix}. */
  @Transactional(readOnly = true)
  public List<ProjectMemberResponse> getProjectMembers(String codePrefix) {
    if (!projectRepo.existsByCodePrefix(codePrefix)) {
      throw new DataNotFoundException(String.format("Project (%s) not found.", codePrefix));
    }
    return projectRepo.findProjectMembersByProjectCodePrefix(codePrefix);
  }

  /** Finds a project by {@code codePrefix} or throws {@link DataNotFoundException}. */
  private Project findProjectOrThrow(String codePrefix) {
    return projectRepo.findByCodePrefix(codePrefix)
        .orElseThrow(() -> new DataNotFoundException(String.format("Project (%s) not found.", codePrefix)));
  }

  /** Ensures the user holds the {@code admin} role in the project. */
  private void requireProjectAdmin(UUID projectId, UUID userId) {
    ProjectMember member = projectMemberRepo.findByProjectIdAndUserId(projectId, userId)
        .orElseThrow(() -> new ForbiddenException("Only project admins can modify this project."));
    if (member.getRole() != ProjectRole.admin) {
      throw new ForbiddenException("Only project admins can modify this project.");
    }
  }

  private ProjectInfoResponse toProjectInfoResponse(Project project) {
    return new ProjectInfoResponse(
        project.getName(),
        project.getDescription(),
        project.getStatus());
  }
}
