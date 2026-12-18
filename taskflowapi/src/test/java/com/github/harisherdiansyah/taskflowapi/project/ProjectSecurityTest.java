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
    when(projectMemberRepo.findRoleByProjectCodePrefixAndUserId("TFC", userId))
        .thenReturn(Optional.of(ProjectRole.maintainer));

    assertTrue(projectSecurity.isMember("TFC", userId));
    assertFalse(projectSecurity.isAdmin("TFC", userId));
    assertTrue(projectSecurity.hasAnyRole("TFC", userId, "admin", "maintainer"));
    assertFalse(projectSecurity.hasAnyRole("TFC", userId, "admin"));

    when(projectMemberRepo.findRoleByProjectCodePrefixAndUserId("TFC", userId))
        .thenReturn(Optional.of(ProjectRole.admin));
    assertTrue(projectSecurity.isAdmin("TFC", userId));
  }

  @Test
  void roleChecks_returnFalseForNonMemberAndThrow404WhenProjectMissing() {
    assertFalse(projectSecurity.isMember(null, userId));
    assertFalse(projectSecurity.isMember("TFC", null));
    verifyNoInteractions(projectRepo);

    when(projectMemberRepo.findRoleByProjectCodePrefixAndUserId("TFC", userId)).thenReturn(Optional.empty());
    when(projectRepo.existsByCodePrefix("TFC")).thenReturn(true);

    assertFalse(projectSecurity.isMember("TFC", userId));
    assertFalse(projectSecurity.isAdmin("TFC", userId));

    when(projectMemberRepo.findRoleByProjectCodePrefixAndUserId("MISSING", userId)).thenReturn(Optional.empty());
    when(projectRepo.existsByCodePrefix("MISSING")).thenReturn(false);

    assertThrows(DataNotFoundException.class, () -> projectSecurity.isMember("MISSING", userId));
    assertThrows(DataNotFoundException.class, () -> projectSecurity.isAdmin("MISSING", userId));
  }
}
