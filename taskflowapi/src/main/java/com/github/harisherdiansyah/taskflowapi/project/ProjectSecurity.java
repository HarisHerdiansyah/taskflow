package com.github.harisherdiansyah.taskflowapi.project;

import java.util.Locale;
import java.util.UUID;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.github.harisherdiansyah.taskflowapi.common.exception.DataNotFoundException;

import lombok.RequiredArgsConstructor;

/**
 * Spring Security SpEL authorization bean ({@code @projectAuth}) that resolves
 * a user's project-scoped role with a single lightweight {@code JOIN} query.
 */
@Component("projectAuth")
@RequiredArgsConstructor
public class ProjectSecurity {

  private final ProjectMemberRepository projectMemberRepo;
  private final ProjectRepository projectRepo;

  @Transactional(readOnly = true)
  public boolean isMember(String codePrefix, UUID userId) {
    return resolveRole(codePrefix, userId) != null;
  }

  @Transactional(readOnly = true)
  public boolean isAdmin(String codePrefix, UUID userId) {
    return resolveRole(codePrefix, userId) == ProjectRole.admin;
  }

  @Transactional(readOnly = true)
  public boolean hasAnyRole(String codePrefix, UUID userId, String... roles) {
    ProjectRole resolved = resolveRole(codePrefix, userId);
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

  private ProjectRole resolveRole(String codePrefix, UUID userId) {
    if (codePrefix == null || userId == null) {
      return null;
    }

    ProjectRole role = projectMemberRepo.findRoleByProjectCodePrefixAndUserId(codePrefix, userId)
        .orElse(null);

    if (role == null && !projectRepo.existsByCodePrefix(codePrefix)) {
      throw new DataNotFoundException(String.format("Project (%s) not found.", codePrefix));
    }

    return role;
  }
}
