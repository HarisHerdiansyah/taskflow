package com.github.harisherdiansyah.taskflowapi.project;

import java.util.Locale;
import java.util.UUID;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.github.harisherdiansyah.taskflowapi.common.exception.DataNotFoundException;
import com.github.harisherdiansyah.taskflowapi.common.exception.ForbiddenException;
import com.github.harisherdiansyah.taskflowapi.project.ProjectMemberRepository.ProjectAccess;

import lombok.RequiredArgsConstructor;

/**
 * Spring Security SpEL authorization bean ({@code @projectAuth}) that resolves
 * a user's project-scoped role and project status in a single {@code JOIN}
 * query.
 */
@Component("projectAuth")
@RequiredArgsConstructor
public class ProjectSecurity {

  private final ProjectMemberRepository projectMemberRepo;
  private final ProjectRepository projectRepo;

  @Transactional(readOnly = true)
  public boolean isMember(String codePrefix, UUID userId) {
    return resolveAccess(codePrefix, userId) != null;
  }

  @Transactional(readOnly = true)
  public boolean isMemberAndActive(String codePrefix, UUID userId) {
    ProjectAccess access = resolveAccess(codePrefix, userId);
    if (access == null) {
      return false;
    }
    requireNotArchived(codePrefix, access);
    return true;
  }

  @Transactional(readOnly = true)
  public boolean isAdmin(String codePrefix, UUID userId) {
    ProjectAccess access = resolveAccess(codePrefix, userId);
    return access != null && access.getRole() == ProjectRole.admin;
  }

  @Transactional(readOnly = true)
  public boolean isAdminAndActive(String codePrefix, UUID userId) {
    ProjectAccess access = resolveAccess(codePrefix, userId);
    if (access == null || access.getRole() != ProjectRole.admin) {
      return false;
    }
    requireNotArchived(codePrefix, access);
    return true;
  }

  @Transactional(readOnly = true)
  public boolean hasAnyRole(String codePrefix, UUID userId, String... roles) {
    ProjectAccess access = resolveAccess(codePrefix, userId);
    return access != null && matchesAnyRole(access.getRole(), roles);
  }

  @Transactional(readOnly = true)
  public boolean hasAnyRoleAndActive(String codePrefix, UUID userId, String... roles) {
    ProjectAccess access = resolveAccess(codePrefix, userId);
    if (access == null || !matchesAnyRole(access.getRole(), roles)) {
      return false;
    }
    requireNotArchived(codePrefix, access);
    return true;
  }

  private ProjectAccess resolveAccess(String codePrefix, UUID userId) {
    if (codePrefix == null || userId == null) {
      return null;
    }

    ProjectAccess access = projectMemberRepo.findAccessByProjectCodePrefixAndUserId(codePrefix, userId)
        .orElse(null);

    if (access == null && !projectRepo.existsByCodePrefix(codePrefix)) {
      throw new DataNotFoundException(String.format("Project (%s) not found.", codePrefix));
    }

    return access;
  }

  private void requireNotArchived(String codePrefix, ProjectAccess access) {
    if (access.getStatus() == ProjectStatus.archived) {
      throw new ForbiddenException(String.format("Project (%s) is archived and cannot be modified.", codePrefix));
    }
  }

  private boolean matchesAnyRole(ProjectRole resolved, String... roles) {
    if (resolved == null || roles == null) {
      return false;
    }
    for (String role : roles) {
      if (role != null && resolved.name().equalsIgnoreCase(role.trim().toLowerCase(Locale.ROOT))) {
        return true;
      }
    }
    return false;
  }
}
