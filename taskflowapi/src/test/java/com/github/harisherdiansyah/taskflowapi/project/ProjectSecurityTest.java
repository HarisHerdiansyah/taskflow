package com.github.harisherdiansyah.taskflowapi.project;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.github.harisherdiansyah.taskflowapi.common.exception.DataNotFoundException;
import com.github.harisherdiansyah.taskflowapi.common.exception.ForbiddenException;
import com.github.harisherdiansyah.taskflowapi.project.ProjectMemberRepository.ProjectAccess;

@ExtendWith(MockitoExtension.class)
class ProjectSecurityTest {

  @Mock
  private ProjectMemberRepository projectMemberRepo;

  @Mock
  private ProjectRepository projectRepo;

  private ProjectSecurity projectSecurity;
  private UUID userId;

  @BeforeEach
  void setUp() {
    projectSecurity = new ProjectSecurity(projectMemberRepo, projectRepo);
    userId = UUID.randomUUID();
  }

  @Test
  void roleChecks_returnTrueOnlyForMatchingRoles() {
    when(projectMemberRepo.findAccessByProjectCodePrefixAndUserId("TFC", userId))
        .thenReturn(Optional.of(access(ProjectRole.maintainer, ProjectStatus.on_going)));

    assertTrue(projectSecurity.isMember("TFC", userId));
    assertTrue(projectSecurity.isMemberAndActive("TFC", userId));
    assertFalse(projectSecurity.isAdmin("TFC", userId));
    assertFalse(projectSecurity.isAdminAndActive("TFC", userId));
    assertTrue(projectSecurity.hasAnyRole("TFC", userId, "admin", "maintainer"));
    assertTrue(projectSecurity.hasAnyRoleAndActive("TFC", userId, "admin", "maintainer"));
    assertFalse(projectSecurity.hasAnyRole("TFC", userId, "admin"));

    when(projectMemberRepo.findAccessByProjectCodePrefixAndUserId("TFC", userId))
        .thenReturn(Optional.of(access(ProjectRole.admin, ProjectStatus.on_going)));
    assertTrue(projectSecurity.isAdmin("TFC", userId));
    assertTrue(projectSecurity.isAdminAndActive("TFC", userId));
  }

  @Test
  void activeChecks_enforceRbacFirstThenRejectArchivedProject() {
    when(projectMemberRepo.findAccessByProjectCodePrefixAndUserId("ARCH", userId))
        .thenReturn(Optional.of(access(ProjectRole.member, ProjectStatus.archived)));

    // Member still passes read-only checks on archived project
    assertTrue(projectSecurity.isMember("ARCH", userId));
    // Non-admin fails RBAC check cleanly (returns false instead of leaking archived state)
    assertFalse(projectSecurity.isAdminAndActive("ARCH", userId));
    assertFalse(projectSecurity.hasAnyRoleAndActive("ARCH", userId, "admin", "maintainer"));
    // Member attempting active-only member action hits archived guard
    assertThrows(ForbiddenException.class, () -> projectSecurity.isMemberAndActive("ARCH", userId));

    // Admin attempting active-only mutation hits archived guard, while isAdmin (for unarchive) still passes
    when(projectMemberRepo.findAccessByProjectCodePrefixAndUserId("ARCH", userId))
        .thenReturn(Optional.of(access(ProjectRole.admin, ProjectStatus.archived)));
    assertTrue(projectSecurity.isAdmin("ARCH", userId));
    assertThrows(ForbiddenException.class, () -> projectSecurity.isAdminAndActive("ARCH", userId));
    assertThrows(ForbiddenException.class, () -> projectSecurity.hasAnyRoleAndActive("ARCH", userId, "admin"));
  }

  @Test
  void roleChecks_returnFalseForNonMemberAndThrow404WhenProjectMissing() {
    assertFalse(projectSecurity.isMember(null, userId));
    assertFalse(projectSecurity.isMember("TFC", null));
    verifyNoInteractions(projectRepo);

    when(projectMemberRepo.findAccessByProjectCodePrefixAndUserId("TFC", userId)).thenReturn(Optional.empty());
    when(projectRepo.existsByCodePrefix("TFC")).thenReturn(true);

    assertFalse(projectSecurity.isMember("TFC", userId));
    assertFalse(projectSecurity.isAdmin("TFC", userId));
    assertFalse(projectSecurity.isAdminAndActive("TFC", userId));

    when(projectMemberRepo.findAccessByProjectCodePrefixAndUserId("MISSING", userId)).thenReturn(Optional.empty());
    when(projectRepo.existsByCodePrefix("MISSING")).thenReturn(false);

    assertThrows(DataNotFoundException.class, () -> projectSecurity.isMember("MISSING", userId));
    assertThrows(DataNotFoundException.class, () -> projectSecurity.isAdmin("MISSING", userId));
  }

  private ProjectAccess access(ProjectRole role, ProjectStatus status) {
    return new ProjectAccess() {
      @Override
      public ProjectRole getRole() {
        return role;
      }

      @Override
      public ProjectStatus getStatus() {
        return status;
      }
    };
  }
}
