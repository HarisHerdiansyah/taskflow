package com.github.harisherdiansyah.taskflowapi.project;

import java.util.List;
import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.github.harisherdiansyah.taskflowapi.common.event.ProjectCreatedEvent;
import com.github.harisherdiansyah.taskflowapi.common.exception.DataNotFoundException;
import com.github.harisherdiansyah.taskflowapi.common.exception.DuplicateResourceException;
import com.github.harisherdiansyah.taskflowapi.project.dto.NewProjectRequest;
import com.github.harisherdiansyah.taskflowapi.project.dto.ProjectAggregateResponse;
import com.github.harisherdiansyah.taskflowapi.project.dto.ProjectInfoResponse;
import com.github.harisherdiansyah.taskflowapi.project.dto.ProjectMemberResponse;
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
    Project project = projectRepo.findByCodePrefix(codePrefix)
        .orElseThrow(() -> new DataNotFoundException(String.format("Project (%s) not found.", codePrefix)));

    return new ProjectInfoResponse(
        project.getName(),
        project.getDescription(),
        project.getStatus());
  }

  /** Returns all members and their roles for the project matching {@code codePrefix}. */
  @Transactional(readOnly = true)
  public List<ProjectMemberResponse> getProjectMembers(String codePrefix) {
    if (!projectRepo.existsByCodePrefix(codePrefix)) {
      throw new DataNotFoundException(String.format("Project (%s) not found.", codePrefix));
    }
    return projectRepo.findProjectMembersByProjectCodePrefix(codePrefix);
  }
}
